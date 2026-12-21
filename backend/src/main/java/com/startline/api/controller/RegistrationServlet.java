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
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 报名与审核接口：学生报名/取消、后台审核与资格复核。 */
@WebServlet(urlPatterns = {"/registrations", "/registrations/*", "/admin/registrations",
        "/admin/registrations/*"})
public class RegistrationServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if ("/registrations".equals(path)) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, create(req));
            return;
        }
        if ("/registrations/my".equals(path)) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, myRegistrations(req));
            return;
        }
        if (path.matches("/registrations/\\d+/cancel")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, cancel(req, path));
            return;
        }
        if ("/admin/registrations".equals(path)) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, adminRegistrations(req));
            return;
        }
        if ("/admin/registrations/recheck".equals(path)) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, recheckAll(req));
            return;
        }
        if (path.matches("/admin/registrations/\\d+/review")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, review(req, path));
            return;
        }
        throw ApiException.notFound("接口不存在");
    }

    private Map<String, Object> create(HttpServletRequest req) throws IOException {
        long uid = uid(req);
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        Long groupId = Values.longVal(body, "groupId");
        String emergencyName = Values.str(body, "emergencyName", "");
        String emergencyPhone = Values.str(body, "emergencyPhone", "");
        String clothesSize = Values.str(body, "clothesSize", "");
        if (eventId == null || groupId == null) {
            throw ApiException.badRequest("请选择赛事与组别");
        }
        if (emergencyName.isEmpty()) {
            throw ApiException.badRequest("请输入紧急联系人姓名");
        }
        if (!emergencyPhone.matches("1\\d{10}")) {
            throw ApiException.badRequest("紧急联系人手机号格式不正确");
        }
        if (clothesSize.isEmpty()) {
            throw ApiException.badRequest("请选择服装尺码");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> event = store.find("events", eventId);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        if (Values.intVal(event, "status", 0) != 1) {
            throw ApiException.business("当前赛事不在报名中");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime signStart = ApiUtil.parseDateTime(Values.str(event, "signStart"));
        LocalDateTime signEnd = ApiUtil.parseDateTime(Values.str(event, "signEnd"));
        if (signStart != null && now.isBefore(signStart)) {
            throw ApiException.business("报名尚未开始");
        }
        if (signEnd != null && now.isAfter(signEnd)) {
            throw ApiException.business("报名已截止");
        }
        Map<String, Object> group = store.find("groups", groupId);
        if (group == null || !eventId.equals(Values.longVal(group, "eventId"))) {
            throw ApiException.notFound("报名组别不存在");
        }
        if (Values.intVal(group, "status", 1) != 1) {
            throw ApiException.business("该组别已停用");
        }
        Map<String, Object> user = store.find("users", uid);
        if (user == null || Values.intVal(user, "status", 1) != 1) {
            throw ApiException.business("账号状态异常，无法报名");
        }
        int genderLimit = Values.intVal(group, "genderLimit", 0);
        if (genderLimit != 0 && Values.intVal(user, "gender", 0) != genderLimit) {
            throw ApiException.business(genderLimit == 1 ? "该组别仅限男生报名" : "该组别仅限女生报名");
        }
        long quota = Values.longVal(group, "quota", 0);
        long signed = Values.longVal(group, "signedCount", 0);
        if (quota > 0 && signed >= quota) {
            throw ApiException.business("该组别名额已满");
        }
        Map<String, Object> existing = null;
        for (Map<String, Object> item : store.all("registrations")) {
            if (eventId.equals(Values.longVal(item, "eventId")) && uid == Values.longVal(item, "userId", -1)) {
                existing = item;
                break;
            }
        }
        if (existing != null) {
            int status = Values.intVal(existing, "status", 0);
            if (status == 0 || status == 1) {
                throw ApiException.conflict("您已报名该赛事，请勿重复提交");
            }
        }
        Map<String, Object> row = existing == null ? new LinkedHashMap<>() : existing;
        if (existing == null) {
            row.put("userId", uid);
            row.put("eventId", eventId);
            row.put("createTime", ApiStore.now());
        }
        row.put("groupId", groupId);
        row.put("emergencyName", emergencyName.trim());
        row.put("emergencyPhone", emergencyPhone.trim());
        row.put("clothesSize", clothesSize.trim());
        row.put("status", 0);
        row.put("reviewBy", null);
        row.put("reviewTime", null);
        row.put("rejectReason", null);
        row.put("recheckStatus", 0);
        row.put("recheckReason", null);
        row.put("updateTime", ApiStore.now());
        row.remove("bibNo");
        Map<String, Object> saved = existing == null ? store.add("registrations", row) : row;
        long id = Values.longVal(saved, "id", 0);
        String bib = generateBib(store, id);
        saved.put("bibNo", bib);
        group.put("signedCount", signed + 1);
        store.persist();
        Map<String, Object> data = view(store, saved);
        data.put("bibNo", bib);
        return data;
    }

    private String generateBib(ApiStore store, long id) {
        long suffix = id;
        String bib = String.format("2026%03d", suffix);
        while (hasBib(store, bib, id)) {
            suffix++;
            bib = String.format("2026%03d", suffix);
        }
        return bib;
    }

    private boolean hasBib(ApiStore store, String bib, long currentId) {
        for (Map<String, Object> item : store.all("registrations")) {
            if (Values.longVal(item, "id", 0) == currentId) {
                continue;
            }
            if (bib.equals(Values.str(item, "bibNo"))) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Object> myRegistrations(HttpServletRequest req) {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        String eventId = param(req, "eventId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("registrations"), row -> {
            if (Values.longVal(row, "userId", -1) != uid) {
                return false;
            }
            if (!ApiUtil.equalsValue(status, row.get("status")) || !ApiUtil.equalsValue(eventId, row.get("eventId"))) {
                return false;
            }
            return ApiUtil.matchesKeyword(keyword, eventName(store, row), bibNo(row), groupName(store, row));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = rows.stream().map(row -> view(store, row)).toList();
        return pageOf(req, views);
    }

    private Map<String, Object> cancel(HttpServletRequest req, String path) {
        long uid = uid(req);
        long id = idFromPath(path, 2);
        ApiStore store = ApiStore.get();
        Map<String, Object> reg = store.find("registrations", id);
        if (reg == null) {
            throw ApiException.notFound("报名记录不存在");
        }
        if (Values.longVal(reg, "userId", -1) != uid) {
            throw ApiException.forbidden("无权取消该报名");
        }
        int status = Values.intVal(reg, "status", 0);
        if (status != 0 && status != 1) {
            throw ApiException.business("当前报名状态不可取消");
        }
        reg.put("status", 3);
        reg.put("updateTime", ApiStore.now());
        releaseGroup(store, reg);
        store.persist();
        return view(store, reg);
    }

    private Map<String, Object> adminRegistrations(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String eventId = param(req, "eventId");
        String status = param(req, "status");
        String groupId = param(req, "groupId");
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("registrations"), row -> {
            if (!ApiUtil.equalsValue(eventId, row.get("eventId"))
                    || !ApiUtil.equalsValue(status, row.get("status"))
                    || !ApiUtil.equalsValue(groupId, row.get("groupId"))) {
                return false;
            }
            Map<String, Object> user = store.find("users", row.get("userId"));
            return ApiUtil.matchesKeyword(keyword, Values.str(user, "realName"), Values.str(user, "studentNo"),
                    row.get("bibNo"));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = rows.stream().map(row -> view(store, row)).toList();
        return pageOf(req, views);
    }

    private Map<String, Object> review(HttpServletRequest req, String path) throws IOException {
        long id = idFromPath(path, 3);
        Map<String, Object> body = body(req);
        boolean pass = Values.boolVal(body, "pass", false);
        String remark = Values.str(body, "remark", "");
        ApiStore store = ApiStore.get();
        Map<String, Object> reg = store.find("registrations", id);
        if (reg == null) {
            throw ApiException.notFound("报名记录不存在");
        }
        if (Values.intVal(reg, "status", 0) != 0) {
            throw ApiException.conflict("该报名已处理，请勿重复审核");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (pass) {
            reg.put("status", 1);
            reg.put("reviewBy", uid(req));
            reg.put("reviewTime", ApiStore.now());
            reg.put("rejectReason", null);
            Map<String, Object> recheck = performRecheck(store, reg);
            data.put("recheck", recheck);
            data.put("passed", recheck.get("passed"));
            data.put("reason", recheck.get("reason"));
        } else {
            if (remark.isBlank()) {
                throw ApiException.badRequest("请填写驳回原因");
            }
            reg.put("status", 2);
            reg.put("reviewBy", uid(req));
            reg.put("reviewTime", ApiStore.now());
            reg.put("rejectReason", remark.trim());
            reg.put("recheckStatus", 0);
            reg.put("recheckReason", null);
            releaseGroup(store, reg);
        }
        reg.put("updateTime", ApiStore.now());
        store.persist();
        data.put("registration", view(store, reg));
        return data;
    }

    private Map<String, Object> recheckAll(HttpServletRequest req) throws IOException {
        Long eventId = Values.longVal(body(req), "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择要复核的赛事");
        }
        ApiStore store = ApiStore.get();
        if (store.find("events", eventId) == null) {
            throw ApiException.notFound("赛事不存在");
        }
        int total = 0;
        int passed = 0;
        int failed = 0;
        for (Map<String, Object> reg : store.all("registrations")) {
            if (!eventId.equals(Values.longVal(reg, "eventId")) || Values.intVal(reg, "status", 0) != 1) {
                continue;
            }
            Map<String, Object> recheck = performRecheck(store, reg);
            total++;
            if (Boolean.TRUE.equals(recheck.get("passed"))) {
                passed++;
            } else {
                failed++;
            }
        }
        store.persist();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total);
        data.put("passed", passed);
        data.put("failed", failed);
        return data;
    }

    private Map<String, Object> performRecheck(ApiStore store, Map<String, Object> reg) {
        String reason = null;
        Map<String, Object> user = store.find("users", reg.get("userId"));
        Map<String, Object> group = store.find("groups", reg.get("groupId"));
        Map<String, Object> event = store.find("events", reg.get("eventId"));
        if (user == null || Values.intVal(user, "status", 1) != 1) {
            reason = "学生账号不存在或已停用";
        } else if (group == null || Values.intVal(group, "status", 1) != 1) {
            reason = "报名组别不存在或已停用";
        } else {
            int genderLimit = Values.intVal(group, "genderLimit", 0);
            if (genderLimit != 0 && Values.intVal(user, "gender", 0) != genderLimit) {
                reason = "学生性别不符合组别要求";
            }
        }
        if (reason == null && Values.intVal(event, "type", 1) == 1) {
            long uid = Values.longVal(reg, "userId", 0);
            String term = currentTerm();
            Map<String, Object> eligibility = null;
            for (Map<String, Object> item : store.all("fitnessEligibility")) {
                if (Values.longVal(item, "userId", -1) == uid && term.equals(Values.str(item, "term"))) {
                    eligibility = item;
                    break;
                }
            }
            if (eligibility != null) {
                int status = Values.intVal(eligibility, "status", 0);
                if (status == 1 || status == 3) {
                    reason = "体测补测资格未通过：" + Values.str(eligibility, "reason", "体测成绩不合格");
                }
            }
        }
        boolean passed = reason == null;
        reg.put("recheckStatus", passed ? 1 : 2);
        reg.put("recheckReason", reason);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("passed", passed);
        result.put("passedValue", passed);
        result.put("reason", reason);
        return result;
    }

    private String currentTerm() {
        int year = LocalDateTime.now().getYear();
        int month = LocalDateTime.now().getMonthValue();
        if (month >= 8) {
            return year + "-" + (year + 1) + "-1";
        }
        return (year - 1) + "-" + year + "-2";
    }

    private void releaseGroup(ApiStore store, Map<String, Object> reg) {
        Map<String, Object> group = store.find("groups", reg.get("groupId"));
        if (group != null) {
            long signed = Values.longVal(group, "signedCount", 0);
            group.put("signedCount", Math.max(0, signed - 1));
        }
    }

    private Map<String, Object> view(ApiStore store, Map<String, Object> reg) {
        Map<String, Object> view = new LinkedHashMap<>(reg);
        Map<String, Object> event = store.find("events", reg.get("eventId"));
        Map<String, Object> group = store.find("groups", reg.get("groupId"));
        Map<String, Object> user = store.find("users", reg.get("userId"));
        view.put("eventName", event == null ? null : event.get("name"));
        view.put("groupName", group == null ? null : group.get("name"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("collegeName", user == null || user.get("collegeId") == null ? null
                : collegeName(store, user.get("collegeId")));
        return view;
    }

    private String collegeName(ApiStore store, Object collegeId) {
        Map<String, Object> college = store.find("colleges", collegeId);
        return college == null ? null : Values.str(college, "name");
    }

    private String eventName(ApiStore store, Map<String, Object> reg) {
        Map<String, Object> event = store.find("events", reg.get("eventId"));
        return event == null ? null : Values.str(event, "name");
    }

    private String groupName(ApiStore store, Map<String, Object> reg) {
        Map<String, Object> group = store.find("groups", reg.get("groupId"));
        return group == null ? null : Values.str(group, "name");
    }

    private String bibNo(Map<String, Object> reg) {
        return Values.str(reg, "bibNo");
    }

    private long idFromPath(String path, int index) {
        String[] parts = path.split("/");
        if (index >= parts.length) {
            throw ApiException.badRequest("路径参数缺失");
        }
        try {
            return Long.parseLong(parts[index]);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("路径参数不合法");
        }
    }
}
