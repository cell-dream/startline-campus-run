package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.entity.User;
import com.startline.api.service.CaptchaService;
import com.startline.api.service.CryptoService;
import com.startline.api.service.FileService;
import com.startline.api.service.UserService;
import com.startline.api.service.impl.FileServiceImpl;
import com.startline.api.service.impl.UserServiceImpl;
import com.startline.api.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Part;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证接口（第 2 周 12/21 用户模块）：
 * 滑块验证码、注册、登录、刷新令牌、注销、当前用户信息。
 */
@WebServlet(urlPatterns = {
        "/auth/public-key", "/auth/captcha", "/auth/login", "/auth/register",
        "/auth/refresh", "/auth/logout", "/auth/me", "/auth/password", "/auth/avatar"
})
@MultipartConfig(maxFileSize = 2 * 1024 * 1024 + 1024, maxRequestSize = 3 * 1024 * 1024,
        fileSizeThreshold = 64 * 1024)
public class AuthServlet extends BaseApiServlet {

    private final CaptchaService captchaService = new CaptchaService();
    private final CryptoService cryptoService = new CryptoService();
    private final UserService userService = new UserServiceImpl();
    private final FileService fileService = new FileServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/auth/public-key" -> {
                requireMethod(method, "GET");
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("publicKey", cryptoService.publicKeyBase64());
                data.put("algorithm", "RSA-OAEP-256");
                ok(resp, data);
            }
            case "/auth/captcha" -> {
                requireMethod(method, "GET");
                ok(resp, captchaService.create());
            }
            case "/auth/register" -> {
                requireMethod(method, "POST");
                Map<String, Object> body = body(req);
                body.put("password", decryptPassword(body));
                User created = userService.register(body);
                ok(resp, created.toView());
            }
            case "/auth/login" -> {
                requireMethod(method, "POST");
                ok(resp, login(req));
            }
            case "/auth/refresh" -> {
                requireMethod(method, "POST");
                ok(resp, refresh(req));
            }
            case "/auth/logout" -> {
                requireMethod(method, "POST");
                logout(req);
                ok(resp, null);
            }
            case "/auth/me" -> {
                if ("GET".equals(method)) {
                    ok(resp, currentUser(req).toView());
                } else if ("PUT".equals(method)) {
                    User updated = userService.updateProfile(uid(req), body(req));
                    HttpSession session = req.getSession(false);
                    if (session != null) {
                        session.setAttribute("loginUser", new LinkedHashMap<>(updated.toView()));
                        session.setAttribute("loginUserId", updated.getId());
                    }
                    ok(resp, updated.toView());
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            case "/auth/password" -> {
                requireMethod(method, "PUT");
                Map<String, Object> body = body(req);
                userService.changePassword(uid(req), Values.str(body, "oldPassword"),
                        Values.str(body, "newPassword"));
                HttpSession session = req.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                ok(resp, null);
            }
            case "/auth/avatar" -> {
                requireMethod(method, "POST");
                ok(resp, fileService.upload(requireAvatarPart(req), "avatar", uid(req),
                        null, null, true));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Part requireAvatarPart(HttpServletRequest req) throws IOException {
        try {
            Part part = req.getPart("file");
            if (part == null || part.getSubmittedFileName() == null
                    || part.getSubmittedFileName().isBlank()) {
                throw ApiException.fileInvalid("请选择要上传的头像图片");
            }
            return part;
        } catch (ApiException e) {
            throw e;
        } catch (IllegalStateException | ServletException e) {
            throw ApiException.fileInvalid("头像大小不能超过 2MB");
        }
    }

    private void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private Map<String, Object> login(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String username = Values.str(body, "username", "").trim();
        if (username.isEmpty()) {
            throw ApiException.badRequest("请输入账号");
        }

        String captchaKey = Values.str(body, "captchaKey", "");
        Integer captchaX = parseCaptchaX(body);
        CaptchaService.Result result = captchaService.verifyAndConsume(captchaKey, captchaX);
        switch (result) {
            case EXPIRED -> throw ApiException.business("验证码已过期，请刷新后重试");
            case INVALID -> throw ApiException.business(
                    captchaX == null ? "请先拖动滑块完成拼图" : "滑块验证坐标不合法");
            case WRONG -> throw ApiException.business("拼图验证失败，请重新拖动滑块");
            case OK -> {
                // 验证通过，继续校验账号密码
            }
        }

        String password = decryptPassword(body);
        User user = userService.login(username, password);
        Map<String, Object> data = issueTokens(user);
        // JSP 同源登录：写入 HttpSession，页面与后续接口统一按会话校验
        HttpSession session = req.getSession(true);
        session.setAttribute("loginUser", new LinkedHashMap<>(user.toView()));
        session.setAttribute("loginUserId", user.getId());
        return data;
    }

    /** 解密前端 RSA 加密的密码；不接受明文 password 字段。 */
    private String decryptPassword(Map<String, Object> body) {
        String encrypted = Values.str(body, "encryptedPassword", "");
        if (encrypted == null || encrypted.isBlank()) {
            throw ApiException.badRequest("请输入密码");
        }
        String plain = cryptoService.decrypt(encrypted);
        if (plain == null || plain.isEmpty()) {
            throw ApiException.badRequest("密码传输格式不正确，请刷新页面重试");
        }
        return plain;
    }

    private Map<String, Object> refresh(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String refreshToken = Values.str(body, "refreshToken", "");
        Map<String, Object> payload = JwtUtil.parse(refreshToken);
        if (payload == null || !"refresh".equals(JwtUtil.typeOf(payload))
                || JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
            throw ApiException.unauthorized("刷新令牌无效或已过期，请重新登录");
        }
        User user = userService.findById(JwtUtil.uidOf(payload));
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw ApiException.unauthorized("账号不存在或已被禁用");
        }
        JwtUtil.revokePayload(payload);
        return issueTokens(user);
    }

    private void logout(HttpServletRequest req) {
        Object attribute = req.getAttribute("tokenPayload");
        if (attribute instanceof Map<?, ?> payload) {
            @SuppressWarnings("unchecked")
            Map<String, Object> accessPayload = (Map<String, Object>) payload;
            JwtUtil.revokePayload(accessPayload);
        }
        // JSP 会话退出：使当前 HttpSession 失效
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        try {
            Map<String, Object> body = body(req);
            Map<String, Object> refreshPayload = JwtUtil.parse(Values.str(body, "refreshToken", ""));
            if (refreshPayload != null && "refresh".equals(JwtUtil.typeOf(refreshPayload))) {
                JwtUtil.revokePayload(refreshPayload);
            }
        } catch (Exception ignored) {
            // 退出请求可以不携带请求体
        }
    }

    private User currentUser(HttpServletRequest req) {
        Object uid = req.getAttribute("uid");
        if (!(uid instanceof Number number)) {
            throw ApiException.unauthorized("未认证或登录已过期");
        }
        User user = userService.findById(number.longValue());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw ApiException.unauthorized("账号不存在或已被禁用");
        }
        return user;
    }

    private Map<String, Object> issueTokens(User user) {
        JwtUtil.Token access = JwtUtil.issue(user.getId(), user.getRole(), "access",
                JwtUtil.ACCESS_TTL_SECONDS);
        JwtUtil.Token refresh = JwtUtil.issue(user.getId(), user.getRole(), "refresh",
                JwtUtil.REFRESH_TTL_SECONDS);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", access.token());
        data.put("refreshToken", refresh.token());
        data.put("expiresIn", JwtUtil.ACCESS_TTL_SECONDS);
        data.put("user", user.toView());
        return data;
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
}
