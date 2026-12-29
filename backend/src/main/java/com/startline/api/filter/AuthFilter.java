package com.startline.api.filter;

import com.startline.api.common.ApiResponse;
import com.startline.api.common.PageRoutes;
import com.startline.api.entity.User;
import com.startline.api.service.UserService;
import com.startline.api.service.impl.UserServiceImpl;
import com.startline.api.util.JwtUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/**
 * 认证与角色过滤器（第 2 周用户与权限 / JSP 同源会话）：
 * - 放行静态资源、登录注册验证码等公开接口；
 * - 浏览器页面请求交由 PageFilter 按 HttpSession 校验并转发 JSP；
 * - JSON 接口同时接受 Session 登录态和原有 Authorization: Bearer（JWT 兼容）；
 * - 每次请求都回查数据库，以数据库中的 status / role 为准。
 */
@WebFilter("/*")
public class AuthFilter implements Filter {

    private static final UserService USER_SERVICE = new UserServiceImpl();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String method = req.getMethod().toUpperCase();
        String path = path(req);

        if ("OPTIONS".equals(method) || isStatic(path) || isPageRequest(req, method, path)) {
            chain.doFilter(request, response);
            return;
        }
        if (isPublic(method, path)) {
            chain.doFilter(request, response);
            return;
        }

        Long uid = sessionUid(req);
        Map<String, Object> payload = null;
        if (uid == null) {
            String header = req.getHeader("Authorization");
            String token = header != null && header.startsWith("Bearer ")
                    ? header.substring(7).trim() : null;
            payload = JwtUtil.parse(token);
            if (payload == null || !"access".equals(JwtUtil.typeOf(payload))
                    || JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
                ApiResponse.fail(resp, HttpServletResponse.SC_UNAUTHORIZED, 1002, "未认证或登录已过期");
                return;
            }
            uid = JwtUtil.uidOf(payload);
        }

        User user;
        try {
            user = USER_SERVICE.findById(uid);
        } catch (RuntimeException e) {
            ApiResponse.fail(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, 5000, "系统异常，请稍后重试");
            return;
        }
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            ApiResponse.fail(resp, HttpServletResponse.SC_UNAUTHORIZED, 1002, "账号不存在或已被禁用");
            return;
        }

        int role = user.getRole() == null ? -1 : user.getRole();
        if (!allowed(path, method, role)) {
            ApiResponse.fail(resp, HttpServletResponse.SC_FORBIDDEN, 1003, "权限不足");
            return;
        }

        req.setAttribute("uid", user.getId());
        req.setAttribute("role", role);
        if (payload != null) {
            req.setAttribute("tokenPayload", payload);
        }
        chain.doFilter(request, response);
    }

    /** 浏览器页面请求（GET/HEAD 且 Accept 含 text/html）由 PageFilter 做 Session 校验与 JSP 转发。 */
    private boolean isPageRequest(HttpServletRequest req, String method, String path) {
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            return false;
        }
        String accept = req.getHeader("Accept");
        if (accept == null || !accept.toLowerCase(Locale.ROOT).contains("text/html")) {
            return false;
        }
        return PageRoutes.match(path) != null;
    }

    /** 从 HttpSession 读取登录用户 ID（JSP 同源登录后写入 loginUser）。 */
    private Long sessionUid(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute("loginUser");
        if (value instanceof Map<?, ?> map && map.get("id") instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    private String path(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String context = req.getContextPath();
        String path = context == null || context.isEmpty() ? uri : uri.substring(context.length());
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path.isEmpty() ? "/" : path;
    }

    private boolean isStatic(String path) {
        String lower = path.toLowerCase();
        return "/".equals(lower) || path.endsWith("/") || lower.endsWith(".html")
                || lower.endsWith(".css") || lower.endsWith(".js") || lower.endsWith(".map")
                || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".gif") || lower.endsWith(".ico") || lower.endsWith(".svg")
                || lower.endsWith(".woff") || lower.endsWith(".woff2") || lower.endsWith(".ttf");
    }

    private boolean isPublic(String method, String path) {
        if ("/health".equals(path)) {
            return true;
        }
        if ("/auth/captcha".equals(path) || "/auth/login".equals(path)
                || "/auth/register".equals(path) || "/auth/refresh".equals(path)
                || "/auth/public-key".equals(path)) {
            return true;
        }
        return "GET".equals(method) && ("/org/colleges".equals(path) || "/org/majors".equals(path));
    }

    private boolean allowed(String path, String method, int role) {
        if (path.startsWith("/admin/")) {
            if (role == 1) {
                return true;
            }
            if (role == 2) {
                // 裁判/录入员读取运动会项目与赛程、读取/录入/导入/重算体测成绩
                if ("GET".equals(method) && ("/admin/meet/items".equals(path)
                        || "/admin/meet/schedule".equals(path)
                        || "/admin/fitness/projects".equals(path)
                        || "/admin/fitness/standards".equals(path)
                        || "/admin/fitness/records".equals(path))) {
                    return true;
                }
                return "POST".equals(method) && ("/admin/fitness/records".equals(path)
                        || "/admin/fitness/records/import".equals(path)
                        || "/admin/fitness/records/recalculate".equals(path));
            }
            return false;
        }
        if (path.startsWith("/referee/")) {
            return role == 1 || role == 2;
        }
        if ("/meet/feedback".equals(path)) {
            return "POST".equals(method) ? role == 0 : role == 1;
        }
        if (path.equals("/registrations") || path.startsWith("/registrations/")
                || path.startsWith("/run/") || path.startsWith("/fitness/")) {
            return role == 0;
        }
        // 头像文件预览/下载：要求登录，具体文件的访问权限由 FileServlet 按上传人/角色二次校验
        if (path.startsWith("/files/") || "/auth/avatar".equals(path)) {
            return true;
        }
        // 已登录即可访问：/auth/me、/auth/logout、/auth/password 及后续公共查询接口
        return true;
    }
}
