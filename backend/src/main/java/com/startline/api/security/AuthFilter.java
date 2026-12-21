package com.startline.api.security;

import com.startline.api.common.ApiResponse;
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

/** 统一鉴权过滤器：解析 Bearer 令牌，校验角色边界并写入 uid/role 请求属性。 */
@WebFilter("/*")
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String method = req.getMethod().toUpperCase();
        String path = path(req);
        if ("OPTIONS".equals(method) || !isApiPath(path)) {
            chain.doFilter(request, response);
            return;
        }
        if (isPublic(method, path)) {
            attachOptional(req);
            chain.doFilter(request, response);
            return;
        }

        String header = req.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
        Map<String, Object> payload = JwtUtil.parse(token);
        if (payload == null || !"access".equals(JwtUtil.typeOf(payload))
                || JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
            ApiResponse.fail(resp, 401, 1002, "未认证或登录已过期");
            return;
        }
        int role = JwtUtil.roleOf(payload);
        if (!allowed(path, method, role)) {
            ApiResponse.fail(resp, 403, 1003, "权限不足");
            return;
        }
        req.setAttribute("uid", JwtUtil.uidOf(payload));
        req.setAttribute("role", role);
        req.setAttribute("jti", JwtUtil.jtiOf(payload));
        req.setAttribute("tokenPayload", payload);
        chain.doFilter(request, response);
    }

    /** 公开接口如携带有效令牌则附带身份信息，但不强制登录。 */
    private void attachOptional(HttpServletRequest req) {
        String header = req.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return;
        }
        Map<String, Object> payload = JwtUtil.parse(header.substring(7).trim());
        if (payload != null && "access".equals(JwtUtil.typeOf(payload))
                && !JwtUtil.isRevoked(JwtUtil.jtiOf(payload))) {
            req.setAttribute("uid", JwtUtil.uidOf(payload));
            req.setAttribute("role", JwtUtil.roleOf(payload));
            req.setAttribute("jti", JwtUtil.jtiOf(payload));
            req.setAttribute("tokenPayload", payload);
        }
    }

    private String path(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String context = req.getContextPath();
        String path = context == null || context.isEmpty() ? uri : uri.substring(context.length());
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private boolean isApiPath(String path) {
        return path.equals("/health") || path.equals("/events") || path.startsWith("/events/")
                || path.equals("/registrations") || path.startsWith("/registrations/")
                || path.equals("/results") || path.startsWith("/results/")
                || path.equals("/notices") || path.equals("/surveys") || path.startsWith("/surveys/")
                || path.startsWith("/auth/") || path.startsWith("/org/")
                || path.startsWith("/admin/") || path.startsWith("/referee/")
                || path.startsWith("/meet/") || path.startsWith("/run/") || path.startsWith("/fitness/");
    }

    private boolean isPublic(String method, String path) {
        if (path.equals("/health")) {
            return true;
        }
        if (path.equals("/auth/captcha") || path.equals("/auth/login")
                || path.equals("/auth/register") || path.equals("/auth/refresh")) {
            return true;
        }
        return "GET".equals(method) && (path.startsWith("/org/"));
    }

    private boolean allowed(String path, String method, int role) {
        if (path.startsWith("/admin/fitness/")) {
            boolean refereeReadable = ("GET".equals(method) && (path.equals("/admin/fitness/projects")
                    || path.equals("/admin/fitness/standards")))
                    || path.startsWith("/admin/fitness/records");
            return role == 1 || (role == 2 && refereeReadable);
        }
        if (path.startsWith("/admin/")) {
            return role == 1;
        }
        if (path.startsWith("/referee/")) {
            return role == 1 || role == 2;
        }
        if ((path.startsWith("/run/") || path.startsWith("/fitness/") || path.equals("/registrations")
                || path.startsWith("/registrations/"))
                && !path.startsWith("/results/")) {
            return role == 0;
        }
        if (path.equals("/meet/feedback") && "POST".equals(method)) {
            return role == 0;
        }
        return true;
    }
}
