package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.security.JwtUtil;
import com.startline.api.store.ApiStore;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 认证域接口：滑块验证码、注册、登录、刷新、注销、个人资料、改密与头像上传。 */
@WebServlet(urlPatterns = {"/auth/captcha", "/auth/login", "/auth/register", "/auth/refresh", "/auth/logout",
        "/auth/me", "/auth/password", "/auth/avatar"})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class AuthServlet extends BaseApiServlet {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, CaptchaEntry> CAPTCHAS = new ConcurrentHashMap<>();
    private static final long CAPTCHA_TTL_MS = 5 * 60 * 1000L;
    private static final int BG_WIDTH = 300;
    private static final int BG_HEIGHT = 160;
    private static final int PIECE_SIZE = 46;
    private static final int MAX_PIECE_X = BG_WIDTH - PIECE_SIZE;
    private static final int MIN_TARGET_X = 80;
    private static final int TOLERANCE = 5;

    private record CaptchaEntry(int targetX, long expireAt) {
    }

    /** 仅供同进程自动化测试读取目标横坐标，不对外暴露。 */
    public static Integer peekTargetX(String captchaKey) {
        CaptchaEntry entry = captchaKey == null ? null : CAPTCHAS.get(captchaKey);
        return entry == null || entry.expireAt() < System.currentTimeMillis() ? null : entry.targetX();
    }

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/auth/captcha" -> {
                requireGet(method);
                ok(resp, captcha());
            }
            case "/auth/login" -> {
                requirePost(method);
                ok(resp, login(req));
            }
            case "/auth/register" -> {
                requirePost(method);
                ok(resp, register(req));
            }
            case "/auth/refresh" -> {
                requirePost(method);
                ok(resp, refresh(req));
            }
            case "/auth/logout" -> {
                requirePost(method);
                logout(req);
                ok(resp, null);
            }
            case "/auth/me" -> {
                if ("GET".equals(method)) {
                    ok(resp, me(req));
                } else if ("PUT".equals(method)) {
                    ok(resp, updateMe(req));
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            case "/auth/password" -> {
                requirePut(method);
                changePassword(req);
                ok(resp, null);
            }
            case "/auth/avatar" -> {
                requirePost(method);
                ok(resp, uploadAvatar(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void requireGet(String method) {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private void requirePost(String method) {
        if (!"POST".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private void requirePut(String method) {
        if (!"PUT".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private Map<String, Object> captcha() {
        long now = System.currentTimeMillis();
        CAPTCHAS.entrySet().removeIf(entry -> entry.getValue().expireAt() < now);
        int targetX = MIN_TARGET_X + RANDOM.nextInt(MAX_PIECE_X - MIN_TARGET_X - 24 + 1);
        int pieceY = 24 + RANDOM.nextInt(60);
        String key = UUID.randomUUID().toString().replace("-", "");
        CAPTCHAS.put(key, new CaptchaEntry(targetX, now + CAPTCHA_TTL_MS));

        BufferedImage background = drawCaptchaBackground();
        BufferedImage bgWithHole = copyImage(background);
        BufferedImage piece = cutPiece(background, targetX, pieceY);
        punchHole(bgWithHole, targetX, pieceY);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("captchaKey", key);
        data.put("bgImage", "data:image/png;base64," + encodePng(bgWithHole));
        data.put("pieceImage", "data:image/png;base64," + encodePng(piece));
        data.put("bgWidth", BG_WIDTH);
        data.put("bgHeight", BG_HEIGHT);
        data.put("pieceSize", PIECE_SIZE);
        data.put("pieceY", pieceY);
        return data;
    }

    private BufferedImage drawCaptchaBackground() {
        BufferedImage image = new BufferedImage(BG_WIDTH, BG_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, new Color(15, 118, 110), BG_WIDTH, BG_HEIGHT,
                    new Color(59, 130, 246)));
            g.fillRect(0, 0, BG_WIDTH, BG_HEIGHT);
            for (int i = 0; i < 14; i++) {
                g.setColor(new Color(255, 255, 255, 18 + RANDOM.nextInt(38)));
                int size = 18 + RANDOM.nextInt(64);
                int x = RANDOM.nextInt(BG_WIDTH) - size / 2;
                int y = RANDOM.nextInt(BG_HEIGHT) - size / 2;
                if (RANDOM.nextBoolean()) {
                    g.fillOval(x, y, size, size);
                } else {
                    g.fillRoundRect(x, y, size + 18, Math.max(12, size / 2), 12, 12);
                }
            }
            g.setStroke(new BasicStroke(2f));
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(255, 255, 255, 30 + RANDOM.nextInt(40)));
                int x1 = RANDOM.nextInt(BG_WIDTH);
                int y1 = RANDOM.nextInt(BG_HEIGHT);
                g.drawLine(x1, y1, x1 + RANDOM.nextInt(160) - 80, y1 + RANDOM.nextInt(100) - 50);
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private BufferedImage copyImage(BufferedImage source) {
        BufferedImage copy = new BufferedImage(source.getWidth(), source.getHeight(), source.getType());
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return copy;
    }

    private BufferedImage cutPiece(BufferedImage background, int targetX, int pieceY) {
        BufferedImage piece = new BufferedImage(PIECE_SIZE, PIECE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = piece.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape shape = pieceShape();
            g.setClip(shape);
            g.drawImage(background, -targetX, -pieceY, null);
            g.setClip(null);
            g.setColor(new Color(255, 255, 255, 230));
            g.setStroke(new BasicStroke(1.6f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
        return piece;
    }

    private void punchHole(BufferedImage background, int targetX, int pieceY) {
        Graphics2D g = background.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape shape = translatedPieceShape(targetX, pieceY);
            g.setColor(new Color(15, 23, 42, 105));
            g.fill(shape);
            g.setColor(new Color(255, 255, 255, 180));
            g.setStroke(new BasicStroke(1.4f));
            g.draw(shape);
        } finally {
            g.dispose();
        }
    }

    private Shape pieceShape() {
        Area area = new Area(new RoundRectangle2D.Double(8, 8, 30, 30, 6, 6));
        area.add(new Area(new Ellipse2D.Double(16, 2, 14, 14)));
        area.add(new Area(new Ellipse2D.Double(31, 16, 14, 14)));
        area.subtract(new Area(new Ellipse2D.Double(1, 16, 14, 14)));
        area.subtract(new Area(new Ellipse2D.Double(16, 31, 14, 14)));
        return area;
    }

    private Shape translatedPieceShape(int dx, int dy) {
        Area area = new Area(pieceShape());
        area.transform(java.awt.geom.AffineTransform.getTranslateInstance(dx, dy));
        return area;
    }

    private String encodePng(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("验证码生成失败", e);
        }
    }

    private void verifyCaptcha(String captchaKey, Map<String, Object> body) {
        if (!ApiUtil.hasText(captchaKey)) {
            throw ApiException.business("请先拖动滑块完成拼图");
        }
        CaptchaEntry entry = CAPTCHAS.remove(captchaKey.trim());
        if (entry == null || entry.expireAt() < System.currentTimeMillis()) {
            throw ApiException.business("验证码已过期，请刷新后重试");
        }
        Integer captchaX = parseCaptchaX(body);
        if (captchaX == null) {
            throw ApiException.business("请先拖动滑块完成拼图");
        }
        if (captchaX < 0 || captchaX > MAX_PIECE_X) {
            throw ApiException.badRequest("滑块验证坐标不合法");
        }
        if (Math.abs(captchaX - entry.targetX()) > TOLERANCE) {
            throw ApiException.business("拼图验证失败，请重新拖动滑块");
        }
    }

    private Integer parseCaptchaX(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("captchaX");
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isNaN(value) || Double.isInfinite(value) || value != Math.rint(value)) {
                throw ApiException.badRequest("滑块验证坐标必须为整数");
            }
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                throw ApiException.badRequest("滑块验证坐标不合法");
            }
            return (int) value;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("滑块验证坐标必须为整数");
        }
    }

    private Map<String, Object> login(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String username = Values.str(body, "username", "");
        String password = Values.str(body, "password", "");
        if (username.isEmpty() || password.isEmpty()) {
            throw ApiException.badRequest("请输入账号和密码");
        }
        verifyCaptcha(Values.str(body, "captchaKey"), body);
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.findBy("users", "username", username);
        if (user == null) {
            // 兼容使用学号登录
            for (Map<String, Object> item : store.all("users")) {
                if (username.equals(Values.str(item, "studentNo"))) {
                    user = item;
                    break;
                }
            }
        }
        if (user == null || !passwordMatches(user, password)) {
            throw ApiException.business("账号或密码错误");
        }
        if (Values.intVal(user, "status", 1) != 1) {
            throw ApiException.business("账号已被禁用，请联系管理员");
        }
        user.put("lastLoginTime", ApiStore.now());
        store.persist();
        req.getSession(true).setAttribute("uid", Values.longVal(user, "id"));
        return issueTokens(user);
    }

    private boolean passwordMatches(Map<String, Object> user, String rawPassword) {
        String salt = Values.str(user, "salt", "");
        String expected = Values.str(user, "password", "");
        return expected.equals(ApiStore.hashPassword(salt, rawPassword));
    }

    private Map<String, Object> issueTokens(Map<String, Object> user) {
        long uid = Values.longVal(user, "id", 0);
        int role = Values.intVal(user, "role", 0);
        Map<String, Object> access = JwtUtil.issue(uid, role, "access", JwtUtil.ACCESS_TTL_SECONDS);
        Map<String, Object> refresh = JwtUtil.issue(uid, role, "refresh", JwtUtil.REFRESH_TTL_SECONDS);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", JwtUtil.tokenOf(access));
        data.put("refreshToken", JwtUtil.tokenOf(refresh));
        data.put("expiresIn", JwtUtil.ACCESS_TTL_SECONDS);
        data.put("user", ApiStore.get().userView(user));
        return data;
    }

    private Map<String, Object> register(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String username = Values.str(body, "username", "");
        String password = Values.str(body, "password", "");
        String realName = Values.str(body, "realName", "");
        String studentNo = Values.str(body, "studentNo", "");
        Long collegeId = Values.longVal(body, "collegeId");
        Long majorId = Values.longVal(body, "majorId");
        String className = Values.str(body, "className", "");
        String phone = Values.str(body, "phone", "");
        if (username.length() < 4 || username.length() > 20) {
            throw ApiException.badRequest("用户名长度为 4-20 位");
        }
        if (password.length() < 6 || password.length() > 32) {
            throw ApiException.badRequest("密码长度为 6-32 位");
        }
        if (realName.isEmpty()) {
            throw ApiException.badRequest("请输入真实姓名");
        }
        if (!studentNo.matches("[A-Za-z0-9]{4,20}")) {
            throw ApiException.badRequest("学号为 4-20 位数字或字母");
        }
        if (collegeId == null || majorId == null) {
            throw ApiException.badRequest("请选择学院与专业");
        }
        if (className.isEmpty()) {
            throw ApiException.badRequest("请输入班级");
        }
        if (phone.isEmpty() || !phone.matches("1\\d{10}")) {
            throw ApiException.badRequest("手机号格式不正确");
        }
        ApiStore store = ApiStore.get();
        if (store.findBy("users", "username", username) != null) {
            throw ApiException.conflict("用户名已被占用");
        }
        if (store.findBy("users", "studentNo", studentNo) != null) {
            throw ApiException.conflict("该学号已注册");
        }
        Map<String, Object> college = store.find("colleges", collegeId);
        Map<String, Object> major = store.find("majors", majorId);
        if (college == null || Values.intVal(college, "status", 1) != 1) {
            throw ApiException.badRequest("学院不存在或已停用");
        }
        if (major == null || Values.intVal(major, "status", 1) != 1
                || !collegeId.equals(Values.longVal(major, "collegeId"))) {
            throw ApiException.badRequest("专业不存在或不属于所选学院");
        }
        String salt = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("username", username);
        row.put("password", ApiStore.hashPassword(salt, password));
        row.put("salt", salt);
        row.put("realName", realName);
        row.put("studentNo", studentNo);
        row.put("gender", Values.intVal(body, "gender", 1));
        row.put("collegeId", collegeId);
        row.put("majorId", majorId);
        row.put("className", className);
        row.put("phone", phone);
        row.put("avatar", null);
        row.put("role", 0);
        row.put("status", 1);
        row.put("lastLoginTime", null);
        row.put("createTime", ApiStore.now());
        Map<String, Object> saved = store.add("users", row);
        store.persist();
        return store.userView(saved);
    }

    private Map<String, Object> refresh(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String token = Values.str(body, "refreshToken");
        Map<String, Object> payload = JwtUtil.parse(token);
        if (payload == null || !"refresh".equals(JwtUtil.typeOf(payload))
                || JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
            throw ApiException.unauthorized("刷新令牌无效或已过期，请重新登录");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", JwtUtil.uidOf(payload));
        if (user == null || Values.intVal(user, "status", 1) != 1) {
            throw ApiException.unauthorized("账号不存在或已被禁用");
        }
        JwtUtil.revokePayload(payload);
        return issueTokens(user);
    }

    private void logout(HttpServletRequest req) {
        Object payload = req.getAttribute("tokenPayload");
        if (payload instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> tokenPayload = (Map<String, Object>) map;
            JwtUtil.revokePayload(tokenPayload);
        }
        try {
            Map<String, Object> body = body(req);
            Map<String, Object> refreshPayload = JwtUtil.parse(Values.str(body, "refreshToken"));
            if (refreshPayload != null && "refresh".equals(JwtUtil.typeOf(refreshPayload))) {
                JwtUtil.revokePayload(refreshPayload);
            }
        } catch (Exception ignored) {
            // 登出请求体可为空或非 JSON
        }
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private Map<String, Object> me(HttpServletRequest req) {
        long uid = uid(req);
        Map<String, Object> user = ApiStore.get().find("users", uid);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        return ApiStore.get().userView(user);
    }

    private Map<String, Object> updateMe(HttpServletRequest req) throws IOException {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", uid);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        Map<String, Object> body = body(req);
        String realName = Values.str(body, "realName");
        String phone = Values.str(body, "phone");
        String className = Values.str(body, "className");
        if (realName != null) {
            if (realName.isBlank()) {
                throw ApiException.badRequest("真实姓名不能为空");
            }
            user.put("realName", realName.trim());
        }
        if (phone != null) {
            if (!phone.trim().matches("1\\d{10}")) {
                throw ApiException.badRequest("手机号格式不正确");
            }
            user.put("phone", phone.trim());
        }
        if (className != null) {
            user.put("className", className.trim());
        }
        store.persist();
        return store.userView(user);
    }

    private void changePassword(HttpServletRequest req) throws IOException {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", uid);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        Map<String, Object> body = body(req);
        String oldPassword = Values.str(body, "oldPassword", "");
        String newPassword = Values.str(body, "newPassword", "");
        if (!passwordMatches(user, oldPassword)) {
            throw ApiException.business("原密码错误");
        }
        if (newPassword.length() < 6 || newPassword.length() > 32) {
            throw ApiException.badRequest("新密码长度为 6-32 位");
        }
        if (newPassword.equals(oldPassword)) {
            throw ApiException.business("新密码不能与原密码相同");
        }
        String salt = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        user.put("salt", salt);
        user.put("password", ApiStore.hashPassword(salt, newPassword));
        store.persist();
    }

    private Map<String, Object> uploadAvatar(HttpServletRequest req) throws IOException {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", uid);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        try {
            Part part = req.getPart("file");
            if (part == null || part.getSize() == 0) {
                throw ApiException.badRequest("请选择要上传的头像文件");
            }
            if (part.getSize() > 2 * 1024 * 1024) {
                throw ApiException.badRequest("头像大小不能超过 2MB");
            }
            String contentType = part.getContentType() == null ? "" : part.getContentType();
            if (!contentType.startsWith("image/")) {
                throw ApiException.badRequest("头像仅支持图片格式");
            }
            byte[] bytes = part.getInputStream().readAllBytes();
            String url = "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(bytes);
            user.put("avatar", url);
            store.persist();
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("url", url);
            data.put("avatar", url);
            return data;
        } catch (ServletException e) {
            throw ApiException.badRequest("请使用 multipart/form-data 上传头像");
        }
    }
}
