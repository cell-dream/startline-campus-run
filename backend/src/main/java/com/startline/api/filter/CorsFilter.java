package com.startline.api.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 可选跨域过滤器：仅当显式配置 cors.allowOrigin 时生效。
 * 项目采用 JSP 同源部署，默认不启用跨域。
 */
@WebFilter("/*")
public class CorsFilter implements Filter {

    private String allowedOrigin = "";

    @Override
    public void init(FilterConfig filterConfig) {
        String configured = filterConfig.getInitParameter("allowOrigin");
        if (configured == null || configured.isBlank()) {
            configured = filterConfig.getServletContext().getInitParameter("cors.allowOrigin");
        }
        if (configured != null && !configured.isBlank()) {
            allowedOrigin = configured.trim();
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String origin = req.getHeader("Origin");
        boolean originAllowed = !allowedOrigin.isEmpty() && allowedOrigin.equals(origin);
        if (originAllowed) {
            resp.setHeader("Access-Control-Allow-Origin", origin);
            resp.setHeader("Access-Control-Allow-Credentials", "true");
            resp.setHeader("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
            resp.setHeader("Access-Control-Allow-Headers", "Content-Type,Authorization");
            resp.setHeader("Access-Control-Max-Age", "3600");
        }

        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            resp.setStatus(originAllowed ? HttpServletResponse.SC_NO_CONTENT : HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        chain.doFilter(request, response);
    }
}
