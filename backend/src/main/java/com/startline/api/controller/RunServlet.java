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
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 阳光长跑接口：学生任务/路线/提交记录与后台任务、路线、审核、异常处理。 */
@WebServlet(urlPatterns = {"/run/tasks", "/run/records", "/run/records/my", "/run/routes",
        "/admin/run/tasks", "/admin/run/tasks/save", "/admin/run/tasks/status", "/admin/run/routes",
        "/admin/run/routes/save", "/admin/run/checkpoints/save", "/admin/run/records",
        "/admin/run/records/*", "/admin/run/anomalies", "/admin/run/anomalies/*"})
public class RunServlet extends BaseApiServlet {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.matches("/admin/run/records/\\d+/review")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, reviewRecord(req, path));
            return;
        }
        if (path.matches("/admin/run/anomalies/\\d+/handle")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, handleAnomaly(req, path));
            return;
        }
        switch (path) {
            case "/run/tasks" -> {
                requireGet(method);
                ok(resp, studentTasks(req));
            }
            case "/run/routes" -> {
                requireGet(method);
                ok(resp, studentRoutes());
            }
            case "/run/records" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, createRecord(req));
            }
            case "/run/records/my" -> {
                requireGet(method);
                ok(resp, myRecords(req));
            }
            case "/admin/run/tasks" -> {
                requireGet(method);
                ok(resp, adminTasks(req));
            }
            case "/admin/run/tasks/save" -> {
                requirePost(method);
                ok(resp, saveTask(req));
            }
            case "/admin/run/tasks/status" -> {
                requirePost(method);
                ok(resp, updateTaskStatus(req));
            }
            case "/admin/run/routes" -> {
                requireGet(method);
                ok(resp, adminRoutes());
            }
            case "/admin/run/routes/save" -> {
                requirePost(method);
                ok(resp, saveRoute(req));
            }
            case "/admin/run/checkpoints/save" -> {
                requirePost(method);
                ok(resp, saveCheckpoint(req));
            }
            case "/admin/run/records" -> {
                requireGet(method);
                ok(resp, adminRecords(req));
            }
            case "/admin/run/anomalies" -> {
                requireGet(method);
                ok(resp, anomalies(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void requireGet(String method) {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private void requirePost(String method) {
        if (!"POST".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private Map<String, Object> studentTasks(HttpServletRequest req) {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> rows = store.where("runTasks", row -> Values.intVal(row, "status", 1) == 1);
        ApiUtil.sortByIdAsc(rows);
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> task : rows) {
            Map<String, Object> view = new LinkedHashMap<>(task);
            long taskId = Values.longVal(task, "id", 0);
            long completed = store.where("runRecords", record ->
                    Values.longVal(record, "userId", -1) == uid
                            && Values.longVal(record, "taskId", -1) == taskId
                            && Values.intVal(record, "status", 0) == 1).size();
            view.put("completedTimes", completed);
            view.put("completedCount", completed);
            view.put("approvedCount", completed);
            views.add(view);
        }
        return listOf(views);
    }

    private Map<String, Object> studentRoutes() {
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> routes = store.where("runRoutes", row -> Values.intVal(row, "status", 1) == 1);
        ApiUtil.sortByIdAsc(routes);
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> route : routes) {
            views.add(routeView(store, route));
        }
        return listOf(views);
    }

    private Map<String, Object> routeView(ApiStore store, Map<String, Object> route) {
        Map<String, Object> view = new LinkedHashMap<>(route);
        long routeId = Values.longVal(route, "id", 0);
        List<Map<String, Object>> checkpoints = store.where("runCheckpoints",
                row -> Values.longVal(row, "routeId", -1) == routeId);
        checkpoints.sort(Comparator.comparingInt(row -> Values.intVal(row, "seq", 0)));
        view.put("checkpoints", checkpoints);
        view.put("checkpointList", checkpoints);
        return view;
    }

    private Map<String, Object> createRecord(HttpServletRequest req) throws IOException {
        long uid = uid(req);
        Map<String, Object> body = body(req);
        Long taskId = Values.longVal(body, "taskId");
        Long routeId = Values.longVal(body, "routeId");
        if (taskId == null || routeId == null) {
            throw ApiException.badRequest("请选择跑步任务与路线");
        }
        LocalDateTime start = ApiUtil.parseDateTime(Values.str(body, "startTime"));
        LocalDateTime end = ApiUtil.parseDateTime(Values.str(body, "endTime"));
        if (start == null || end == null) {
            throw ApiException.badRequest("请选择正确的开始与结束时间");
        }
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("结束时间必须晚于开始时间");
        }
        Double distance = ApiUtil.number(body.get("distanceM"));
        if (distance == null || distance <= 0) {
            throw ApiException.badRequest("请输入有效的本次里程");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> task = store.find("runTasks", taskId);
        if (task == null) {
            throw ApiException.notFound("跑步任务不存在");
        }
        if (Values.intVal(task, "status", 1) != 1) {
            throw ApiException.business("该跑步任务已停用");
        }
        Map<String, Object> route = store.find("runRoutes", routeId);
        if (route == null || Values.intVal(route, "status", 1) != 1) {
            throw ApiException.business("跑步路线不存在或已停用");
        }
        List<Map<String, Object>> routeCheckpoints = store.where("runCheckpoints",
                row -> Values.longVal(row, "routeId", -1) == routeId && Values.intVal(row, "status", 1) == 1);
        routeCheckpoints.sort(Comparator.comparingInt(row -> Values.intVal(row, "seq", 0)));
        List<String> expectedIds = routeCheckpoints.stream()
                .map(row -> String.valueOf(Values.longVal(row, "id", 0))).toList();
        List<String> submittedIds = new ArrayList<>();
        for (Object id : Values.strList(body, "checkpointIds")) {
            submittedIds.add(String.valueOf(id));
        }
        long duration = Duration.between(start, end).getSeconds();
        long distanceM = Math.round(distance);
        long avgPaceS = Math.round(duration * 1000.0 / distanceM);
        int paceMin = Values.intVal(task, "paceMinS", 0);
        int paceMax = Values.intVal(task, "paceMaxS", Integer.MAX_VALUE);
        int minDistance = Values.intVal(task, "minDistanceM", 0);
        int maxDistance = Values.intVal(task, "maxDistanceM", Integer.MAX_VALUE);
        LocalDate runDate = start.toLocalDate();
        LocalDate taskStart = ApiUtil.parseDate(Values.str(task, "startDate"));
        LocalDate taskEnd = ApiUtil.parseDate(Values.str(task, "endDate"));

        int anomalyType = 0;
        String detail = null;
        if (avgPaceS < paceMin || avgPaceS > paceMax) {
            anomalyType = 1;
            detail = "平均配速 " + avgPaceS + " 秒/公里超出允许范围 " + paceMin + " ~ " + paceMax + " 秒/公里";
        } else if (!expectedIds.equals(submittedIds)) {
            anomalyType = 2;
            detail = "打卡点序列不完整或顺序错误，应依次完成：" + String.join(",", expectedIds);
        } else if (distanceM < minDistance || distanceM > maxDistance) {
            anomalyType = 3;
            detail = "本次里程 " + distanceM + " 米超出任务要求 " + minDistance + " ~ " + maxDistance + " 米";
        } else if ((taskStart != null && runDate.isBefore(taskStart))
                || (taskEnd != null && runDate.isAfter(taskEnd))) {
            anomalyType = 4;
            detail = "跑步日期 " + runDate + " 不在任务有效期内";
        }

        StringBuilder checkpointSeq = new StringBuilder();
        for (Map<String, Object> checkpoint : routeCheckpoints) {
            if (checkpointSeq.length() > 0) {
                checkpointSeq.append(',');
            }
            checkpointSeq.append(Values.intVal(checkpoint, "seq", 0));
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("userId", uid);
        row.put("taskId", taskId);
        row.put("routeId", routeId);
        row.put("startTime", ApiUtil.formatDateTime(start));
        row.put("endTime", ApiUtil.formatDateTime(end));
        row.put("runDate", runDate.format(DATE_FORMAT));
        row.put("distanceM", distanceM);
        row.put("distanceKm", ApiUtil.round(distanceM / 1000.0, 2));
        row.put("durationSeconds", duration);
        row.put("avgPaceS", avgPaceS);
        row.put("paceSeconds", avgPaceS);
        row.put("status", anomalyType == 0 ? 0 : 3);
        row.put("rejectReason", null);
        row.put("remark", detail);
        row.put("anomalyType", anomalyType);
        row.put("anomalyDetail", detail);
        row.put("checkpointSeq", checkpointSeq.toString());
        row.put("checkpointIds", String.join(",", submittedIds));
        row.put("createTime", ApiStore.now());
        Map<String, Object> saved = store.add("runRecords", row);
        if (anomalyType != 0) {
            Map<String, Object> anomaly = new LinkedHashMap<>();
            anomaly.put("recordId", saved.get("id"));
            anomaly.put("userId", uid);
            anomaly.put("anomalyType", anomalyType);
            anomaly.put("detail", detail);
            anomaly.put("status", 0);
            anomaly.put("runDate", runDate.format(DATE_FORMAT));
            anomaly.put("handledAt", null);
            anomaly.put("createTime", ApiStore.now());
            store.add("runAnomalies", anomaly);
        }
        store.persist();
        return recordView(store, saved);
    }

    private Map<String, Object> myRecords(HttpServletRequest req) {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("runRecords"), row ->
                Values.longVal(row, "userId", -1) == uid && ApiUtil.equalsValue(status, row.get("status")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(recordView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> adminTasks(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("runTasks"), row ->
                ApiUtil.equalsValue(status, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("term"), row.get("name")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        return pageOf(req, rows);
    }

    private Map<String, Object> saveTask(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String term = Values.str(body, "term", "");
        if (!term.matches("\\d{4}-\\d{4}-[12]")) {
            throw ApiException.badRequest("学期格式应为 2026-2027-1");
        }
        LocalDate startDate = ApiUtil.parseDate(Values.str(body, "startDate"));
        LocalDate endDate = ApiUtil.parseDate(Values.str(body, "endDate"));
        if (startDate == null || endDate == null) {
            throw ApiException.badRequest("请选择有效的开始与结束日期");
        }
        if (endDate.isBefore(startDate)) {
            throw ApiException.badRequest("结束日期不能早于开始日期");
        }
        int requiredTimes = Values.intVal(body, "requiredTimes", 1);
        if (requiredTimes < 1) {
            throw ApiException.badRequest("要求次数必须大于 0");
        }
        int minDistance = Values.intVal(body, "minDistanceM", 0);
        int maxDistance = Values.intVal(body, "maxDistanceM", 0);
        if (minDistance < 0 || maxDistance < minDistance) {
            throw ApiException.badRequest("里程范围不合法");
        }
        int paceMin = Values.intVal(body, "paceMinS", 0);
        int paceMax = Values.intVal(body, "paceMaxS", 0);
        if (paceMin <= 0 || paceMax < paceMin) {
            throw ApiException.badRequest("配速范围不合法");
        }
        ApiStore store = ApiStore.get();
        Long id = Values.longVal(body, "id");
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            Map<String, Object> existing = store.find("runTasks", id);
            if (existing == null) {
                throw ApiException.notFound("跑步任务不存在");
            }
            row.put("id", id);
            row.put("createTime", existing.get("createTime"));
        } else {
            row.put("createTime", ApiStore.now());
        }
        row.put("term", term);
        row.put("name", Values.str(body, "name", term + " 阳光长跑"));
        row.put("startDate", startDate.format(DATE_FORMAT));
        row.put("endDate", endDate.format(DATE_FORMAT));
        row.put("requiredTimes", requiredTimes);
        row.put("minDistanceM", minDistance);
        row.put("maxDistanceM", maxDistance);
        row.put("paceMinS", paceMin);
        row.put("paceMaxS", paceMax);
        row.put("status", Values.intVal(body, "status", 1));
        Map<String, Object> saved = store.upsert("runTasks", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> updateTaskStatus(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Integer status = Values.intVal(body, "status");
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw ApiException.badRequest("参数不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> task = store.find("runTasks", id);
        if (task == null) {
            throw ApiException.notFound("跑步任务不存在");
        }
        task.put("status", status);
        task.put("updateTime", ApiStore.now());
        store.persist();
        return task;
    }

    private Map<String, Object> adminRoutes() {
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> routes = new ArrayList<>(store.all("runRoutes"));
        ApiUtil.sortByIdAsc(routes);
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> route : routes) {
            views.add(routeView(store, route));
        }
        return listOf(views);
    }

    private Map<String, Object> saveRoute(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String name = Values.str(body, "name", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入路线名称");
        }
        double distanceM = Values.doubleVal(body, "distanceM") == null ? 0 : Values.doubleVal(body, "distanceM");
        if (distanceM <= 0) {
            throw ApiException.badRequest("路线距离必须大于 0");
        }
        ApiStore store = ApiStore.get();
        Long id = Values.longVal(body, "id");
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            if (store.find("runRoutes", id) == null) {
                throw ApiException.notFound("路线不存在");
            }
            row.put("id", id);
        }
        row.put("name", name.trim());
        row.put("distanceM", Math.round(distanceM));
        row.put("status", Values.intVal(body, "status", 1));
        row.put("updateTime", ApiStore.now());
        Map<String, Object> saved = store.upsert("runRoutes", row);
        if (saved.get("createTime") == null) {
            saved.put("createTime", ApiStore.now());
        }
        store.persist();
        return routeView(store, saved);
    }

    private Map<String, Object> saveCheckpoint(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long routeId = Values.longVal(body, "routeId");
        if (routeId == null) {
            throw ApiException.badRequest("请选择所属路线");
        }
        ApiStore store = ApiStore.get();
        if (store.find("runRoutes", routeId) == null) {
            throw ApiException.notFound("路线不存在");
        }
        String name = Values.str(body, "name", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入打卡点名称");
        }
        int seq = Values.intVal(body, "seq", 0);
        if (seq < 1) {
            throw ApiException.badRequest("打卡顺序号必须大于 0");
        }
        Double longitude = Values.doubleVal(body, "longitude");
        Double latitude = Values.doubleVal(body, "latitude");
        if (longitude == null || longitude < -180 || longitude > 180) {
            throw ApiException.badRequest("经度范围 -180 ~ 180");
        }
        if (latitude == null || latitude < -90 || latitude > 90) {
            throw ApiException.badRequest("纬度范围 -90 ~ 90");
        }
        Long id = Values.longVal(body, "id");
        if (id != null && store.find("runCheckpoints", id) == null) {
            throw ApiException.notFound("打卡点不存在");
        }
        for (Map<String, Object> item : store.all("runCheckpoints")) {
            if (id != null && id.equals(Values.longVal(item, "id"))) {
                continue;
            }
            if (routeId.equals(Values.longVal(item, "routeId"))
                    && Values.intVal(item, "seq", 0) == seq) {
                throw ApiException.conflict("该路线已存在相同顺序号的打卡点");
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            row.put("id", id);
        }
        row.put("routeId", routeId);
        row.put("seq", seq);
        row.put("name", name.trim());
        row.put("longitude", longitude);
        row.put("latitude", latitude);
        row.put("status", Values.intVal(body, "status", 1));
        row.put("updateTime", ApiStore.now());
        Map<String, Object> saved = store.upsert("runCheckpoints", row);
        if (saved.get("createTime") == null) {
            saved.put("createTime", ApiStore.now());
        }
        store.persist();
        return saved;
    }

    private Map<String, Object> adminRecords(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        String taskId = param(req, "taskId");
        String routeId = param(req, "routeId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("runRecords"), row -> {
            if (!ApiUtil.equalsValue(status, row.get("status"))
                    || !ApiUtil.equalsValue(taskId, row.get("taskId"))
                    || !ApiUtil.equalsValue(routeId, row.get("routeId"))) {
                return false;
            }
            Map<String, Object> user = store.find("users", row.get("userId"));
            return ApiUtil.matchesKeyword(keyword, Values.str(user, "realName"), Values.str(user, "studentNo"));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(recordView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> reviewRecord(HttpServletRequest req, String path) throws IOException {
        long id = idFromPath(path, 4);
        Map<String, Object> body = body(req);
        boolean pass = Values.boolVal(body, "pass", false);
        String remark = Values.str(body, "remark", "");
        ApiStore store = ApiStore.get();
        Map<String, Object> record = store.find("runRecords", id);
        if (record == null) {
            throw ApiException.notFound("跑步记录不存在");
        }
        if (Values.intVal(record, "status", 0) != 0) {
            throw ApiException.conflict("仅待审核记录可以审核");
        }
        if (pass) {
            record.put("status", 1);
            record.put("rejectReason", null);
        } else {
            if (remark.isBlank()) {
                throw ApiException.badRequest("请填写驳回原因");
            }
            record.put("status", 2);
            record.put("rejectReason", remark.trim());
        }
        record.put("auditBy", uid(req));
        record.put("auditTime", ApiStore.now());
        record.put("updateTime", ApiStore.now());
        store.persist();
        return recordView(store, record);
    }

    private Map<String, Object> anomalies(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String type = param(req, "type");
        String status = param(req, "status");
        String handleStatus = param(req, "handleStatus");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("runAnomalies"), row -> {
            boolean typeOk = !ApiUtil.hasText(type) || ApiUtil.equalsValue(type, row.get("anomalyType"));
            String effectiveStatus = ApiUtil.hasText(handleStatus) ? handleStatus : status;
            return typeOk && ApiUtil.equalsValue(effectiveStatus, row.get("status"));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(anomalyView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> handleAnomaly(HttpServletRequest req, String path) throws IOException {
        long id = idFromPath(path, 4);
        Map<String, Object> body = body(req);
        int status = Values.intVal(body, "status", 0);
        if (status != 1 && status != 2) {
            throw ApiException.badRequest("处理状态不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> anomaly = store.find("runAnomalies", id);
        if (anomaly == null) {
            throw ApiException.notFound("异常记录不存在");
        }
        anomaly.put("status", status);
        anomaly.put("handledAt", ApiStore.now());
        anomaly.put("handlerId", uid(req));
        anomaly.put("handleRemark", Values.str(body, "remark", ""));
        Map<String, Object> record = store.find("runRecords", anomaly.get("recordId"));
        if (record != null) {
            if (status == 1) {
                record.put("status", 2);
                record.put("rejectReason", Values.str(anomaly, "detail", "异常记录判定无效"));
            } else {
                record.put("status", 0);
                record.put("rejectReason", null);
            }
            record.put("auditBy", uid(req));
            record.put("auditTime", ApiStore.now());
            record.put("updateTime", ApiStore.now());
        }
        store.persist();
        return anomalyView(store, anomaly);
    }

    private Map<String, Object> recordView(ApiStore store, Map<String, Object> record) {
        Map<String, Object> view = new LinkedHashMap<>(record);
        Map<String, Object> user = store.find("users", record.get("userId"));
        Map<String, Object> route = store.find("runRoutes", record.get("routeId"));
        Map<String, Object> task = store.find("runTasks", record.get("taskId"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("routeName", route == null ? null : route.get("name"));
        view.put("taskName", task == null ? null : task.get("name"));
        Map<String, Object> anomaly = null;
        for (Map<String, Object> item : store.all("runAnomalies")) {
            if (Values.longVal(item, "recordId", -1) == Values.longVal(record, "id", -2)) {
                anomaly = item;
                break;
            }
        }
        if (anomaly != null && Values.intVal(record, "anomalyType", 0) == 0) {
            view.put("anomalyType", anomaly.get("anomalyType"));
            view.put("anomalyDetail", anomaly.get("detail"));
        }
        return view;
    }

    private Map<String, Object> anomalyView(ApiStore store, Map<String, Object> anomaly) {
        Map<String, Object> view = new LinkedHashMap<>(anomaly);
        long recordId = Values.longVal(anomaly, "recordId", 0);
        Map<String, Object> record = store.find("runRecords", recordId);
        if (record != null) {
            Map<String, Object> user = store.find("users", record.get("userId"));
            view.put("userId", record.get("userId"));
            view.put("realName", user == null ? null : user.get("realName"));
            view.put("studentNo", user == null ? null : user.get("studentNo"));
            view.put("distanceM", record.get("distanceM"));
            view.put("distanceKm", record.get("distanceKm"));
            view.put("durationSeconds", record.get("durationSeconds"));
            view.put("avgPaceS", record.get("avgPaceS"));
            view.put("paceSeconds", record.get("avgPaceS"));
            view.put("startTime", record.get("startTime"));
            view.put("runDate", anomaly.get("runDate") != null ? anomaly.get("runDate") : record.get("runDate"));
        }
        view.put("id", anomaly.get("id"));
        view.put("anomalyId", anomaly.get("id"));
        view.put("type", anomaly.get("anomalyType"));
        view.put("handleStatus", anomaly.get("status"));
        return view;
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
