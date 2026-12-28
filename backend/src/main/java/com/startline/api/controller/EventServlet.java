package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.service.EventService;
import com.startline.api.service.impl.EventServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/** 赛事与组别接口（12/22 通用增删改查模块一：赛事管理）。 */
@WebServlet(urlPatterns = {"/events", "/events/*", "/admin/events/*", "/admin/groups", "/admin/groups/*"})
public class EventServlet extends BaseApiServlet {

    private final EventService eventService = new EventServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.startsWith("/admin/") && role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        switch (path) {
            case "/events" -> {
                requireGet(method);
                boolean publicOnly = role(req) == 0;
                Map<String, Object> data = eventService.page(page(req), size(req), param(req, "keyword"),
                        intParam(req, "type"), intParam(req, "status"), publicOnly);
                ok(resp, data);
            }
            case "/admin/events/save" -> {
                requirePost(method);
                ok(resp, eventService.saveEvent(uid(req), body(req)));
            }
            case "/admin/events/status" -> {
                requirePost(method);
                Map<String, Object> body = body(req);
                Long id = positiveLong(body, "id", "请选择赛事");
                Integer status = Values.intVal(body, "status");
                if (status == null) {
                    throw ApiException.badRequest("请选择赛事状态");
                }
                ok(resp, eventService.changeStatus(id, status, uid(req)));
            }
            case "/admin/groups" -> {
                requireGet(method);
                Long eventId = positiveQueryLong(param(req, "eventId"), "请选择赛事");
                ok(resp, listOf(eventService.groups(eventId)));
            }
            case "/admin/groups/save" -> {
                requirePost(method);
                Map<String, Object> body = body(req);
                Long eventId = positiveLong(body, "eventId", "请选择赛事");
                ok(resp, eventService.saveGroup(eventId, body));
            }
            case "/admin/groups/delete" -> {
                requirePost(method);
                Map<String, Object> body = body(req);
                Long id = positiveLong(body, "id", "请选择要删除的组别");
                eventService.deleteGroup(id);
                ok(resp, null);
            }
            default -> {
                if (path.startsWith("/events/") && "GET".equals(method)) {
                    Long id = positiveQueryLong(path.substring("/events/".length()), "赛事 ID 不合法");
                    Map<String, Object> detail = eventService.detail(id);
                    if (role(req) == 0) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> event = (Map<String, Object>) detail.get("event");
                        Object status = event.get("status");
                        if (!(status instanceof Number number) || (number.intValue() != 1 && number.intValue() != 2)) {
                            throw ApiException.notFound("赛事不存在或已下架");
                        }
                    }
                    ok(resp, detail);
                    return;
                }
                throw ApiException.notFound("接口不存在");
            }
        }
    }

    private static void requireGet(String method) {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private static void requirePost(String method) {
        if (!"POST".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private static Integer intParam(HttpServletRequest req, String name) {
        String raw = req.getParameter(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("查询参数不合法");
        }
    }

    private static Long positiveQueryLong(String raw, String message) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest(message);
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw ApiException.badRequest(message);
            }
            return value;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest(message);
        }
    }

    private static Long positiveLong(Map<String, Object> body, String key, String message) {
        Long value = Values.longVal(body, key);
        if (value == null || value <= 0) {
            throw ApiException.badRequest(message);
        }
        return value;
    }
}
