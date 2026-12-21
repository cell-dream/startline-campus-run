package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.store.ApiStore;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 赛事与组别接口：公开列表/详情、后台赛事维护与组别维护。 */
@WebServlet(urlPatterns = {"/events", "/events/*", "/admin/events/save", "/admin/events/status",
        "/admin/groups", "/admin/groups/save", "/admin/groups/delete"})
public class EventServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if ("/events".equals(path)) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, listEvents(req));
            return;
        }
        if (path.matches("/events/\\d+")) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, eventDetail(path));
            return;
        }
        switch (path) {
            case "/admin/events/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveEvent(req));
            }
            case "/admin/events/status" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, updateStatus(req));
            }
            case "/admin/groups" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listGroups(req));
            }
            case "/admin/groups/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveGroup(req));
            }
            case "/admin/groups/delete" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, deleteGroup(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listEvents(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String type = param(req, "type");
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("events"), row ->
                ApiUtil.equalsValue(type, row.get("type"))
                        && ApiUtil.equalsValue(status, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("name"), row.get("location"),
                        row.get("description")));
        ApiUtil.sortByIdAsc(rows);
        for (Map<String, Object> row : rows) {
            long eventId = Values.longVal(row, "id", 0);
            long groupCount = store.where("groups", g -> Values.longVal(g, "eventId", 0) == eventId).size();
            row.put("groupCount", groupCount);
        }
        return pageOf(req, rows);
    }

    private Map<String, Object> eventDetail(String path) {
        Long id = lastId(path);
        ApiStore store = ApiStore.get();
        Map<String, Object> event = id == null ? null : store.find("events", id);
        if (event == null) {
            throw ApiException.notFound("赛事不存在或已下架");
        }
        List<Map<String, Object>> groups = store.where("groups",
                row -> id.equals(Values.longVal(row, "eventId")));
        ApiUtil.sortByIdAsc(groups);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event", event);
        data.put("groups", groups);
        return data;
    }

    private Map<String, Object> saveEvent(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String name = Values.str(body, "name", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入赛事名称");
        }
        int type = Values.intVal(body, "type", 1);
        if (type < 1 || type > 4) {
            throw ApiException.badRequest("赛事类型不合法");
        }
        String location = Values.str(body, "location", "");
        if (location.isEmpty()) {
            throw ApiException.badRequest("请输入比赛地点");
        }
        String eventDate = Values.str(body, "eventDate", "");
        String signStart = Values.str(body, "signStart", "");
        String signEnd = Values.str(body, "signEnd", "");
        if (eventDate.isEmpty() || signStart.isEmpty() || signEnd.isEmpty()) {
            throw ApiException.badRequest("请填写比赛日期与报名起止时间");
        }
        LocalDateTime start = ApiUtil.parseDateTime(signStart);
        LocalDateTime end = ApiUtil.parseDateTime(signEnd);
        if (start == null || end == null) {
            throw ApiException.badRequest("报名时间格式不正确");
        }
        if (!start.isBefore(end)) {
            throw ApiException.badRequest("报名截止时间必须晚于开始时间");
        }
        ApiStore store = ApiStore.get();
        Long id = Values.longVal(body, "id");
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            Map<String, Object> existing = store.find("events", id);
            if (existing == null) {
                throw ApiException.notFound("赛事不存在");
            }
            row.put("createBy", existing.get("createBy"));
            row.put("createTime", existing.get("createTime"));
            row.put("status", existing.get("status"));
            row.put("id", id);
        } else {
            row.put("createBy", uid(req));
            row.put("createTime", ApiStore.now());
            row.put("status", Values.intVal(body, "status", 0));
        }
        row.put("name", name.trim());
        row.put("type", type);
        row.put("description", Values.str(body, "description", ""));
        row.put("location", location.trim());
        row.put("eventDate", eventDate);
        row.put("signStart", signStart);
        row.put("signEnd", signEnd);
        row.put("cover", Values.str(body, "cover", null));
        Map<String, Object> saved = store.upsert("events", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> updateStatus(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Integer status = Values.intVal(body, "status");
        if (id == null || status == null) {
            throw ApiException.badRequest("缺少赛事 ID 或状态");
        }
        if (status < 0 || status > 3) {
            throw ApiException.badRequest("赛事状态不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> event = store.find("events", id);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        event.put("status", status);
        event.put("updateTime", ApiStore.now());
        store.persist();
        return event;
    }

    private Map<String, Object> listGroups(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String eventId = param(req, "eventId");
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("groups"), row ->
                ApiUtil.equalsValue(eventId, row.get("eventId"))
                        && ApiUtil.equalsValue(status, row.get("status")));
        ApiUtil.sortByIdAsc(rows);
        return listOf(rows);
    }

    private Map<String, Object> saveGroup(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("缺少赛事 ID");
        }
        ApiStore store = ApiStore.get();
        if (store.find("events", eventId) == null) {
            throw ApiException.notFound("赛事不存在");
        }
        String name = Values.str(body, "name", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入组别名称");
        }
        Long id = Values.longVal(body, "id");
        long quota = Values.longVal(body, "quota", 0);
        if (quota < 0) {
            throw ApiException.badRequest("名额不能为负数");
        }
        int genderLimit = Values.intVal(body, "genderLimit", 0);
        if (genderLimit < 0 || genderLimit > 2) {
            throw ApiException.badRequest("性别限制不合法");
        }
        Map<String, Object> existing = id == null ? null : store.find("groups", id);
        if (id != null && existing == null) {
            throw ApiException.notFound("组别不存在");
        }
        long signedCount = existing == null ? 0 : Values.longVal(existing, "signedCount", 0);
        if (quota < signedCount) {
            throw ApiException.business("名额不能小于已报名人数 " + signedCount);
        }
        for (Map<String, Object> item : store.all("groups")) {
            if (existing != null && existing == item) {
                continue;
            }
            if (eventId.equals(Values.longVal(item, "eventId"))
                    && name.equalsIgnoreCase(Values.str(item, "name"))) {
                throw ApiException.conflict("该赛事下已存在同名组别");
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            row.put("id", id);
            row.putAll(existing);
        } else {
            row.put("signedCount", 0);
            row.put("createTime", ApiStore.now());
        }
        row.put("eventId", eventId);
        row.put("name", name.trim());
        row.put("distanceKm", Values.doubleVal(body, "distanceKm") == null ? 0
                : ApiUtil.round(Values.doubleVal(body, "distanceKm"), 2));
        row.put("quota", quota);
        row.put("fee", Values.doubleVal(body, "fee") == null ? 0 : ApiUtil.round(Values.doubleVal(body, "fee"), 2));
        row.put("genderLimit", genderLimit);
        row.put("status", Values.intVal(body, "status", 1));
        row.put("updateTime", ApiStore.now());
        Map<String, Object> saved = store.upsert("groups", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> deleteGroup(HttpServletRequest req) throws IOException {
        Long id = Values.longVal(body(req), "id");
        if (id == null) {
            throw ApiException.badRequest("缺少组别 ID");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> group = store.find("groups", id);
        if (group == null) {
            throw ApiException.notFound("组别不存在");
        }
        long used = store.where("registrations",
                row -> id.equals(Values.longVal(row, "groupId"))).size();
        if (used > 0) {
            throw ApiException.business("该组别已有报名记录，无法删除，可改为停用");
        }
        store.remove("groups", id);
        store.persist();
        return null;
    }
}
