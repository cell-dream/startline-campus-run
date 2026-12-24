package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.service.ResultService;
import com.startline.api.service.impl.ResultServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 路跑成绩接口（12/24 核心业务模块二：成绩录入、排名重算、成绩查询、导出）。 */
@WebServlet(urlPatterns = {"/referee/results", "/results", "/results/*"})
public class ResultServlet extends BaseApiServlet {

    private final ResultService resultService = new ResultServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/referee/results" -> {
                requireMethod(method, "POST");
                ok(resp, resultService.save(uid(req), body(req)));
            }
            case "/results" -> {
                requireMethod(method, "GET");
                Long eventId = optionalLongParam(req, "eventId");
                Long groupId = optionalLongParam(req, "groupId");
                boolean includePending = role(req) == 2;
                ok(resp, listOf(resultService.list(eventId, groupId, param(req, "keyword"), includePending)));
            }
            case "/results/my" -> {
                requireMethod(method, "GET");
                ok(resp, listOf(resultService.my(uid(req))));
            }
            case "/results/export" -> {
                requireMethod(method, "GET");
                if (role(req) != 1) {
                    throw ApiException.forbidden("只有管理员可以导出成绩榜");
                }
                String raw = param(req, "eventId");
                long eventId;
                try {
                    eventId = Long.parseLong(raw == null ? "" : raw);
                } catch (NumberFormatException e) {
                    throw ApiException.badRequest("请选择赛事");
                }
                String csv = resultService.exportCsv(eventId);
                resp.setContentType("text/csv;charset=UTF-8");
                resp.setHeader("Content-Disposition", "attachment; filename=\"results.csv\"");
                resp.getWriter().write('\uFEFF');
                resp.getWriter().write(csv);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private static void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private static Long optionalLongParam(HttpServletRequest req, String name) {
        String raw = req.getParameter(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("查询参数不合法");
        }
    }
}
