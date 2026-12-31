package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.util.DBUtil;
import com.startline.api.util.DateTimeUtil;
import com.startline.api.util.Sql;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 阳光长跑接口：任务配置、路线打卡点、学生提交、记录审核与异常处理。 */
@WebServlet(urlPatterns = {
        "/run/tasks", "/run/routes", "/run/records", "/run/records/my",
        "/admin/run/tasks", "/admin/run/tasks/save", "/admin/run/tasks/status",
        "/admin/run/routes", "/admin/run/routes/save", "/admin/run/checkpoints/save",
        "/admin/run/records", "/admin/run/records/*", "/admin/run/anomalies", "/admin/run/anomalies/*"
})
public class RunServlet extends BaseApiServlet {

    private static final Pattern TERM = Pattern.compile("^\\d{4}-\\d{4}-[12]$");

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.startsWith("/admin/run/records/") && path.endsWith("/review")) {
            requireMethod(method, "POST");
            long id = pathId(path, "/admin/run/records/", "/review");
            reviewRecord(req, resp, id);
            return;
        }
        if (path.startsWith("/admin/run/anomalies/") && path.endsWith("/handle")) {
            requireMethod(method, "POST");
            long id = pathId(path, "/admin/run/anomalies/", "/handle");
            handleAnomaly(req, resp, id);
            return;
        }
        switch (path) {
            case "/admin/run/tasks" -> { requireMethod(method, "GET"); listTasks(req, resp); }
            case "/admin/run/tasks/save" -> { requireMethod(method, "POST"); saveTask(req, resp); }
            case "/admin/run/tasks/status" -> { requireMethod(method, "POST"); toggleTask(req, resp); }
            case "/admin/run/routes" -> { requireMethod(method, "GET"); adminRoutes(resp); }
            case "/admin/run/routes/save" -> { requireMethod(method, "POST"); saveRoute(req, resp); }
            case "/admin/run/checkpoints/save" -> { requireMethod(method, "POST"); saveCheckpoint(req, resp); }
            case "/admin/run/records" -> { requireMethod(method, "GET"); adminRecords(req, resp); }
            case "/admin/run/anomalies" -> { requireMethod(method, "GET"); adminAnomalies(req, resp); }
            case "/run/tasks" -> { requireMethod(method, "GET"); studentTasks(req, resp); }
            case "/run/routes" -> { requireMethod(method, "GET"); studentRoutes(resp); }
            case "/run/records" -> { requireMethod(method, "POST"); submitRecord(req, resp); }
            case "/run/records/my" -> { requireMethod(method, "GET"); myRecords(req, resp); }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void listTasks(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String keyword = param(req, "keyword");
        int page = page(req);
        int size = size(req);
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (term LIKE ? OR name LIKE ?) ");
            params.add("%" + keyword + "%");
            params.add("%" + keyword + "%");
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_run_task" + where, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT id, term, name, start_date AS startDate, end_date AS endDate, "
                            + "required_times AS requiredTimes, min_distance_m AS minDistanceM, "
                            + "max_distance_m AS maxDistanceM, pace_min_s AS paceMinS, pace_max_s AS paceMaxS, "
                            + "status, create_time AS createTime, update_time AS updateTime "
                            + "FROM t_run_task" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            for (Map<String, Object> row : rows) {
                row.put("minDistance", row.get("minDistanceM"));
                row.put("maxDistance", row.get("maxDistanceM"));
                row.put("paceMin", row.get("paceMinS"));
                row.put("paceMax", row.get("paceMaxS"));
            }
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步任务失败", e);
        }
    }

    private void saveTask(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        String term = Values.str(body, "term", "").trim();
        require(!term.isEmpty(), "请输入学期");
        require(TERM.matcher(term).matches(), "学期格式应为 2026-2027-1");
        Date startDate = DateTimeUtil.parseDate(body, "startDate", "有效开始日期", true);
        Date endDate = DateTimeUtil.parseDate(body, "endDate", "有效结束日期", true);
        require(!endDate.before(startDate), "有效结束日期不能早于开始日期");
        int requiredTimes = Values.intVal(body, "requiredTimes", 0);
        require(requiredTimes >= 1 && requiredTimes <= 200, "要求次数应为 1-200");
        int minDistance = Values.intVal(body, "minDistanceM", 0);
        int maxDistance = Values.intVal(body, "maxDistanceM", 0);
        int paceMin = Values.intVal(body, "paceMinS", 0);
        int paceMax = Values.intVal(body, "paceMaxS", 0);
        require(minDistance >= 0 && maxDistance >= 0 && paceMin >= 0 && paceMax >= 0, "里程和配速不能为负数");
        if (minDistance > 0 && maxDistance > 0) {
            require(minDistance <= maxDistance, "单次里程下限不能大于上限");
        }
        if (paceMin > 0 && paceMax > 0) {
            require(paceMin <= paceMax, "配速下限不能大于上限");
        }
        int status = Values.intVal(body, "status", 1) == 0 ? 0 : 1;
        String name = Values.str(body, "name", "");
        boolean nameProvided = name != null && !name.isBlank();
        name = name == null ? "" : name.trim();
        require(name.length() <= 100, "任务名称不能超过 100 个字符");
        try (Connection conn = DBUtil.getConnection()) {
            long taskId;
            if (id != null && id > 0) {
                if (!nameProvided) {
                    Map<String, Object> existing = Sql.one(conn,
                            "SELECT name FROM t_run_task WHERE id=?", id);
                    if (existing == null) {
                        throw ApiException.notFound("跑步任务不存在");
                    }
                    name = String.valueOf(existing.get("name"));
                }
                int affected = Sql.update(conn,
                        "UPDATE t_run_task SET term=?, name=?, start_date=?, end_date=?, required_times=?, "
                                + "min_distance_m=?, max_distance_m=?, pace_min_s=?, pace_max_s=?, status=? WHERE id=?",
                        term, name, startDate, endDate, requiredTimes, minDistance, maxDistance,
                        paceMin, paceMax, status, id);
                if (affected == 0) {
                    throw ApiException.notFound("跑步任务不存在");
                }
                taskId = id;
            } else {
                if (!nameProvided) {
                    name = term + " 阳光长跑";
                }
                taskId = Sql.insert(conn,
                        "INSERT INTO t_run_task (term, name, start_date, end_date, required_times, "
                                + "min_distance_m, max_distance_m, pace_min_s, pace_max_s, status) "
                                + "VALUES (?,?,?,?,?,?,?,?,?,?)",
                        term, name, startDate, endDate, requiredTimes, minDistance, maxDistance,
                        paceMin, paceMax, status);
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, term, name, start_date AS startDate, end_date AS endDate, "
                            + "required_times AS requiredTimes, min_distance_m AS minDistanceM, "
                            + "max_distance_m AS maxDistanceM, pace_min_s AS paceMinS, pace_max_s AS paceMaxS, "
                            + "status FROM t_run_task WHERE id=?", taskId));
        } catch (SQLException e) {
            throw new RuntimeException("保存跑步任务失败", e);
        }
    }

    private void toggleTask(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        int status = Values.intVal(body, "status", -1);
        require(id != null && id > 0, "任务 ID 不合法");
        require(status == 0 || status == 1, "状态值不合法");
        try (Connection conn = DBUtil.getConnection()) {
            int affected = Sql.update(conn, "UPDATE t_run_task SET status=? WHERE id=?", status, id);
            if (affected == 0) {
                throw ApiException.notFound("跑步任务不存在");
            }
            ok(resp, null);
        } catch (SQLException e) {
            throw new RuntimeException("更新跑步任务状态失败", e);
        }
    }

    private void adminRoutes(HttpServletResponse resp) throws IOException {
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT id, name, distance_m AS distanceM, status, create_time AS createTime "
                            + "FROM t_run_route ORDER BY id DESC");
            for (Map<String, Object> row : rows) {
                long routeId = ((Number) row.get("id")).longValue();
                List<Map<String, Object>> checkpoints = Sql.query(conn,
                        "SELECT id, route_id AS routeId, seq, name, longitude, latitude, status "
                                + "FROM t_run_checkpoint WHERE route_id=? ORDER BY seq ASC, id ASC", routeId);
                row.put("checkpoints", checkpoints);
                row.put("checkpointCount", checkpoints.size());
            }
            ok(resp, rows);
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步路线失败", e);
        }
    }

    private void saveRoute(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        String name = Values.str(body, "name", "").trim();
        require(!name.isEmpty(), "请输入路线名称");
        require(name.length() <= 64, "路线名称不能超过 64 个字符");
        int distanceM = Values.intVal(body, "distanceM", 0);
        require(distanceM > 0 && distanceM <= 200000, "路线里程应为正数（米）");
        int status = Values.intVal(body, "status", 1) == 0 ? 0 : 1;
        try (Connection conn = DBUtil.getConnection()) {
            long routeId;
            if (id != null && id > 0) {
                int affected = Sql.update(conn,
                        "UPDATE t_run_route SET name=?, distance_m=?, status=? WHERE id=?",
                        name, distanceM, status, id);
                if (affected == 0) {
                    throw ApiException.notFound("路线不存在");
                }
                routeId = id;
            } else {
                routeId = Sql.insert(conn,
                        "INSERT INTO t_run_route (name, distance_m, status) VALUES (?,?,?)",
                        name, distanceM, status);
            }
            Map<String, Object> row = Sql.one(conn,
                    "SELECT id, name, distance_m AS distanceM, status FROM t_run_route WHERE id=?", routeId);
            ok(resp, row);
        } catch (SQLException e) {
            throw new RuntimeException("保存跑步路线失败", e);
        }
    }

    private void saveCheckpoint(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Long routeId = Values.longVal(body, "routeId");
        require(routeId != null && routeId > 0, "请选择路线");
        int seq = Values.intVal(body, "seq", 0);
        require(seq >= 1, "顺序号应为正整数");
        String name = Values.str(body, "name", "").trim();
        require(!name.isEmpty(), "请输入打卡点名称");
        require(name.length() <= 64, "打卡点名称不能超过 64 个字符");
        Double longitude = Values.doubleVal(body, "longitude");
        Double latitude = Values.doubleVal(body, "latitude");
        require(longitude != null && longitude >= -180 && longitude <= 180, "经度范围 -180 ~ 180");
        require(latitude != null && latitude >= -90 && latitude <= 90, "纬度范围 -90 ~ 90");
        int status = Values.intVal(body, "status", 1) == 0 ? 0 : 1;
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_run_route WHERE id=?", routeId) == null) {
                throw ApiException.notFound("路线不存在");
            }
            Long duplicate = Sql.count(conn,
                    "SELECT COUNT(*) FROM t_run_checkpoint WHERE route_id=? AND seq=? AND id<>?",
                    routeId, seq, id == null ? -1L : id) > 0 ? 1L : null;
            if (duplicate != null) {
                throw ApiException.conflict("同一路线的打卡点顺序号已存在");
            }
            long cpId;
            if (id != null && id > 0) {
                int affected = Sql.update(conn,
                        "UPDATE t_run_checkpoint SET route_id=?, seq=?, name=?, longitude=?, latitude=?, status=? WHERE id=?",
                        routeId, seq, name, longitude, latitude, status, id);
                if (affected == 0) {
                    throw ApiException.notFound("打卡点不存在");
                }
                cpId = id;
            } else {
                cpId = Sql.insert(conn,
                        "INSERT INTO t_run_checkpoint (route_id, seq, name, longitude, latitude, status) VALUES (?,?,?,?,?,?)",
                        routeId, seq, name, longitude, latitude, status);
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, route_id AS routeId, seq, name, longitude, latitude, status "
                            + "FROM t_run_checkpoint WHERE id=?", cpId));
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate")) {
                throw ApiException.conflict("同一路线的打卡点顺序号已存在");
            }
            throw new RuntimeException("保存打卡点失败", e);
        }
    }

    private void adminRecords(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer status = optionalInt(req, "status");
        Long taskId = optionalLong(req, "taskId");
        Long routeId = optionalLong(req, "routeId");
        String keyword = param(req, "keyword");
        StringBuilder from = new StringBuilder(
                " FROM t_run_record r JOIN t_user u ON u.id = r.user_id "
                        + "LEFT JOIN t_run_task t ON t.id = r.task_id "
                        + "LEFT JOIN t_run_route rt ON rt.id = r.route_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            from.append(" AND r.status=? ");
            params.add(status);
        }
        if (taskId != null) {
            from.append(" AND r.task_id=? ");
            params.add(taskId);
        }
        if (routeId != null) {
            from.append(" AND r.route_id=? ");
            params.add(routeId);
        }
        if (keyword != null && !keyword.isBlank()) {
            from.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ? OR rt.name LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        int page = page(req);
        int size = size(req);
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT r.id, r.user_id AS userId, u.real_name AS realName, u.student_no AS studentNo, "
                            + "r.task_id AS taskId, t.name AS taskName, r.route_id AS routeId, rt.name AS routeName, "
                            + "r.start_time AS startTime, r.end_time AS endTime, r.run_date AS runDate, "
                            + "r.distance_m AS distanceM, ROUND(r.distance_m/1000, 2) AS distanceKm, "
                            + "r.duration_seconds AS durationSeconds, r.avg_pace_s AS avgPaceS, r.status, "
                            + "r.reject_reason AS rejectReason, r.remark, r.anomaly_type AS anomalyType, "
                            + "r.anomaly_detail AS anomalyDetail, r.checkpoint_seq AS checkpointSeq, "
                            + "r.checkpoint_ids AS checkpointIds, r.audit_by AS auditBy, r.audit_time AS auditTime, "
                            + "r.create_time AS createTime" + from + " ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步记录失败", e);
        }
    }

    private void reviewRecord(HttpServletRequest req, HttpServletResponse resp, long id) throws IOException {
        Map<String, Object> body = body(req);
        boolean pass = Values.boolVal(body, "pass", false);
        String remark = Values.str(body, "remark", "");
        if (!pass) {
            require(remark != null && !remark.isBlank(), "驳回时必须填写驳回原因");
        }
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> row = Sql.one(conn, "SELECT id, status FROM t_run_record WHERE id=?", id);
            if (row == null) {
                throw ApiException.notFound("跑步记录不存在");
            }
            int currentStatus = toInt(row.get("status"));
            if (currentStatus != 0) {
                throw ApiException.conflict("只有待审核记录可以审核");
            }
            int affected;
            if (pass) {
                affected = Sql.update(conn,
                        "UPDATE t_run_record SET status=1, reject_reason=NULL, audit_by=?, audit_time=NOW() "
                                + "WHERE id=? AND status=0", uid(req), id);
            } else {
                affected = Sql.update(conn,
                        "UPDATE t_run_record SET status=2, reject_reason=?, audit_by=?, audit_time=NOW() "
                                + "WHERE id=? AND status=0", remark.trim(), uid(req), id);
            }
            if (affected == 0) {
                throw ApiException.conflict("记录状态已变化，请刷新后重试");
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, status, reject_reason AS rejectReason, audit_by AS auditBy, audit_time AS auditTime "
                            + "FROM t_run_record WHERE id=?", id));
        } catch (SQLException e) {
            throw new RuntimeException("审核跑步记录失败", e);
        }
    }

    private void adminAnomalies(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer type = optionalInt(req, "type");
        Integer status = optionalInt(req, "status");
        int page = page(req);
        int size = size(req);
        StringBuilder from = new StringBuilder(
                " FROM t_run_anomaly a JOIN t_run_record r ON r.id = a.record_id "
                        + "JOIN t_user u ON u.id = a.user_id "
                        + "LEFT JOIN t_user h ON h.id = a.handler_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (type != null) {
            from.append(" AND a.anomaly_type=? ");
            params.add(type);
        }
        if (status != null) {
            from.append(" AND a.status=? ");
            params.add(status);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT a.id, a.id AS anomalyId, a.record_id AS recordId, a.user_id AS userId, "
                            + "u.real_name AS realName, u.student_no AS studentNo, "
                            + "COALESCE(a.run_date, r.run_date) AS runDate, r.start_time AS startTime, "
                            + "r.distance_m AS distanceM, ROUND(r.distance_m/1000, 2) AS distanceKm, "
                            + "r.duration_seconds AS durationSeconds, r.avg_pace_s AS avgPaceS, "
                            + "a.anomaly_type AS anomalyType, a.detail, a.status, a.status AS handleStatus, "
                            + "a.handle_remark AS remark, a.handled_at AS handledAt, a.handler_id AS handlerId, "
                            + "h.real_name AS handlerName, a.create_time AS createTime, r.status AS recordStatus"
                            + from + " ORDER BY a.create_time DESC, a.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步异常失败", e);
        }
    }

    private void handleAnomaly(HttpServletRequest req, HttpServletResponse resp, long id) throws IOException {
        Map<String, Object> body = body(req);
        int targetStatus = Values.intVal(body, "status", -1);
        require(targetStatus == 1 || targetStatus == 2, "处理状态只允许 1 判定无效或 2 恢复待审核");
        String remark = Values.str(body, "remark", "");
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Map<String, Object> anomaly = Sql.one(conn,
                        "SELECT id, record_id AS recordId, status, anomaly_type AS anomalyType, detail "
                                + "FROM t_run_anomaly WHERE id=? FOR UPDATE", id);
                if (anomaly == null) {
                    throw ApiException.notFound("异常记录不存在");
                }
                int currentAnomalyStatus = toInt(anomaly.get("status"));
                if (targetStatus == 1 && currentAnomalyStatus != 0) {
                    throw ApiException.conflict("该异常已处理，请刷新后重试");
                }
                if (targetStatus == 2 && currentAnomalyStatus != 1) {
                    throw ApiException.conflict("只有已判定无效的异常可以恢复待审核");
                }
                long recordId = ((Number) anomaly.get("recordId")).longValue();
                if (targetStatus == 1) {
                    Sql.update(conn,
                            "UPDATE t_run_anomaly SET status=1, handled_at=NOW(), handler_id=?, handle_remark=? WHERE id=?",
                            uid(req), remark == null || remark.isBlank() ? null : remark.trim(), id);
                    Sql.update(conn,
                            "UPDATE t_run_record SET status=2, reject_reason=?, remark=?, audit_by=?, audit_time=NOW() WHERE id=?",
                            anomaly.get("detail") == null ? "异常记录判定无效" : String.valueOf(anomaly.get("detail")),
                            anomaly.get("detail"), uid(req), recordId);
                } else {
                    Sql.update(conn,
                            "UPDATE t_run_anomaly SET status=2, handled_at=NOW(), handler_id=?, handle_remark=? WHERE id=?",
                            uid(req), remark == null || remark.isBlank() ? null : remark.trim(), id);
                    Sql.update(conn,
                            "UPDATE t_run_record SET status=0, reject_reason=NULL, audit_by=NULL, audit_time=NULL WHERE id=?",
                            recordId);
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, status, handled_at AS handledAt, handler_id AS handlerId, handle_remark AS remark "
                            + "FROM t_run_anomaly WHERE id=?", id));
        } catch (SQLException e) {
            throw new RuntimeException("处理跑步异常失败", e);
        }
    }

    private void studentTasks(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT t.id, t.term, t.name, t.start_date AS startDate, t.end_date AS endDate, "
                            + "t.required_times AS requiredTimes, t.min_distance_m AS minDistanceM, "
                            + "t.max_distance_m AS maxDistanceM, t.pace_min_s AS paceMinS, t.pace_max_s AS paceMaxS, "
                            + "t.status, (SELECT COUNT(*) FROM t_run_record r WHERE r.task_id=t.id AND r.user_id=? AND r.status=1) "
                            + "AS completedTimes FROM t_run_task t WHERE t.status=1 ORDER BY t.id DESC", uid(req));
            ok(resp, rows);
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步任务失败", e);
        }
    }

    private void studentRoutes(HttpServletResponse resp) throws IOException {
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> routes = Sql.query(conn,
                    "SELECT id, name, distance_m AS distanceM, status FROM t_run_route WHERE status=1 ORDER BY id ASC");
            for (Map<String, Object> route : routes) {
                long routeId = ((Number) route.get("id")).longValue();
                route.put("checkpoints", Sql.query(conn,
                        "SELECT id, route_id AS routeId, seq, name, longitude, latitude FROM t_run_checkpoint "
                                + "WHERE route_id=? AND status=1 ORDER BY seq ASC, id ASC", routeId));
            }
            ok(resp, routes);
        } catch (SQLException e) {
            throw new RuntimeException("查询跑步路线失败", e);
        }
    }

    private void submitRecord(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        long taskId = Values.longVal(body, "taskId", 0L);
        long routeId = Values.longVal(body, "routeId", 0L);
        require(taskId > 0, "请选择跑步任务");
        require(routeId > 0, "请选择跑步路线");
        Timestamp startTime = DateTimeUtil.parseDateTime(body, "startTime", "开始时间", true);
        Timestamp endTime = DateTimeUtil.parseDateTime(body, "endTime", "结束时间", true);
        require(endTime.after(startTime), "结束时间必须晚于开始时间");
        int durationSeconds = (int) Math.max(1, (endTime.getTime() - startTime.getTime()) / 1000);
        int distanceM = Values.intVal(body, "distanceM", 0);
        require(distanceM > 0 && distanceM <= 100000, "本次里程应为正数（米）");
        List<Long> submittedCheckpoints = new ArrayList<>();
        Object rawIds = body.get("checkpointIds");
        if (rawIds instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Number number) {
                    submittedCheckpoints.add(number.longValue());
                } else if (item != null) {
                    try {
                        submittedCheckpoints.add(Long.parseLong(String.valueOf(item)));
                    } catch (NumberFormatException ignored) {
                        // ignore malformed checkpoint ids
                    }
                }
            }
        }
        require(!submittedCheckpoints.isEmpty(), "请至少勾选一个打卡点");

        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> task = Sql.one(conn,
                    "SELECT id, start_date AS startDate, end_date AS endDate, min_distance_m AS minDistanceM, "
                            + "max_distance_m AS maxDistanceM, pace_min_s AS paceMinS, pace_max_s AS paceMaxS, status "
                            + "FROM t_run_task WHERE id=?", taskId);
            if (task == null) {
                throw ApiException.notFound("跑步任务不存在");
            }
            require(toInt(task.get("status")) == 1, "该跑步任务已停用");
            Map<String, Object> route = Sql.one(conn,
                    "SELECT id, name, distance_m AS distanceM, status FROM t_run_route WHERE id=?", routeId);
            if (route == null) {
                throw ApiException.notFound("跑步路线不存在");
            }
            require(toInt(route.get("status")) == 1, "该跑步路线已停用");
            List<Map<String, Object>> requiredCps = Sql.query(conn,
                    "SELECT id, seq FROM t_run_checkpoint WHERE route_id=? AND status=1 ORDER BY seq ASC, id ASC",
                    routeId);
            boolean cpAnomaly = requiredCps.size() != submittedCheckpoints.size();
            if (!cpAnomaly) {
                for (int i = 0; i < requiredCps.size(); i++) {
                    long requiredId = ((Number) requiredCps.get(i).get("id")).longValue();
                    if (!submittedCheckpoints.get(i).equals(requiredId)) {
                        cpAnomaly = true;
                        break;
                    }
                }
            }
            int avgPace = (int) Math.round(durationSeconds * 1000.0 / distanceM);
            int anomalyType = 0;
            String anomalyDetail = null;
            int paceMin = toInt(task.get("paceMinS"));
            int paceMax = toInt(task.get("paceMaxS"));
            if ((paceMin > 0 && avgPace < paceMin) || (paceMax > 0 && avgPace > paceMax)) {
                anomalyType = 1;
                anomalyDetail = "平均配速 " + avgPace + " 秒/公里超出允许范围 " + paceMin + " ~ " + paceMax + " 秒/公里";
            }
            if (anomalyType == 0 && cpAnomaly) {
                anomalyType = 2;
                anomalyDetail = "打卡点缺失或顺序错误，路线要求按顺序完成全部打卡点";
            }
            int minDistance = toInt(task.get("minDistanceM"));
            int maxDistance = toInt(task.get("maxDistanceM"));
            if (anomalyType == 0 && ((minDistance > 0 && distanceM < minDistance)
                    || (maxDistance > 0 && distanceM > maxDistance))) {
                anomalyType = 3;
                anomalyDetail = "本次里程 " + distanceM + " 米超出任务要求范围 " + minDistance + " ~ " + maxDistance + " 米";
            }
            LocalDate runDate = startTime.toLocalDateTime().toLocalDate();
            LocalDate startDate = LocalDate.parse(String.valueOf(task.get("startDate")).substring(0, 10));
            LocalDate endDate = LocalDate.parse(String.valueOf(task.get("endDate")).substring(0, 10));
            if (anomalyType == 0 && (runDate.isBefore(startDate) || runDate.isAfter(endDate))) {
                anomalyType = 4;
                anomalyDetail = "记录时间不在任务有效期内（" + startDate + " ~ " + endDate + "）";
            }
            String checkpointSeq = String.join(",", requiredCps.stream()
                    .map(cp -> String.valueOf(cp.get("seq"))).toList());
            String checkpointIds = String.join(",", submittedCheckpoints.stream()
                    .map(String::valueOf).toList());
            int status = anomalyType > 0 ? 3 : 0;
            long recordId;
            conn.setAutoCommit(false);
            try {
                recordId = Sql.insert(conn,
                        "INSERT INTO t_run_record (user_id, task_id, route_id, start_time, end_time, run_date, "
                                + "distance_m, duration_seconds, avg_pace_s, status, anomaly_type, anomaly_detail, "
                                + "remark, checkpoint_seq, checkpoint_ids) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        uid(req), taskId, routeId, startTime, endTime, java.sql.Date.valueOf(runDate),
                        distanceM, durationSeconds, avgPace, status, anomalyType, anomalyDetail,
                        anomalyDetail, checkpointSeq, checkpointIds);
                if (anomalyType > 0) {
                    Sql.insert(conn,
                            "INSERT INTO t_run_anomaly (record_id, user_id, anomaly_type, detail, status, run_date) "
                                    + "VALUES (?,?,?,?,0,?)",
                            recordId, uid(req), anomalyType, anomalyDetail, java.sql.Date.valueOf(runDate));
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            Map<String, Object> result = Sql.one(conn,
                    "SELECT id, status, anomaly_type AS anomalyType, anomaly_detail AS anomalyDetail, "
                            + "distance_m AS distanceM, duration_seconds AS durationSeconds, avg_pace_s AS avgPaceS, "
                            + "run_date AS runDate FROM t_run_record WHERE id=?", recordId);
            ok(resp, result);
        } catch (SQLException e) {
            throw new RuntimeException("提交跑步记录失败", e);
        }
    }

    private void myRecords(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer status = optionalInt(req, "status");
        int page = page(req);
        int size = size(req);
        StringBuilder from = new StringBuilder(
                " FROM t_run_record r LEFT JOIN t_run_task t ON t.id = r.task_id "
                        + "LEFT JOIN t_run_route rt ON rt.id = r.route_id WHERE r.user_id=? ");
        List<Object> params = new ArrayList<>();
        params.add(uid(req));
        if (status != null) {
            from.append(" AND r.status=? ");
            params.add(status);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT r.id, r.task_id AS taskId, t.name AS taskName, r.route_id AS routeId, rt.name AS routeName, "
                            + "r.start_time AS startTime, r.end_time AS endTime, r.run_date AS runDate, "
                            + "r.distance_m AS distanceM, ROUND(r.distance_m/1000, 2) AS distanceKm, "
                            + "r.duration_seconds AS durationSeconds, r.avg_pace_s AS avgPaceS, r.status, "
                            + "r.reject_reason AS rejectReason, r.remark, r.anomaly_type AS anomalyType, "
                            + "r.anomaly_detail AS anomalyDetail, r.checkpoint_seq AS checkpointSeq, "
                            + "r.checkpoint_ids AS checkpointIds, r.create_time AS createTime"
                            + from + " ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询我的跑步记录失败", e);
        }
    }

    private static Map<String, Object> pageResult(int page, int size, long total, List<Map<String, Object>> list) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("page", page);
        data.put("size", size);
        data.put("total", total);
        data.put("pages", total == 0 ? 0 : (total + size - 1) / size);
        data.put("list", list);
        return data;
    }

    private static void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private static long pathId(String path, String prefix, String suffix) {
        try {
            return Long.parseLong(path.substring(prefix.length(), path.length() - suffix.length()));
        } catch (Exception e) {
            throw ApiException.badRequest("路径参数不合法");
        }
    }

    private static Integer optionalInt(HttpServletRequest req, String name) {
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

    private static Long optionalLong(HttpServletRequest req, String name) {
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

    private static int toInt(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }
}
