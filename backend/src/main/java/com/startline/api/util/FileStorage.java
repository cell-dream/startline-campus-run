package com.startline.api.util;

import com.startline.api.common.ApiException;
import jakarta.servlet.http.Part;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * 上传文件.storage 与校验工具（Servlet Part API）：
 * - 统一上传根目录（不写死绝对路径，禁止数据库保存绝对路径）；
 * - 按业务分类限制扩展名与大小，校验文件头防止伪装类型；
 * - UUID 重命名防覆盖，按日期分目录，路径归一化防目录穿越。
 */
public final class FileStorage {

    /** 分类配置：允许扩展名与最大字节数。 */
    public enum Category {
        AVATAR("avatar", 2 * 1024 * 1024, Set.of(".jpg", ".jpeg", ".png")),
        COVER("cover", 2 * 1024 * 1024, Set.of(".jpg", ".jpeg", ".png")),
        ATTACHMENT("attachment", 5 * 1024 * 1024,
                Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp", ".pdf")),
        IMPORT("import", 5 * 1024 * 1024, Set.of(".xlsx", ".xls", ".csv"));

        private final String key;
        private final long maxSize;
        private final Set<String> extensions;

        Category(String key, long maxSize, Set<String> extensions) {
            this.key = key;
            this.maxSize = maxSize;
            this.extensions = extensions;
        }

        public String key() {
            return key;
        }

        public long maxSize() {
            return maxSize;
        }

        public String maxSizeLabel() {
            return (maxSize / (1024 * 1024)) + "MB";
        }

        public Set<String> extensions() {
            return extensions;
        }

        public String allowedLabel() {
            String[] exts = extensions.toArray(new String[0]);
            Arrays.sort(exts);
            return String.join(",", exts);
        }

        public static Category of(String raw) {
            if (raw == null || raw.isBlank()) {
                return ATTACHMENT;
            }
            for (Category c : values()) {
                if (c.key.equalsIgnoreCase(raw.trim())) {
                    return c;
                }
            }
            throw ApiException.fileInvalid("不支持的上传分类：" + raw);
        }
    }

    public record StoredFile(String originalName, String storedName, String relativePath,
                             String contentType, long fileSize, String extension) {
    }

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int MAX_AVATAR_DIMENSION = 4096;
    private static final long MAX_AVATAR_PIXELS = 16_000_000L;

    private FileStorage() {
    }

    /** 统一上传根目录：优先系统属性 startline.upload.dir，否则为工作目录下的 uploads。 */
    public static Path root() {
        String configured = System.getProperty("startline.upload.dir");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("STARTLINE_UPLOAD_DIR");
        }
        Path base = (configured == null || configured.isBlank())
                ? Paths.get("uploads").toAbsolutePath()
                : Paths.get(configured).toAbsolutePath();
        return base.normalize();
    }

    /** 将数据库保存的相对路径解析为绝对路径，并阻止目录穿越。 */
    public static Path resolve(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw ApiException.fileInvalid("文件路径为空");
        }
        Path root = root();
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            throw ApiException.fileInvalid("文件路径不合法");
        }
        return target;
    }

    /** 清洗客户端原始文件名：去掉路径分隔符、控制字符与引号，保留中文。 */
    public static String sanitizeOriginalName(String raw) {
        if (raw == null) {
            return "unnamed";
        }
        String name = raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch < 0x20 || ch == 0x7f || ch == '"' || ch == '<' || ch == '>' || ch == '|' || ch == '?') {
                continue;
            }
            sb.append(ch);
        }
        name = sb.toString().trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            return "unnamed";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    public static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String mimeOf(String ext) {
        return switch (ext) {
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            case ".gif" -> "image/gif";
            case ".webp" -> "image/webp";
            case ".pdf" -> "application/pdf";
            case ".csv" -> "text/csv; charset=UTF-8";
            case ".xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case ".xls" -> "application/vnd.ms-excel";
            default -> "application/octet-stream";
        };
    }

    public static boolean isImage(String ext) {
        return Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp").contains(ext);
    }

    /** 从 Part 校验并落盘，返回可入库的元数据（relativePath 为相对根目录路径）。 */
    public static StoredFile store(jakarta.servlet.http.Part part, String categoryKey) throws IOException {
        Category category = Category.of(categoryKey);
        String submitted = part.getSubmittedFileName();
        String original = sanitizeOriginalName(submitted);
        long size = part.getSize();
        if (size <= 0) {
            throw ApiException.fileInvalid("文件内容为空，请重新选择文件");
        }
        if (size > category.maxSize()) {
            throw ApiException.fileInvalid("文件大小超过上限（" + category.maxSizeLabel()
                    + "），当前文件 " + formatSize(size));
        }
        String ext = extensionOf(original);
        if (!category.extensions().contains(ext)) {
            throw ApiException.fileInvalid("文件类型不合规，仅支持：" + category.allowedLabel());
        }
        if (category == Category.AVATAR) {
            validateAvatarContentType(part.getContentType(), ext);
            return storeAvatar(part, original, ext, category);
        }
        try (InputStream in = part.getInputStream()) {
            byte[] head = in.readNBytes(16);
            if (!matchesMagic(ext, head)) {
                throw ApiException.fileInvalid("文件内容与扩展名不符，请上传有效的 " + ext + " 文件");
            }
            String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
            String relativePath = LocalDate.now().format(DATE_DIR) + "/" + storedName;
            Path target = resolve(relativePath);
            Files.createDirectories(target.getParent());
            try {
                // 先写文件头，再写剩余内容，避免重复读取 Part 流
                Files.write(target, head);
                try (java.io.OutputStream out = Files.newOutputStream(target, StandardOpenOption.APPEND)) {
                    in.transferTo(out);
                }
            } catch (IOException e) {
                Files.deleteIfExists(target);
                throw e;
            }
            return new StoredFile(original, storedName, relativePath, mimeOf(ext), size, ext);
        }
    }

    /** 头像严格白名单：扩展名与客户端声明的 MIME 必须同时匹配 JPG/JPEG 或 PNG。 */
    private static void validateAvatarContentType(String contentType, String ext) {
        String mime = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        boolean png = ".png".equals(ext);
        if (png) {
            if (!"image/png".equals(mime)) {
                throw ApiException.fileInvalid("头像仅支持 JPG/JPEG/PNG 白名单，且文件类型必须与扩展名一致");
            }
        } else if (!".jpg".equals(ext) && !".jpeg".equals(ext)) {
            throw ApiException.fileInvalid("头像文件类型不在白名单内，仅支持 JPG/JPEG/PNG");
        } else if (!"image/jpeg".equals(mime)) {
            throw ApiException.fileInvalid("头像仅支持 JPG/JPEG/PNG 白名单，且文件类型必须与扩展名一致");
        }
    }

    /** 头像：校验文件头 + 解析真实图片 + 限制尺寸/像素 + 重新编码落盘，剥离附加内容并防止伪装文件。 */
    private static StoredFile storeAvatar(Part part, String original, String ext, Category category) throws IOException {
        byte[] data;
        try (InputStream in = part.getInputStream()) {
            data = in.readAllBytes();
        }
        if (data.length == 0) {
            throw ApiException.fileInvalid("文件内容为空，请重新选择头像图片");
        }
        if (data.length > category.maxSize()) {
            throw ApiException.fileInvalid("头像大小不能超过 2MB，当前文件 " + formatSize(data.length));
        }
        if (!matchesMagic(ext, data)) {
            throw ApiException.fileInvalid("头像文件内容与扩展名不符，仅支持真实的 JPG/JPEG/PNG 图片");
        }
        BufferedImage image = decodeAvatar(data, ext);
        byte[] safeBytes = reencodeAvatar(image, ext);
        if (safeBytes.length > category.maxSize()) {
            throw ApiException.fileInvalid("头像处理后的文件超过 2MB，请压缩后重试");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;
        String relativePath = LocalDate.now().format(DATE_DIR) + "/" + storedName;
        Path target = resolve(relativePath);
        Files.createDirectories(target.getParent());
        try {
            Files.write(target, safeBytes);
        } catch (IOException e) {
            Files.deleteIfExists(target);
            throw e;
        }
        return new StoredFile(original, storedName, relativePath, mimeOf(ext), safeBytes.length, ext);
    }

    private static BufferedImage decodeAvatar(byte[] data, String ext) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            if (iis == null) {
                throw ApiException.fileInvalid("头像图片内容无法解析");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw ApiException.fileInvalid("头像图片内容无法解析，仅支持 JPG/JPEG/PNG");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                String format = reader.getFormatName();
                if (".png".equals(ext) && !"png".equalsIgnoreCase(format)) {
                    throw ApiException.fileInvalid("头像文件实际格式与扩展名不一致");
                }
                if (!".png".equals(ext) && !("jpg".equalsIgnoreCase(format) || "jpeg".equalsIgnoreCase(format))) {
                    throw ApiException.fileInvalid("头像文件实际格式与扩展名不一致");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1) {
                    throw ApiException.fileInvalid("头像图片尺寸不合法");
                }
                if (width > MAX_AVATAR_DIMENSION || height > MAX_AVATAR_DIMENSION
                        || (long) width * height > MAX_AVATAR_PIXELS) {
                    throw ApiException.fileInvalid("头像图片尺寸过大，宽高不能超过 4096 像素");
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw ApiException.fileInvalid("头像图片内容无法解析，请更换图片");
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.fileInvalid("头像图片内容无法解析，请上传有效的 JPG/JPEG/PNG 图片");
        }
    }

    private static byte[] reencodeAvatar(BufferedImage image, String ext) {
        String format = ".png".equals(ext) ? "png" : "jpg";
        BufferedImage output = image;
        if (!".png".equals(ext) && image.getType() != BufferedImage.TYPE_INT_RGB) {
            BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = rgb.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                graphics.drawImage(image, 0, 0, null);
            } finally {
                graphics.dispose();
            }
            output = rgb;
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(output, format, out)) {
                throw ApiException.fileInvalid("头像格式处理失败，仅支持 JPG/JPEG/PNG");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw ApiException.fileInvalid("头像图片处理失败，请稍后重试");
        }
    }

    private static boolean matchesMagic(String ext, byte[] head) {
        if (head.length < 4) {
            return false;
        }
        return switch (ext) {
            case ".png" -> head.length >= 8 && (head[0] & 0xff) == 0x89 && head[1] == 'P'
                    && head[2] == 'N' && head[3] == 'G' && (head[4] & 0xff) == 0x0d
                    && (head[5] & 0xff) == 0x0a && (head[6] & 0xff) == 0x1a && (head[7] & 0xff) == 0x0a;
            case ".jpg", ".jpeg" -> (head[0] & 0xff) == 0xff && (head[1] & 0xff) == 0xd8
                    && (head[2] & 0xff) == 0xff;
            case ".gif" -> head[0] == 'G' && head[1] == 'I' && head[2] == 'F' && head[3] == '8';
            case ".webp" -> head.length >= 12 && head[0] == 'R' && head[1] == 'I'
                    && head[2] == 'F' && head[3] == 'F' && head[8] == 'W' && head[9] == 'E'
                    && head[10] == 'B' && head[11] == 'P';
            case ".pdf" -> head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F';
            case ".xlsx", ".xls" -> (head[0] & 0xff) == 0x50 && (head[1] & 0xff) == 0x4b; // ZIP 容器
            case ".csv" -> true; // 文本 CSV，由业务导入解析校验
            default -> false;
        };
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + "B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1fKB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2fMB", bytes / (1024.0 * 1024.0));
    }
}
