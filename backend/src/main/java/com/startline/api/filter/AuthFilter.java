package com.startline.api.filter;

import com.startline.api.common.ApiResponse;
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

import java.io.IOException;
import java.util.Map;

/**
 * 认证与角色过滤器（第 2 周用户与权限）：
 * - 放行登录、注册、验证码、刷新令牌、健康检查和静态资源；
 * - 其余接口必须携带有效 accessToken；
 * - 每次请求按 token 中的 uid 回查数据库，以数据库中的 status / role 为准，不信任前端或旧 token 里的角色。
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

        if ("OPTIONS".equals(method) || isStatic(path)) {
            chain.doFilter(request, response);
            return;
        }
        if (isPublic(method, path)) {
            chain.doFilter(request, response);
            return;
        }

        String header = req.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ")
                ? header.substring(7).trim() : null;
        Map<String, Object> payload = JwtUtil.parse(token);
        if (payload == null || !"access".equals(JwtUtil.typeOf(payload))
                || JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
            ApiResponse.fail(resp, HttpServletResponse.SC_UNAUTHORIZED, 1002, "未认证或登录已过期");
            return;
        }

        User user;
        try {
            user = USER_SERVICE.findById(JwtUtil.uidOf(payload));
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
        req.setAttribute("tokenPayload", payload);
        chain.doFilter(request, response);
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
            return role == 1;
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
        // 已登录即可访问：/auth/me、/auth/logout、/auth/password 及后续公共查询接口
        return true;
    }
}
