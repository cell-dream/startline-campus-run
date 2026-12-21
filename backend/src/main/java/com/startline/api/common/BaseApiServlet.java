package com.startline.api.common;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** API Servlet 基类：统一解析路径/查询参数、分发请求并兜底异常为 {code,msg,data}。 */
public abstract class BaseApiServlet extends HttpServlet {

    protected final Logger log = Logger.getLogger(getClass().getName());

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setCharacterEncoding("UTF-8");
        try {
            route(req, resp, req.getMethod().toUpperCase(), path(req));
        } catch (ApiException e) {
            ApiResponse.fail(resp, e.getHttpStatus(), e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.log(Level.SEVERE, "接口处理异常：" + req.getMethod() + " " + req.getRequestURI(), e);
            ApiResponse.fail(resp, 500, 5000, "系统异常，请稍后重试");
        }
    }

    protected abstract void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException;

    protected String path(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String context = req.getContextPath();
        String path = context == null || context.isEmpty() ? uri : uri.substring(context.length());
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    protected String param(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null ? null : value.trim();
    }

    protected String param(HttpServletRequest req, String name, String defaultValue) {
        String value = param(req, name);
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    protected int page(HttpServletRequest req) {
        return parsePositiveInt(param(req, "page"), 1);
    }

    protected int size(HttpServletRequest req) {
        String raw = param(req, "size");
        if (raw == null || raw.isEmpty()) {
            raw = param(req, "pageSize");
        }
        return Math.min(parsePositiveInt(raw, 10), 100);
    }

    private int parsePositiveInt(String raw, int defaultValue) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return value > 0 ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    protected Map<String, Object> body(HttpServletRequest req) throws IOException {
        return ApiResponse.readJson(req);
    }

    protected long uid(HttpServletRequest req) {
        Object uid = req.getAttribute("uid");
        if (uid instanceof Number number) {
            return number.longValue();
        }
        throw ApiException.unauthorized("未认证或登录已过期");
    }

    protected int role(HttpServletRequest req) {
        Object role = req.getAttribute("role");
        return role instanceof Number number ? number.intValue() : -1;
    }

    protected Map<String, Object> queryParams(HttpServletRequest req) {
        Map<String, Object> params = new LinkedHashMap<>();
        req.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0 && values[0] != null && !values[0].isBlank()) {
                params.put(key, values[0].trim());
            }
        });
        return params;
    }

    protected Long lastId(String path) {
        int index = path.lastIndexOf('/');
        if (index < 0 || index == path.length() - 1) {
            return null;
        }
        try {
            return Long.parseLong(path.substring(index + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected void require(boolean condition, int code, String message) {
        if (!condition) {
            throw code == 2001 ? ApiException.business(message)
                    : code == 2002 ? ApiException.conflict(message)
                    : code == 2003 ? ApiException.notFound(message)
                    : ApiException.badRequest(message);
        }
    }

    protected void require(boolean condition, String message) {
        if (!condition) {
            throw ApiException.badRequest(message);
        }
    }

    protected void ok(HttpServletResponse resp, Object data) throws IOException {
        ApiResponse.ok(resp, data);
    }

    /** 统一分页包装：返回 {page,size,total,pages,list}。 */
    protected Map<String, Object> pageOf(HttpServletRequest req, List<Map<String, Object>> rows) {
        return ApiResponse.page(rows, page(req), size(req));
    }

    protected Map<String, Object> listOf(List<Map<String, Object>> rows) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", rows);
        data.put("total", rows.size());
        return data;
    }
}
