package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.service.CheckinService;
import com.startline.api.service.impl.CheckinServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 检录签到接口（12/24 核心业务模块二）。 */
@WebServlet(urlPatterns = {"/referee/checkin", "/referee/checkins"})
public class CheckinServlet extends BaseApiServlet {

    private final CheckinService checkinService = new CheckinServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/referee/checkin" -> {
                if (!"POST".equals(method)) {
                    throw ApiException.badRequest("不支持的请求方法");
                }
                ok(resp, checkinService.checkin(uid(req), body(req)));
            }
            case "/referee/checkins" -> {
                if (!"GET".equals(method)) {
                    throw ApiException.badRequest("不支持的请求方法");
                }
                String raw = param(req, "eventId");
                long eventId;
                try {
                    eventId = Long.parseLong(raw == null ? "" : raw);
                } catch (NumberFormatException e) {
                    throw ApiException.badRequest("请选择赛事");
                }
                Integer status = null;
                String statusRaw = param(req, "status");
                if (statusRaw != null && !statusRaw.isBlank()) {
                    try {
                        status = Integer.parseInt(statusRaw.trim());
                    } catch (NumberFormatException e) {
                        throw ApiException.badRequest("签到状态不合法");
                    }
                }
                ok(resp, listOf(checkinService.list(eventId, param(req, "keyword"), status)));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }
}
