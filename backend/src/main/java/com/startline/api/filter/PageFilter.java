package com.startline.api.filter;

import com.startline.api.common.ApiResponse;
import com.startline.api.common.PageRoutes;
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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSP 页面入口：按契约把页面路由转发到 /WEB-INF/views/**&#47;*.jsp，
 * 基于 HttpSession 登录态做未登录跳转与角色校验，并注入 window.STARTLINE 引导数据。
 * 仅处理浏览器页面请求（GET/HEAD 且 Accept 含 text/html）；JSON 接口请求原样放行。
 */
@WebFilter("/*")
public class PageFilter implements Filter {

    private static final String SESSION_USER = "loginUser";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String method = req.getMethod().toUpperCase();
        String path = path(req);
        String ctx = req.getContextPath();

        if (("GET".equals(method) || "HEAD".equals(method)) && ("/".equals(path) || path.isEmpty())) {
            resp.sendRedirect(ctx + "/login");
            return;
        }

        if (!isPageRequest(req, method, path)) {
            chain.doFilter(request, response);
            return;
        }

        PageRoutes.Route route = PageRoutes.match(path);
        if (route == null) {
            chain.doFilter(request, response);
            return;
        }

        Map<String, Object> loginUser = sessionUser(req);
        int role = loginUser == null ? -1 : intValue(loginUser.get("role"), -1);

        if (route.isPublic()) {
            if (loginUser != null && "/login".equals(path)) {
                resp.sendRedirect(ctx + PageRoutes.homeForRole(role));
                return;
            }
        } else {
            if (loginUser == null) {
                String query = req.getQueryString();
                String target = path + (query == null || query.isEmpty() ? "" : "?" + query);
                resp.sendRedirect(ctx + "/login?redirect="
                        + URLEncoder.encode(target, StandardCharsets.UTF_8));
                return;
            }
            if (!PageRoutes.roleAllowed(route, role)) {
                resp.sendRedirect(ctx + PageRoutes.homeForRole(role));
                return;
            }
        }

        req.setAttribute("pageTitle", route.title());
        req.setAttribute("activeMenu", route.activeMenu());
        if (route.pathId() != null) {
            req.setAttribute("pathId", route.pathId());
        }
        Map<String, Object> query = new LinkedHashMap<>();
        req.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0 && values[0] != null && !values[0].isEmpty()) {
                query.put(key, values[0]);
            }
        });
        if (route.pathId() != null) {
            query.putIfAbsent("id", route.pathId());
        }
        req.setAttribute("bootstrapJson", bootstrap(req, route, loginUser, query));
        req.getRequestDispatcher("/WEB-INF/views/" + route.jsp()).forward(req, resp);
    }

    private boolean isPageRequest(HttpServletRequest req, String method, String path) {
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            return false;
        }
        String accept = req.getHeader("Accept");
        if (accept == null || !accept.toLowerCase(java.util.Locale.ROOT).contains("text/html")) {
            return false;
        }
        return PageRoutes.match(path) != null;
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

    private Map<String, Object> sessionUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SESSION_USER);
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((k, v) -> copy.put(String.valueOf(k), v));
            return copy;
        }
        return null;
    }

    private int intValue(Object value, int fallback) {
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private String bootstrap(HttpServletRequest req, PageRoutes.Route route,
                             Map<String, Object> loginUser, Map<String, Object> query) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ctx", req.getContextPath());
        data.put("page", route.pageKey());
        data.put("pathId", route.pathId());
        data.put("query", query);
        data.put("user", loginUser);
        try {
            String json = ApiResponse.MAPPER.writeValueAsString(data);
            return json.replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
                    .replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        } catch (IOException e) {
            return "{}";
        }
    }
}
