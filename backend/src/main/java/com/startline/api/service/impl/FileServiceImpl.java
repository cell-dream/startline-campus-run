package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.dao.FileDao;
import com.startline.api.dao.impl.FileDaoImpl;
import com.startline.api.service.FileService;
import com.startline.api.util.DBUtil;
import com.startline.api.util.FileStorage;
import com.startline.api.util.Sql;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 文件上传、预览、受控下载与删除（数据库元数据和磁盘文件保持一致）。 */
public class FileServiceImpl implements FileService {

    private static final Logger LOG = Logger.getLogger(FileServiceImpl.class.getName());
    private final FileDao fileDao = new FileDaoImpl();

    @Override
    public Map<String, Object> upload(Part part, String categoryKey, long uid,
                                      String bizType, Long bizId, boolean asAvatar) {
        if (part == null) {
            throw ApiException.fileInvalid("请选择要上传的文件（字段名：file）");
        }
        FileStorage.Category category = asAvatar
                ? FileStorage.Category.AVATAR : FileStorage.Category.of(categoryKey);
        FileStorage.StoredFile stored;
        try {
            stored = FileStorage.store(part, category.key());
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "文件写入失败", e);
            throw new ApiException(500, 5000, "文件保存失败，请稍后重试");
        }

        long id;
        String replacedRelativePath = null;
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                id = fileDao.insert(conn, category.key(), uid, stored.originalName(),
                        stored.storedName(), stored.relativePath(), stored.contentType(),
                        stored.fileSize(), normalizeBizType(bizType), bizId);
                if (asAvatar) {
                    replacedRelativePath = deleteReplacedAvatarRecord(conn, uid, id);
                    String avatarUrl = "/files/" + id + "/preview";
                    Sql.update(conn, "UPDATE t_user SET avatar = ? WHERE id = ?", avatarUrl, uid);
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            deleteQuietly(stored.relativePath());
            LOG.log(Level.SEVERE, "文件元数据入库失败", e);
            throw new ApiException(500, 5000, "文件保存失败，请稍后重试");
        } catch (RuntimeException e) {
            deleteQuietly(stored.relativePath());
            throw e;
        }
        if (replacedRelativePath != null) {
            deleteQuietly(replacedRelativePath);
        }

        Map<String, Object> row = query(() -> fileDao.findById(id));
        if (asAvatar) {
            row.put("avatar", "/files/" + id + "/preview");
        }
        return view(row);
    }

    @Override
    public Map<String, Object> list(long viewerId, int viewerRole, String category, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        List<Map<String, Object>> rows = query(() -> fileDao.list(viewerId, viewerRole, category, safePage, safeSize));
        long total = query(() -> fileDao.count(viewerId, viewerRole, category));
        rows.forEach(this::view);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("total", total);
        result.put("pages", total == 0 ? 0 : (total + safeSize - 1) / safeSize);
        result.put("list", rows);
        return result;
    }

    @Override
    public Map<String, Object> findForAccess(long id, long uid, int role) {
        Map<String, Object> row = query(() -> fileDao.findById(id));
        if (row == null) {
            throw ApiException.notFound("文件不存在或已被删除");
        }
        long ownerId = row.get("ownerId") instanceof Number n ? n.longValue() : -1L;
        if (role != 1 && ownerId != uid) {
            throw ApiException.forbidden("无权访问该文件");
        }
        return view(row);
    }

    @Override
    public void delete(long id, long uid, int role) {
        Map<String, Object> file = findForAccess(id, uid, role);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int affected = fileDao.delete(conn, id);
                if (affected == 0) {
                    throw ApiException.notFound("文件不存在或已被删除");
                }
                if ("avatar".equals(file.get("category"))) {
                    Sql.update(conn, "UPDATE t_user SET avatar = NULL WHERE avatar = ?",
                            "/files/" + id + "/preview");
                }
                conn.commit();
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "删除文件记录失败", e);
            throw new ApiException(500, 5000, "删除失败，请稍后重试");
        }
        // 记录已删除，同步清理磁盘文件，避免残留
        deleteQuietly(String.valueOf(file.get("relativePath")));
    }

    /** 解析磁盘真实路径，供 Servlet 流式读取输出。 */
    public static Path diskPath(Map<String, Object> file) {
        return FileStorage.resolve(String.valueOf(file.get("relativePath")));
    }

    private static final Pattern AVATAR_URL = Pattern.compile("^/files/(\\d+)/preview$");

    /** 同一事务内删除被替换的旧头像记录，返回其相对路径供提交后清理磁盘文件。 */
    private String deleteReplacedAvatarRecord(Connection conn, long uid, long newAvatarId) throws SQLException {
        Map<String, Object> user = Sql.one(conn, "SELECT avatar FROM t_user WHERE id = ?", uid);
        if (user == null || !(user.get("avatar") instanceof String avatar)) {
            return null;
        }
        Matcher matcher = AVATAR_URL.matcher(avatar.trim());
        if (!matcher.matches()) {
            return null;
        }
        long oldId;
        try {
            oldId = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
        if (oldId == newAvatarId) {
            return null;
        }
        Map<String, Object> oldFile = Sql.one(conn,
                "SELECT relative_path AS relativePath FROM t_file WHERE id = ?", oldId);
        if (oldFile == null) {
            return null;
        }
        fileDao.delete(conn, oldId);
        Object relativePath = oldFile.get("relativePath");
        return relativePath == null ? null : String.valueOf(relativePath);
    }

    private Map<String, Object> view(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        String url = Boolean.TRUE.equals(row.get("isImage"))
                ? String.valueOf(row.get("previewUrl")) : String.valueOf(row.get("downloadUrl"));
        row.put("url", url);
        return row;
    }

    private <T> T query(SqlSupplier<T> supplier) {
        try {
            return supplier.get();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "文件数据查询失败", e);
            throw new ApiException(500, 5000, "系统异常，请稍后重试");
        }
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws SQLException;
    }

    private String normalizeBizType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().toUpperCase();
        return value.length() > 32 ? value.substring(0, 32) : value;
    }

    private void deleteQuietly(String relativePath) {
        try {
            Path path = FileStorage.resolve(relativePath);
            Files.deleteIfExists(path);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "清理磁盘文件失败：" + relativePath, e);
        }
    }
}
