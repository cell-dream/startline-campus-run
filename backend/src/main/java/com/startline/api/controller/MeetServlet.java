package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.util.DBUtil;
import com.startline.api.util.DateTimeUtil;
import com.startline.api.util.Sql;
import com.startline.api.util.XlsxReader;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 运动会接口：项目、赛程编排、秩序册、成绩录入/排名、晋级名单、公示与反馈。 */
@WebServlet(urlPatterns = {
        "/admin/meet/items", "/admin/meet/items/save", "/admin/meet/items/delete",
        "/admin/meet/schedule", "/admin/meet/schedule/generate", "/admin/meet/schedule/save",
        "/admin/meet/orderbook", "/meet/units/convert",
        "/admin/meet/advancements", "/admin/meet/advancements/generate", "/admin/meet/advancements/import",
        "/referee/meet/results", "/meet/results", "/meet/results/awards", "/meet/results/my",
        "/meet/feedback", "/admin/meet/feedback/*"
})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024 + 1024, maxRequestSize = 6 * 1024 * 1024,
        fileSizeThreshold = 64 * 1024)
public class MeetServlet extends BaseApiServlet {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern CLOCK = Pattern.compile("^(\\d+):(\\d{1,2})(?::(\\d{1,2}(?:\\.\\d+)?))?$");
    private static final Pattern MIN_SEC = Pattern.compile("^(\\d+)'(\\d{1,2}(?:\\.\\d+)?)\"?$");

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.startsWith("/admin/meet/feedback/") && path.endsWith("/reply")) {
            requireMethod(method, "POST");
            long id = pathId(path, "/admin/meet/feedback/", "/reply");
            replyFeedback(req, resp, id);
            return;
        }
        switch (path) {
            case "/admin/meet/items" -> { requireMethod(method, "GET"); listItems(req, resp); }
            case "/admin/meet/items/save" -> { requireMethod(method, "POST"); saveItem(req, resp); }
            case "/admin/meet/items/delete" -> { requireMethod(method, "POST"); deleteItem(req, resp); }
            case "/admin/meet/schedule" -> { requireMethod(method, "GET"); listSchedule(req, resp); }
            case "/admin/meet/schedule/generate" -> { requireMethod(method, "POST"); generateSchedule(req, resp); }
            case "/admin/meet/schedule/save" -> { requireMethod(method, "POST"); saveSchedule(req, resp); }
            case "/admin/meet/orderbook" -> { requireMethod(method, "GET"); orderbook(req, resp); }
            case "/meet/units/convert" -> { requireMethod(method, "POST"); convertUnit(req, resp); }
            case "/admin/meet/advancements" -> { requireMethod(method, "GET"); listAdvancements(req, resp); }
            case "/admin/meet/advancements/generate" -> { requireMethod(method, "POST"); generateAdvancements(req, resp); }
            case "/admin/meet/advancements/import" -> { requireMethod(method, "POST"); importAdvancements(req, resp); }
            case "/referee/meet/results" -> { requireMethod(method, "POST"); inputResult(req, resp); }
            case "/meet/results" -> { requireMethod(method, "GET"); meetResults(req, resp); }
            case "/meet/results/awards" -> { requireMethod(method, "GET"); meetAwards(req, resp); }
            case "/meet/results/my" -> { requireMethod(method, "GET"); myMeetResults(req, resp); }
            case "/meet/feedback" -> {
                if ("GET".equals(method)) {
                    listFeedback(req, resp);
                } else if ("POST".equals(method)) {
                    submitFeedback(req, resp);
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    /* ==================== 项目 ==================== */

    private void listItems(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows;
            if (eventId != null) {
                rows = Sql.query(conn,
                        "SELECT id, event_id AS eventId, name, type, distance_or_spec AS distanceOrSpec, "
                                + "gender_scope AS genderScope, top_n AS topN, by_best_score AS byBestScore "
                                + "FROM t_meet_item WHERE event_id=? ORDER BY id ASC", eventId);
            } else {
                rows = Sql.query(conn,
                        "SELECT id, event_id AS eventId, name, type, distance_or_spec AS distanceOrSpec, "
                                + "gender_scope AS genderScope, top_n AS topN, by_best_score AS byBestScore "
                                + "FROM t_meet_item ORDER BY id ASC");
            }
            ok(resp, rows);
        } catch (SQLException e) {
            throw new RuntimeException("查询比赛项目失败", e);
        }
    }

    private void saveItem(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Long eventId = Values.longVal(body, "eventId");
        require(eventId != null && eventId > 0, "请选择运动会");
        String name = Values.str(body, "name", "").trim();
        require(!name.isEmpty(), "请输入项目名称");
        require(name.length() <= 64, "项目名称不能超过 64 个字符");
        int type = Values.intVal(body, "type", 0);
        require(type == 0 || type == 1, "项目类型只允许 0 径赛或 1 田赛");
        String distanceOrSpec = trimToNull(Values.str(body, "distanceOrSpec"));
        String genderScope = trimToNull(Values.str(body, "genderScope"));
        int topN = Values.intVal(body, "topN", 3);
        require(topN >= 1 && topN <= 20, "晋级/获奖名额应为 1-20");
        int byBestScore = Values.intVal(body, "byBestScore", 1) == 0 ? 0 : 1;
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_event WHERE id=?", eventId) == null) {
                throw ApiException.notFound("运动会不存在");
            }
            long itemId;
            if (id != null && id > 0) {
                int affected = Sql.update(conn,
                        "UPDATE t_meet_item SET event_id=?, name=?, type=?, distance_or_spec=?, gender_scope=?, "
                                + "top_n=?, by_best_score=? WHERE id=?",
                        eventId, name, type, distanceOrSpec, genderScope, topN, byBestScore, id);
                if (affected == 0) {
                    throw ApiException.notFound("比赛项目不存在");
                }
                itemId = id;
            } else {
                itemId = Sql.insert(conn,
                        "INSERT INTO t_meet_item (event_id, name, type, distance_or_spec, gender_scope, top_n, by_best_score) "
                                + "VALUES (?,?,?,?,?,?,?)",
                        eventId, name, type, distanceOrSpec, genderScope, topN, byBestScore);
            }
            ok(resp, itemRow(conn, itemId));
        } catch (SQLException e) {
            throw new RuntimeException("保存比赛项目失败", e);
        }
    }

    private void deleteItem(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        require(id != null && id > 0, "项目 ID 不合法");
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_meet_item WHERE id=?", id) == null) {
                throw ApiException.notFound("比赛项目不存在");
            }
            if (Sql.count(conn, "SELECT COUNT(*) FROM t_meet_schedule WHERE item_id=?", id) > 0) {
                throw ApiException.business("该项目已有赛程，不能删除");
            }
            Sql.update(conn,
                    "DELETE FROM t_meet_advancement WHERE item_id=?", id);
            Sql.update(conn, "DELETE FROM t_meet_item WHERE id=?", id);
            ok(resp, null);
        } catch (SQLException e) {
            throw new RuntimeException("删除比赛项目失败", e);
        }
    }

    private Map<String, Object> itemRow(Connection conn, long id) throws SQLException {
        return Sql.one(conn,
                "SELECT id, event_id AS eventId, name, type, distance_or_spec AS distanceOrSpec, "
                        + "gender_scope AS genderScope, top_n AS topN, by_best_score AS byBestScore "
                        + "FROM t_meet_item WHERE id=?", id);
    }

    /* ==================== 赛程 ==================== */

    private void listSchedule(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        Long itemId = optionalLong(req, "itemId");
        try (Connection conn = DBUtil.getConnection()) {
            ok(resp, scheduleRows(conn, eventId, itemId));
        } catch (SQLException e) {
            throw new RuntimeException("查询赛程失败", e);
        }
    }

    private List<Map<String, Object>> scheduleRows(Connection conn, Long eventId, Long itemId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT s.id, s.event_id AS eventId, s.item_id AS itemId, i.name AS itemName, i.type AS itemType, "
                        + "s.round_no AS round, s.heat, s.lane, s.place, s.start_time AS startTime, s.status, "
                        + "s.user_id AS userId, u.real_name AS realName, u.student_no AS studentNo, "
                        + "s.result_status AS resultStatus, s.raw_score AS rawScore, s.converted_score AS convertedScore, "
                        + "s.score_text AS scoreText, s.`rank`, s.record_broken AS recordBroken, s.has_result AS hasResult, "
                        + "s.remark FROM t_meet_schedule s JOIN t_meet_item i ON i.id=s.item_id "
                        + "LEFT JOIN t_user u ON u.id=s.user_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (eventId != null) {
            sql.append(" AND s.event_id=? ");
            params.add(eventId);
        }
        if (itemId != null) {
            sql.append(" AND s.item_id=? ");
            params.add(itemId);
        }
        sql.append(" ORDER BY s.item_id ASC, s.round_no ASC, s.heat ASC, s.lane ASC, s.id ASC");
        return Sql.query(conn, sql.toString(), params.toArray());
    }

    private void generateSchedule(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        require(eventId != null && eventId > 0, "请选择运动会");
        int heatSize = Values.intVal(body, "heatSize", 6);
        require(heatSize >= 1 && heatSize <= 30, "每组人数应为 1-30");
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> event = Sql.one(conn,
                    "SELECT id, event_date AS eventDate FROM t_event WHERE id=?", eventId);
            if (event == null) {
                throw ApiException.notFound("运动会不存在");
            }
            List<Map<String, Object>> existing = scheduleRows(conn, eventId, null);
            if (!existing.isEmpty()) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("eventId", eventId);
                data.put("schedules", existing);
                data.put("generated", 0);
                ok(resp, data);
                return;
            }
            List<Map<String, Object>> items = Sql.query(conn,
                    "SELECT id, name, type, distance_or_spec AS distanceOrSpec FROM t_meet_item WHERE event_id=? ORDER BY id",
                    eventId);
            if (items.isEmpty()) {
                throw ApiException.business("请先配置比赛项目");
            }
            List<Map<String, Object>> users = Sql.query(conn,
                    "SELECT DISTINCT u.id, u.real_name AS realName, u.student_no AS studentNo "
                            + "FROM t_registration r JOIN t_user u ON u.id=r.user_id "
                            + "WHERE r.event_id=? AND r.status=1 ORDER BY u.id ASC", eventId);
            if (users.isEmpty()) {
                throw ApiException.business("暂无审核通过的报名，无法编排赛程");
            }
            String eventDate = event.get("eventDate") == null ? null : String.valueOf(event.get("eventDate")).substring(0, 10);
            conn.setAutoCommit(false);
            try {
                int itemOffset = 0;
                for (Map<String, Object> item : items) {
                    long itemId = ((Number) item.get("id")).longValue();
                    String place = toInt(item.get("type")) == 0 ? "田径场" : "田赛场地";
                    Timestamp start = eventDate == null ? null
                            : Timestamp.valueOf(LocalDateTime.parse(eventDate + " 09:00:00", FULL)
                            .plusHours(itemOffset));
                    for (int i = 0; i < users.size(); i++) {
                        int heat = i / heatSize + 1;
                        int lane = i % heatSize + 1;
                        long userId = ((Number) users.get(i).get("id")).longValue();
                        Sql.insert(conn,
                                "INSERT INTO t_meet_schedule (event_id, item_id, round_no, heat, lane, place, start_time, "
                                        + "status, user_id, result_status, has_result) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                                eventId, itemId, 0, heat, lane, place, start, 1, userId, 0, 0);
                    }
                    itemOffset++;
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("eventId", eventId);
            data.put("schedules", scheduleRows(conn, eventId, null));
            data.put("generated", 1);
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("自动编排赛程失败", e);
        }
    }

    @SuppressWarnings("unchecked")
    private void saveSchedule(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        Object raw = body.get("schedules");
        if (!(raw instanceof List<?>)) {
            raw = body.get("list");
        }
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw ApiException.badRequest("赛程列表为空");
        }
        require(eventId != null && eventId > 0, "请选择运动会");
        List<Map<String, Object>> payload = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> row = new LinkedHashMap<>();
                map.forEach((k, v) -> row.put(String.valueOf(k), v));
                payload.add(row);
            }
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_event WHERE id=?", eventId) == null) {
                throw ApiException.notFound("运动会不存在");
            }
            List<Map<String, Object>> existing = scheduleRows(conn, eventId, null);
            Map<Long, Map<String, Object>> existingById = new HashMap<>();
            for (Map<String, Object> row : existing) {
                existingById.put(((Number) row.get("id")).longValue(), row);
            }
            Set<Long> payloadIds = new HashSet<>();
            List<String> errors = new ArrayList<>();
            Map<String, String> placeTime = new HashMap<>();
            Map<String, String> userTime = new HashMap<>();
            Map<String, String> laneKey = new HashMap<>();
            for (Map<String, Object> row : payload) {
                Long id = Values.longVal(row, "id");
                if (id != null && id > 0) {
                    payloadIds.add(id);
                }
            }
            int payloadRowIndex = 0;
            for (Map<String, Object> row : payload) {
                int rowSeq = payloadRowIndex++;
                Long id = Values.longVal(row, "id");
                Long itemId = Values.longVal(row, "itemId");
                if (itemId == null || itemId <= 0) {
                    errors.add("赛程行缺少比赛项目");
                    continue;
                }
                if (Sql.one(conn, "SELECT id FROM t_meet_item WHERE id=? AND event_id=?", itemId, eventId) == null) {
                    errors.add("比赛项目不属于当前运动会");
                    continue;
                }
                int round = Values.intVal(row, "round", 0);
                int heat = Values.intVal(row, "heat", 1);
                int lane = Values.intVal(row, "lane", 0);
                String place = Values.str(row, "place", "").trim();
                Timestamp start = parseDateTime(row.get("startTime"), "比赛时间");
                Long userId = Values.longVal(row, "userId");
                String timeKey = start == null ? "" : start.toString();
                String pKey = place + "|" + timeKey;
                if (!place.isEmpty() && !timeKey.isEmpty()) {
                    String owner = placeTime.get(pKey);
                    if (owner != null && !owner.equals(String.valueOf(itemId))) {
                        errors.add("场地冲突：" + place + " 在 " + timeKey + " 已被其他项目占用");
                    }
                    placeTime.put(pKey, String.valueOf(itemId));
                }
                if (userId != null && userId > 0 && !timeKey.isEmpty()) {
                    String uk = userId + "|" + timeKey;
                    String owner = id == null ? "new-" + rowSeq : String.valueOf(id);
                    if (userTime.containsKey(uk) && !userTime.get(uk).equals(owner)) {
                        errors.add("人员冲突：同一运动员在同一时间被安排多个项目");
                    }
                    userTime.put(uk, owner);
                }
                String lk = itemId + "|" + round + "|" + heat + "|" + lane;
                String owner = id == null ? "new-" + rowSeq : String.valueOf(id);
                if (lane > 0) {
                    if (laneKey.containsKey(lk) && !laneKey.get(lk).equals(owner)) {
                        errors.add("道次冲突：同一项目同一组次的道次重复");
                    }
                    laneKey.put(lk, owner);
                }
            }
            // 与未参与本次保存的已有赛程做冲突校验
            for (Map<String, Object> old : existing) {
                long oldId = ((Number) old.get("id")).longValue();
                if (payloadIds.contains(oldId)) {
                    continue;
                }
                String oldTime = old.get("startTime") == null ? "" : String.valueOf(old.get("startTime"));
                String oldPlace = old.get("place") == null ? "" : String.valueOf(old.get("place"));
                String oldUser = old.get("userId") == null ? "" : String.valueOf(old.get("userId"));
                String oldLaneKey = old.get("itemId") + "|" + old.get("round") + "|" + old.get("heat") + "|" + old.get("lane");
                for (Map<String, Object> row : payload) {
                    Timestamp start = parseDateTime(row.get("startTime"), "比赛时间");
                    String timeKey = start == null ? "" : start.toString();
                    String place = Values.str(row, "place", "").trim();
                    Long userId = Values.longVal(row, "userId");
                    Long itemId = Values.longVal(row, "itemId");
                    int round = Values.intVal(row, "round", 0);
                    int heat = Values.intVal(row, "heat", 1);
                    int lane = Values.intVal(row, "lane", 0);
                    if (!oldTime.isEmpty() && timeKey.equals(oldTime)) {
                        String oldItem = old.get("itemId") == null ? "" : String.valueOf(old.get("itemId"));
                        if (!oldPlace.isEmpty() && oldPlace.equals(place)
                                && !oldItem.equals(String.valueOf(itemId))) {
                            errors.add("场地冲突：已有其他项目赛程占用 " + place + " " + oldTime);
                        }
                        if (!oldUser.isEmpty() && userId != null && oldUser.equals(String.valueOf(userId))) {
                            errors.add("人员冲突：运动员已有同一时间的赛程");
                        }
                    }
                    if (row.get("id") == null && oldLaneKey.equals(itemId + "|" + round + "|" + heat + "|" + lane)) {
                        errors.add("道次冲突：已有赛程占用该道次");
                    }
                }
            }
            if (!errors.isEmpty()) {
                throw ApiException.conflict(errors.get(0));
            }
            conn.setAutoCommit(false);
            try {
                for (Map<String, Object> row : payload) {
                    Long id = Values.longVal(row, "id");
                    Long itemId = Values.longVal(row, "itemId");
                    int round = Values.intVal(row, "round", 0);
                    int heat = Values.intVal(row, "heat", 1);
                    Integer lane = Values.intVal(row, "lane");
                    String place = trimToNull(Values.str(row, "place"));
                    Timestamp start = parseDateTime(row.get("startTime"), "比赛时间");
                    Long userId = Values.longVal(row, "userId");
                    if (id != null && id > 0) {
                        int affected = Sql.update(conn,
                                "UPDATE t_meet_schedule SET item_id=?, round_no=?, heat=?, lane=?, place=?, "
                                        + "start_time=?, user_id=? WHERE id=? AND event_id=?",
                                itemId, round, heat, lane, place, start, userId, id, eventId);
                        if (affected == 0) {
                            throw ApiException.notFound("赛程记录不存在");
                        }
                    } else {
                        Sql.insert(conn,
                                "INSERT INTO t_meet_schedule (event_id, item_id, round_no, heat, lane, place, start_time, "
                                        + "status, user_id, result_status, has_result) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                                eventId, itemId, round, heat, lane, place, start, 1, userId, 0, 0);
                    }
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            ok(resp, scheduleRows(conn, eventId, null));
        } catch (SQLException e) {
            throw new RuntimeException("保存赛程失败", e);
        }
    }

    private void orderbook(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        require(eventId != null && eventId > 0, "请选择运动会");
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("eventId", eventId);
            data.put("schedules", scheduleRows(conn, eventId, null));
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("查询秩序册失败", e);
        }
    }

    /* ==================== 单位换算 / 成绩 ==================== */

    private void convertUnit(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        String text = Values.str(body, "text");
        String unit = Values.str(body, "unit", "auto");
        Double converted;
        String normalizedText;
        if (text != null && !text.isBlank()) {
            converted = parseTimeText(text);
            require(converted != null, "成绩格式不正确，支持秒、m'ss\"、H:mm:ss");
            normalizedText = formatTrackTime(converted);
        } else {
            Double value = Values.doubleVal(body, "value");
            require(value != null, "请输入需要换算的数值");
            if ("cm".equalsIgnoreCase(unit) || "厘米".equals(unit)) {
                converted = value / 100.0;
                normalizedText = String.format("%.2f米", converted);
            } else if ("m".equalsIgnoreCase(unit) || "米".equals(unit)) {
                converted = value * 100.0;
                normalizedText = String.format("%.2f厘米", converted);
            } else {
                converted = value;
                normalizedText = formatTrackTime(value);
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("converted", round2(converted));
        data.put("text", normalizedText);
        data.put("unit", unit);
        ok(resp, data);
    }

    private void inputResult(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "arrangementId");
        if (id == null) {
            id = Values.longVal(body, "scheduleId");
        }
        if (id == null) {
            id = Values.longVal(body, "id");
        }
        require(id != null && id > 0, "赛程 ID 不合法");
        int status = Values.intVal(body, "status", 1);
        require(status == 0 || status == 1 || status == 2, "成绩状态不合法");
        String unit = Values.str(body, "unit", "auto");
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> schedule = Sql.one(conn,
                    "SELECT s.id, s.event_id AS eventId, s.item_id AS itemId, s.round_no AS round, i.name AS itemName, "
                            + "i.type AS itemType FROM t_meet_schedule s JOIN t_meet_item i ON i.id=s.item_id WHERE s.id=?",
                    id);
            if (schedule == null) {
                throw ApiException.notFound("赛程记录不存在");
            }
            long eventId = ((Number) schedule.get("eventId")).longValue();
            long itemId = ((Number) schedule.get("itemId")).longValue();
            int round = toInt(schedule.get("round"));
            int itemType = toInt(schedule.get("itemType"));
            Double rawScore = null;
            Double converted = null;
            String scoreText = null;
            if (status == 1) {
                Object raw = body.get("rawScore");
                if (raw == null) {
                    raw = body.get("scoreText");
                }
                require(raw != null && !String.valueOf(raw).isBlank(), "请填写原始成绩");
                if (itemType == 0) {
                    Double seconds = parseScoreToSeconds(raw, unit);
                    require(seconds != null && seconds >= 0, "径赛成绩格式不正确，请输入秒或 m'ss\" / H:mm:ss");
                    rawScore = round2(seconds);
                    converted = rawScore;
                    scoreText = formatTrackTime(converted);
                } else {
                    Double meters = parseFieldScore(raw, unit);
                    require(meters != null && meters >= 0, "田赛成绩格式不正确，请输入数值（米或厘米）");
                    rawScore = round2(meters);
                    converted = rawScore;
                    scoreText = String.format("%.2f米", converted);
                }
            } else {
                scoreText = status == 2 ? "弃赛" : "未完赛";
            }
            conn.setAutoCommit(false);
            try {
                Sql.update(conn,
                        "UPDATE t_meet_schedule SET result_status=?, raw_score=?, converted_score=?, score_text=?, "
                                + "has_result=1, remark=?, update_time=NOW() WHERE id=?",
                        status, rawScore, converted, scoreText, trimToNull(Values.str(body, "remark")), id);
                int rank = 0;
                boolean recordBroken = false;
                if (status == 1 && converted != null) {
                    String order = itemType == 0 ? "ASC" : "DESC";
                    List<Map<String, Object>> ranked = Sql.query(conn,
                            "SELECT id, converted_score FROM t_meet_schedule WHERE event_id=? AND item_id=? "
                                    + "AND round_no=? AND has_result=1 AND result_status=1 AND converted_score IS NOT NULL "
                                    + "ORDER BY converted_score " + order + ", id ASC",
                            eventId, itemId, round);
                    int index = 1;
                    for (Map<String, Object> row : ranked) {
                        long rowId = ((Number) row.get("id")).longValue();
                        Sql.update(conn, "UPDATE t_meet_schedule SET `rank`=? WHERE id=?", index, rowId);
                        if (rowId == id) {
                            rank = index;
                        }
                        index++;
                    }
                }
                conn.commit();
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("converted", converted);
                data.put("rank", rank == 0 ? null : rank);
                data.put("recordBroken", recordBroken);
                data.put("scoreText", scoreText);
                data.put("status", status);
                ok(resp, data);
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("录入运动会成绩失败", e);
        }
    }

    private void meetResults(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        Long itemId = optionalLong(req, "itemId");
        String keyword = param(req, "keyword");
        StringBuilder sql = new StringBuilder(
                "SELECT s.id, s.event_id AS eventId, s.item_id AS itemId, i.name AS itemName, "
                        + "u.real_name AS realName, u.student_no AS studentNo, s.score_text AS scoreText, "
                        + "s.converted_score AS score, s.converted_score AS convertedScore, s.`rank`, "
                        + "s.record_broken AS recordBroken, s.remark, s.round_no AS round "
                        + "FROM t_meet_schedule s JOIN t_meet_item i ON i.id=s.item_id "
                        + "LEFT JOIN t_user u ON u.id=s.user_id "
                        + "WHERE s.has_result=1 AND s.result_status=1 WHERE 1=1 ");
        sql = new StringBuilder(sql.toString().replace("WHERE s.has_result=1 AND s.result_status=1 WHERE 1=1",
                "WHERE s.has_result=1 AND s.result_status=1 "));
        List<Object> params = new ArrayList<>();
        if (eventId != null) {
            sql.append(" AND s.event_id=? ");
            params.add(eventId);
        }
        if (itemId != null) {
            sql.append(" AND s.item_id=? ");
            params.add(itemId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ? OR i.name LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY s.item_id ASC, s.`rank` ASC, s.id ASC");
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = Sql.query(conn, sql.toString(), params.toArray());
            ok(resp, listOf(rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询运动会成绩失败", e);
        }
    }

    private void meetAwards(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        require(eventId != null && eventId > 0, "请选择运动会");
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT s.id, s.event_id AS eventId, s.item_id AS itemId, i.name AS itemName, "
                            + "u.real_name AS realName, u.student_no AS studentNo, s.score_text AS scoreText, "
                            + "s.converted_score AS score, s.`rank`, s.record_broken AS recordBroken, s.remark, "
                            + "i.top_n AS topN FROM t_meet_schedule s JOIN t_meet_item i ON i.id=s.item_id "
                            + "LEFT JOIN t_user u ON u.id=s.user_id "
                            + "WHERE s.event_id=? AND s.has_result=1 AND s.result_status=1 "
                            + "AND (s.`rank` <= i.top_n OR s.record_broken=1) "
                            + "ORDER BY s.item_id ASC, s.`rank` ASC, s.id ASC", eventId);
            for (Map<String, Object> row : rows) {
                int rank = row.get("rank") instanceof Number n ? n.intValue() : 0;
                String prefix = rank == 1 ? "冠军" : rank == 2 ? "亚军" : rank == 3 ? "季军" : "";
                boolean broken = toInt(row.get("recordBroken")) == 1;
                if (broken) {
                    prefix = prefix.isEmpty() ? "破纪录" : prefix + "·破纪录";
                }
                if (!prefix.isEmpty()) {
                    Object old = row.get("remark");
                    row.put("remark", old == null || String.valueOf(old).isBlank() ? prefix : prefix + " " + old);
                }
            }
            ok(resp, listOf(rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询获奖名单失败", e);
        }
    }

    private void myMeetResults(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT s.id, s.event_id AS eventId, e.name AS eventName, s.item_id AS itemId, i.name AS itemName, "
                            + "s.score_text AS scoreText, s.converted_score AS score, s.`rank`, s.result_status AS resultStatus, "
                            + "s.record_broken AS recordBroken, s.remark, s.start_time AS startTime "
                            + "FROM t_meet_schedule s JOIN t_meet_item i ON i.id=s.item_id "
                            + "JOIN t_event e ON e.id=s.event_id WHERE s.user_id=? AND s.has_result=1 "
                            + "ORDER BY s.start_time DESC, s.id DESC", uid(req));
            ok(resp, listOf(rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询我的运动会成绩失败", e);
        }
    }

    /* ==================== 晋级名单 ==================== */

    private void listAdvancements(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        Long itemId = optionalLong(req, "itemId");
        StringBuilder sql = new StringBuilder(
                "SELECT a.id, a.event_id AS eventId, a.item_id AS itemId, a.user_id AS userId, "
                        + "a.from_heat AS fromHeat, a.`rank`, a.score, a.source, "
                        + "COALESCE(a.real_name, u.real_name) AS realName, "
                        + "COALESCE(a.student_no, u.student_no) AS studentNo "
                        + "FROM t_meet_advancement a LEFT JOIN t_user u ON u.id=a.user_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (eventId != null) {
            sql.append(" AND a.event_id=? ");
            params.add(eventId);
        }
        if (itemId != null) {
            sql.append(" AND a.item_id=? ");
            params.add(itemId);
        }
        sql.append(" ORDER BY a.`rank` ASC, a.id ASC");
        try (Connection conn = DBUtil.getConnection()) {
            ok(resp, Sql.query(conn, sql.toString(), params.toArray()));
        } catch (SQLException e) {
            throw new RuntimeException("查询晋级名单失败", e);
        }
    }

    private void generateAdvancements(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        Long itemId = Values.longVal(body, "itemId");
        require(eventId != null && eventId > 0 && itemId != null && itemId > 0, "请选择运动会与比赛项目");
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> item = Sql.one(conn,
                    "SELECT id, name, type, top_n AS topN, by_best_score AS byBestScore FROM t_meet_item "
                            + "WHERE id=? AND event_id=?", itemId, eventId);
            if (item == null) {
                throw ApiException.notFound("比赛项目不存在");
            }
            int topN = Values.intVal(body, "topN", toInt(item.get("topN")));
            if (topN <= 0) {
                topN = 3;
            }
            require(topN >= 1 && topN <= 20, "晋级名额应为 1-20");
            boolean byBest = Values.boolVal(body, "byBestScore", toInt(item.get("byBestScore")) == 1);
            int itemType = toInt(item.get("type"));
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT s.id, s.user_id AS userId, s.heat, s.`rank`, s.converted_score AS converted, "
                            + "s.score_text AS scoreText, u.real_name AS realName, u.student_no AS studentNo "
                            + "FROM t_meet_schedule s JOIN t_user u ON u.id=s.user_id "
                            + "WHERE s.event_id=? AND s.item_id=? AND s.has_result=1 AND s.result_status=1 "
                            + "AND s.converted_score IS NOT NULL AND s.heat > 0 ORDER BY s.heat ASC", eventId, itemId);
            if (rows.isEmpty()) {
                throw ApiException.business("暂无可用于晋级的比赛成绩");
            }
            Comparator<Map<String, Object>> cmp = Comparator.comparingDouble(m -> ((Number) m.get("converted")).doubleValue());
            if (itemType == 1) {
                cmp = cmp.reversed();
            }
            List<Map<String, Object>> selected = new ArrayList<>();
            if (byBest) {
                // 按最好成绩跨组取前 topN
                rows.sort(cmp.thenComparing(m -> ((Number) m.get("id")).longValue()));
                int limit = Math.min(topN, rows.size());
                for (int i = 0; i < limit; i++) {
                    Map<String, Object> row = rows.get(i);
                    row.put("fromHeat", toInt(row.get("heat")));
                    row.put("advanceRank", i + 1);
                    selected.add(row);
                }
            } else {
                // 按各组名次取前 topN
                Map<Integer, List<Map<String, Object>>> byHeat = new LinkedHashMap<>();
                for (Map<String, Object> row : rows) {
                    int heat = toInt(row.get("heat"));
                    byHeat.computeIfAbsent(heat, k -> new ArrayList<>()).add(row);
                }
                for (Map.Entry<Integer, List<Map<String, Object>>> entry : byHeat.entrySet()) {
                    List<Map<String, Object>> heatRows = entry.getValue();
                    heatRows.sort(cmp.thenComparing(m -> ((Number) m.get("id")).longValue()));
                    int limit = Math.min(topN, heatRows.size());
                    for (int i = 0; i < limit; i++) {
                        Map<String, Object> row = heatRows.get(i);
                        row.put("fromHeat", entry.getKey());
                        row.put("advanceRank", i + 1);
                        selected.add(row);
                    }
                }
            }
            conn.setAutoCommit(false);
            try {
                Sql.update(conn, "DELETE FROM t_meet_advancement WHERE event_id=? AND item_id=?", eventId, itemId);
                for (Map<String, Object> row : selected) {
                    Sql.insert(conn,
                            "INSERT INTO t_meet_advancement (event_id, item_id, user_id, from_heat, `rank`, score, "
                                    + "source, real_name, student_no) VALUES (?,?,?,?,?,?,0,?,?)",
                            eventId, itemId, row.get("userId"), row.get("fromHeat"), row.get("advanceRank"),
                            row.get("scoreText"), row.get("realName"), row.get("studentNo"));
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("count", selected.size());
            data.put("list", selected);
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("生成晋级名单失败", e);
        }
    }

    private void importAdvancements(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long eventId = optionalLong(req, "eventId");
        Long itemId = optionalLong(req, "itemId");
        require(eventId != null && eventId > 0 && itemId != null && itemId > 0, "请选择运动会与比赛项目");
        Part part;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            throw ApiException.fileInvalid("请上传 .xlsx 晋级名单文件");
        }
        if (part == null || part.getSize() <= 0) {
            throw ApiException.fileInvalid("请上传 .xlsx 晋级名单文件");
        }
        String fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName().toLowerCase();
        if (!fileName.endsWith(".xlsx")) {
            throw ApiException.fileInvalid("仅支持 .xlsx 格式的晋级名单");
        }
        List<List<String>> rows;
        try {
            rows = XlsxReader.read(part.getInputStream());
        } catch (IOException e) {
            throw ApiException.fileInvalid("晋级名单文件无法读取");
        }
        if (rows.size() < 2) {
            throw ApiException.fileInvalid("晋级名单中没有可导入的数据");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_meet_item WHERE id=? AND event_id=?", itemId, eventId) == null) {
                throw ApiException.notFound("比赛项目不存在");
            }
            Map<String, Long> studentIndex = new HashMap<>();
            for (Map<String, Object> u : Sql.query(conn, "SELECT id, student_no, real_name FROM t_user WHERE role=0")) {
                if (u.get("student_no") != null) {
                    studentIndex.put(String.valueOf(u.get("student_no")).trim(), ((Number) u.get("id")).longValue());
                }
            }
            List<String> header = rows.get(0);
            int colNo = indexOfHeader(header, "学号", 0);
            int colName = indexOfHeader(header, "姓名", 1);
            int colHeat = indexOfHeader(header, "组次", 2);
            int colRank = indexOfHeader(header, "名次", 3);
            int colScore = indexOfHeader(header, "成绩", 4);
            List<Map<String, Object>> failures = new ArrayList<>();
            int success = 0;
            conn.setAutoCommit(false);
            try {
                Sql.update(conn, "DELETE FROM t_meet_advancement WHERE event_id=? AND item_id=?", eventId, itemId);
                for (int i = 1; i < rows.size(); i++) {
                    List<String> cells = rows.get(i);
                    if (cells.stream().allMatch(c -> c == null || c.isBlank())) {
                        continue;
                    }
                    String studentNo = cell(cells, colNo);
                    if (studentNo.isEmpty()) {
                        failures.add(failure(i + 1, "缺少学号"));
                        continue;
                    }
                    Long userId = studentIndex.get(studentNo);
                    if (userId == null) {
                        failures.add(failure(i + 1, "学号不存在：" + studentNo));
                        continue;
                    }
                    int heat = parseIntSafe(cell(cells, colHeat), 1);
                    int rank = parseIntSafe(cell(cells, colRank), 0);
                    String name = cell(cells, colName);
                    String score = cell(cells, colScore);
                    Sql.insert(conn,
                            "INSERT INTO t_meet_advancement (event_id, item_id, user_id, from_heat, `rank`, score, "
                                    + "source, real_name, student_no) VALUES (?,?,?,?,?,?,1,?,?)",
                            eventId, itemId, userId, heat, rank, score, name, studentNo);
                    success++;
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("total", rows.size() - 1);
            data.put("success", success);
            data.put("failures", failures);
            data.put("count", success);
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("导入晋级名单失败", e);
        }
    }

    /* ==================== 反馈 ==================== */

    private void listFeedback(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer status = optionalInt(req, "status");
        String keyword = param(req, "keyword");
        int page = page(req);
        int size = size(req);
        StringBuilder from = new StringBuilder(
                " FROM t_feedback f JOIN t_user u ON u.id=f.user_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            from.append(" AND f.status=? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            from.append(" AND (f.content LIKE ? OR u.real_name LIKE ? OR f.contact LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT f.id, f.event_id AS eventId, f.user_id AS userId, u.real_name AS realName, "
                            + "u.real_name AS userName, f.content, f.contact, f.status, f.reply, "
                            + "f.handler_id AS handlerId, f.reply_time AS replyTime, f.create_time AS createTime"
                            + from + " ORDER BY f.create_time DESC, f.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询反馈失败", e);
        }
    }

    private void submitFeedback(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        String content = Values.str(body, "content", "").trim();
        require(!content.isEmpty(), "请输入反馈内容");
        require(content.length() <= 500, "反馈内容不能超过 500 个字符");
        String contact = trimToNull(Values.str(body, "contact"));
        if (contact != null) {
            require(contact.length() <= 64, "联系方式不能超过 64 个字符");
        }
        try (Connection conn = DBUtil.getConnection()) {
            long id = Sql.insert(conn,
                    "INSERT INTO t_feedback (event_id, user_id, content, contact, status) VALUES (?,?,?,?,0)",
                    eventId, uid(req), content, contact);
            ok(resp, Sql.one(conn,
                    "SELECT id, event_id AS eventId, user_id AS userId, content, contact, status, reply, create_time AS createTime "
                            + "FROM t_feedback WHERE id=?", id));
        } catch (SQLException e) {
            throw new RuntimeException("提交反馈失败", e);
        }
    }

    private void replyFeedback(HttpServletRequest req, HttpServletResponse resp, long id) throws IOException {
        Map<String, Object> body = body(req);
        String reply = Values.str(body, "reply", "").trim();
        require(!reply.isEmpty(), "请填写回复内容");
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> row = Sql.one(conn, "SELECT id, status FROM t_feedback WHERE id=?", id);
            if (row == null) {
                throw ApiException.notFound("反馈记录不存在");
            }
            Sql.update(conn,
                    "UPDATE t_feedback SET reply=?, status=1, handler_id=?, reply_time=NOW() WHERE id=?",
                    reply, uid(req), id);
            ok(resp, Sql.one(conn,
                    "SELECT id, content, contact, status, reply, handler_id AS handlerId, reply_time AS replyTime "
                            + "FROM t_feedback WHERE id=?", id));
        } catch (SQLException e) {
            throw new RuntimeException("回复反馈失败", e);
        }
    }

    /* ==================== 工具 ==================== */

    private static Double parseScoreToSeconds(Object raw, String unit) {
        if (raw instanceof Number number) {
            return number.doubleValue();
        }
        String text = String.valueOf(raw).trim();
        if ("s".equalsIgnoreCase(unit) || "auto".equalsIgnoreCase(unit) || unit == null) {
            Double parsed = parseTimeText(text);
            if (parsed != null) {
                return parsed;
            }
        }
        if ("cm".equalsIgnoreCase(unit)) {
            Double cm = parseDouble(text);
            return cm == null ? null : cm / 100.0;
        }
        return parseTimeText(text);
    }

    private static Double parseFieldScore(Object raw, String unit) {
        Double value = raw instanceof Number n ? n.doubleValue() : parseDouble(String.valueOf(raw).trim());
        if (value == null) {
            return null;
        }
        if ("cm".equalsIgnoreCase(unit) || "厘米".equals(unit)) {
            return value / 100.0;
        }
        return value;
    }

    private static Double parseTimeText(String text) {
        String raw = text == null ? "" : text.trim().replace("′", "'").replace("”", "\"");
        if (raw.isEmpty()) {
            return null;
        }
        Double plain = parseDouble(raw);
        if (plain != null) {
            return plain;
        }
        Matcher ms = MIN_SEC.matcher(raw);
        if (ms.matches()) {
            return parseDouble(ms.group(1)) * 60 + parseDouble(ms.group(2));
        }
        Matcher ck = CLOCK.matcher(raw);
        if (ck.matches()) {
            double hours = parseDouble(ck.group(1));
            double minutes = parseDouble(ck.group(2));
            double seconds = ck.group(3) == null ? 0 : parseDouble(ck.group(3));
            return hours * 3600 + minutes * 60 + seconds;
        }
        return null;
    }

    private static String formatTrackTime(double seconds) {
        int minutes = (int) Math.floor(seconds / 60);
        double rest = seconds - minutes * 60.0;
        return String.format("%d'%05.2f\"", minutes, rest);
    }

    private static Timestamp parseDateTime(Object raw, String label) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            return null;
        }
        String text = String.valueOf(raw).trim().replace('T', ' ');
        if (text.length() == 10) {
            text = text + " 00:00:00";
        } else if (text.length() == 16) {
            text = text + ":00";
        }
        try {
            return Timestamp.valueOf(LocalDateTime.parse(text, FULL));
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(label + "格式不正确");
        }
    }

    private static Double parseDouble(String text) {
        try {
            return Double.parseDouble(text);
        } catch (Exception e) {
            return null;
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static Map<String, Object> failure(int row, String reason) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("row", row);
        m.put("reason", reason);
        return m;
    }

    private static int indexOfHeader(List<String> header, String name, int fallback) {
        for (int i = 0; i < header.size(); i++) {
            if (header.get(i) != null && header.get(i).trim().contains(name)) {
                return i;
            }
        }
        return fallback;
    }

    private static String cell(List<String> cells, int index) {
        return index >= 0 && index < cells.size() && cells.get(index) != null ? cells.get(index).trim() : "";
    }

    private static int parseIntSafe(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
