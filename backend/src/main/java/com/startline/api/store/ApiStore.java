package com.startline.api.store;

import com.fasterxml.jackson.core.type.TypeReference;
import com.startline.api.common.ApiResponse;
import com.startline.api.common.Values;
import com.startline.api.security.JwtUtil;
import com.startline.api.util.DBUtil;
import com.startline.api.util.JsonUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 联调数据仓库：以统一的 Map 文档模型向前端提供完整接口数据。
 * 配置并连通 MySQL 时，状态整体快照持久化到 t_api_state（表不存在时自动创建）；
 * 未配置数据库时退化为进程内演示数据，便于本地无库联调与自动化测试。
 */
public final class ApiStore {

    private static final Logger LOG = Logger.getLogger(ApiStore.class.getName());
    private static final ApiStore INSTANCE = new ApiStore();
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String DEFAULT_SALT = "sl2026";

    private final Map<String, List<Map<String, Object>>> data = new LinkedHashMap<>();
    private final Map<String, AtomicLong> sequences = new ConcurrentHashMap<>();
    private final Map<String, Object> objectMapperHolder = new LinkedHashMap<>();
    private volatile boolean persistWarned = false;
    private volatile boolean loaded = false;

    private ApiStore() {
        seed();
    }

    public static ApiStore get() {
        return INSTANCE;
    }

    public static String now() {
        return LocalDateTime.now().format(TIME_FORMAT);
    }

    public static String hashPassword(String salt, String rawPassword) {
        return JwtUtil.sha256(salt + rawPassword);
    }

    public synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!DBUtil.isHealthy()) {
            return;
        }
        try (Connection conn = DBUtil.getConnection()) {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS t_api_state ("
                        + "id INT NOT NULL PRIMARY KEY, payload LONGTEXT NOT NULL, "
                        + "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)");
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT payload FROM t_api_state WHERE id = 1")) {
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        Map<String, Object> state = ApiResponse.MAPPER.readValue(rs.getString(1),
                                new TypeReference<LinkedHashMap<String, Object>>() {
                                });
                        Object rawData = state.get("data");
                        if (rawData instanceof Map<?, ?> loadedData) {
                            data.clear();
                            sequences.clear();
                            for (Map.Entry<?, ?> entry : loadedData.entrySet()) {
                                List<Map<String, Object>> rows = new ArrayList<>();
                                if (entry.getValue() instanceof List<?> list) {
                                    for (Object item : list) {
                                        if (item instanceof Map<?, ?> map) {
                                            Map<String, Object> row = new LinkedHashMap<>();
                                            map.forEach((k, v) -> row.put(String.valueOf(k), v));
                                            rows.add(row);
                                        }
                                    }
                                }
                                data.put(String.valueOf(entry.getKey()), rows);
                            }
                        }
                        Object rawSeq = state.get("sequences");
                        if (rawSeq instanceof Map<?, ?> seqMap) {
                            for (Map.Entry<?, ?> entry : seqMap.entrySet()) {
                                sequences.put(String.valueOf(entry.getKey()),
                                        new AtomicLong(((Number) entry.getValue()).longValue()));
                            }
                        }
                    } else {
                        persist();
                    }
                }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "加载联调状态失败，使用内存数据：" + e.getMessage());
        }
    }

    public synchronized void persist() {
        if (!DBUtil.isHealthy()) {
            return;
        }
        try (Connection conn = DBUtil.getConnection()) {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS t_api_state ("
                        + "id INT NOT NULL PRIMARY KEY, payload LONGTEXT NOT NULL, "
                        + "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)");
            }
            Map<String, Object> state = new LinkedHashMap<>();
            state.put("data", data);
            Map<String, Long> seq = new LinkedHashMap<>();
            sequences.forEach((key, value) -> seq.put(key, value.get()));
            state.put("sequences", seq);
            String payload = ApiResponse.MAPPER.writeValueAsString(state);
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO t_api_state (id, payload) VALUES (1, ?) "
                            + "ON DUPLICATE KEY UPDATE payload = VALUES(payload)")) {
                ps.setString(1, payload);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            if (!persistWarned) {
                persistWarned = true;
                LOG.log(Level.WARNING, "联调状态持久化失败（继续使用内存数据）：" + e.getMessage());
            }
        }
    }

    public synchronized List<Map<String, Object>> all(String collection) {
        ensureLoaded();
        return data.computeIfAbsent(collection, key -> new ArrayList<>());
    }

    public synchronized Map<String, Object> find(String collection, Object id) {
        Long target = Values.longVal(Map.of("id", String.valueOf(id)), "id");
        if (target == null) {
            return null;
        }
        for (Map<String, Object> row : all(collection)) {
            if (target.equals(Values.longVal(row, "id"))) {
                return row;
            }
        }
        return null;
    }

    public synchronized Map<String, Object> findBy(String collection, String key, Object value) {
        if (value == null) {
            return null;
        }
        for (Map<String, Object> row : all(collection)) {
            Object current = row.get(key);
            if (current != null && String.valueOf(current).equals(String.valueOf(value))) {
                return row;
            }
        }
        return null;
    }

    public synchronized boolean remove(String collection, Object id) {
        Long target = Values.longVal(Map.of("id", String.valueOf(id)), "id");
        if (target == null) {
            return false;
        }
        return all(collection).removeIf(row -> target.equals(Values.longVal(row, "id")));
    }

    public synchronized List<Map<String, Object>> where(String collection, java.util.function.Predicate<Map<String, Object>> predicate) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : all(collection)) {
            if (predicate.test(row)) {
                result.add(row);
            }
        }
        return result;
    }

    public synchronized Map<String, Object> add(String collection, Map<String, Object> row) {
        long id = nextId(collection);
        row.put("id", id);
        all(collection).add(row);
        return row;
    }

    public synchronized Map<String, Object> upsert(String collection, Map<String, Object> payload) {
        Long id = Values.longVal(payload, "id");
        if (id != null && id > 0) {
            Map<String, Object> existing = find(collection, id);
            if (existing != null) {
                existing.putAll(payload);
                existing.put("id", id);
                bumpSeq(collection, id);
                return existing;
            }
        }
        Map<String, Object> row = new LinkedHashMap<>(payload);
        row.remove("id");
        return add(collection, row);
    }

    public synchronized long nextId(String collection) {
        long current = sequences.computeIfAbsent(collection, key -> {
            long max = 0;
            for (Map<String, Object> row : all(collection)) {
                max = Math.max(max, Values.longVal(row, "id", 0));
            }
            return new AtomicLong(max);
        }).incrementAndGet();
        return current;
    }

    private void bumpSeq(String collection, long id) {
        AtomicLong seq = sequences.computeIfAbsent(collection, key -> new AtomicLong(0));
        if (id > seq.get()) {
            seq.set(id);
        }
    }

    public Map<String, Object> userView(Map<String, Object> user) {
        if (user == null) {
            return null;
        }
        Map<String, Object> view = new LinkedHashMap<>(user);
        view.remove("password");
        view.remove("salt");
        Map<String, Object> college = find("colleges", user.get("collegeId"));
        Map<String, Object> major = find("majors", user.get("majorId"));
        view.put("collegeName", college == null ? null : college.get("name"));
        view.put("majorName", major == null ? null : major.get("name"));
        return view;
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }

    private void seed() {
        String salt = DEFAULT_SALT;
        String pwd = hashPassword(salt, "123456");

        add("colleges", row("name", "计算机学院", "code", "CS", "status", 1));
        add("colleges", row("name", "体育学院", "code", "PE", "status", 1));
        add("majors", row("collegeId", 1, "name", "软件工程", "code", "SE", "status", 1));
        add("majors", row("collegeId", 2, "name", "体育教育", "code", "PED", "status", 1));

        add("users", row("username", "admin", "password", pwd, "salt", salt, "realName", "系统管理员",
                "studentNo", null, "gender", 0, "collegeId", null, "majorId", null, "className", null,
                "phone", "13800000001", "avatar", null, "role", 1, "status", 1, "lastLoginTime", null,
                "createTime", "2026-12-01 09:00:00"));
        add("users", row("username", "referee", "password", pwd, "salt", salt, "realName", "裁判员",
                "studentNo", null, "gender", 0, "collegeId", null, "majorId", null, "className", null,
                "phone", "13800000002", "avatar", null, "role", 2, "status", 1, "lastLoginTime", null,
                "createTime", "2026-12-01 09:00:00"));
        String[][] students = {
                {"20250101", "张明", "1", "1", "1", "软件2301", "13800138001"},
                {"20250102", "李华", "1", "1", "1", "软件2301", "13800138002"},
                {"20250103", "王芳", "2", "1", "1", "软件2302", "13800138003"},
                {"20250104", "赵强", "1", "2", "2", "体教2301", "13800138004"}
        };
        for (String[] s : students) {
            add("users", row("username", s[0], "password", pwd, "salt", salt, "realName", s[1],
                    "studentNo", s[0], "gender", Integer.parseInt(s[2]), "collegeId", Integer.parseInt(s[3]),
                    "majorId", Integer.parseInt(s[4]), "className", s[5], "phone", s[6], "avatar", null,
                    "role", 0, "status", 1, "lastLoginTime", null, "createTime", "2026-12-01 09:00:00"));
        }

        add("events", row("name", "2026 校园秋季路跑赛", "type", 1, "description", "5 公里 / 10 公里校园路跑",
                "location", "校本部田径场", "signStart", "2026-12-01T08:00:00", "signEnd", "2027-01-03T18:00:00",
                "eventDate", "2027-01-05", "cover", null, "status", 1, "createBy", 1,
                "createTime", "2026-12-01 10:00:00"));
        add("events", row("name", "2026 校园田径运动会", "type", 2, "description", "田径运动会，含径赛与田赛项目",
                "location", "校体育场", "signStart", "2026-12-01T08:00:00", "signEnd", "2026-12-28T18:00:00",
                "eventDate", "2027-01-06", "cover", null, "status", 1, "createBy", 1,
                "createTime", "2026-12-01 10:10:00"));
        add("events", row("name", "2026 秋季阳光长跑", "type", 3, "description", "校园阳光长跑达标活动",
                "location", "校园环湖路线", "signStart", "2026-11-01T08:00:00", "signEnd", "2027-01-15T18:00:00",
                "eventDate", "2027-01-15", "cover", null, "status", 1, "createBy", 1,
                "createTime", "2026-11-01 08:00:00"));
        add("events", row("name", "2026 秋季体质健康测试", "type", 4, "description", "国家学生体质健康标准测试",
                "location", "体质测试中心", "signStart", "2026-12-01T08:00:00", "signEnd", "2026-12-31T18:00:00",
                "eventDate", "2026-12-20", "cover", null, "status", 1, "createBy", 1,
                "createTime", "2026-12-01 10:20:00"));
        add("events", row("name", "2027 春季路跑赛（筹备）", "type", 1, "description", "春季路跑赛筹备中",
                "location", "校本部田径场", "signStart", "2027-02-20T08:00:00", "signEnd", "2027-03-20T18:00:00",
                "eventDate", "2027-03-28", "cover", null, "status", 0, "createBy", 1,
                "createTime", "2026-12-10 10:00:00"));

        add("groups", row("eventId", 1, "name", "5公里大众组", "distanceKm", 5, "quota", 100, "signedCount", 2,
                "fee", 20, "genderLimit", 0, "status", 1));
        add("groups", row("eventId", 1, "name", "10公里挑战组", "distanceKm", 10, "quota", 50, "signedCount", 1,
                "fee", 30, "genderLimit", 0, "status", 1));
        add("groups", row("eventId", 2, "name", "田径甲组", "distanceKm", 0, "quota", 80, "signedCount", 0,
                "fee", 0, "genderLimit", 0, "status", 1));

        add("registrations", row("eventId", 1, "groupId", 1, "userId", 3, "bibNo", "2026001",
                "emergencyName", "张建国", "emergencyPhone", "13900139001", "clothesSize", "L", "status", 1,
                "reviewBy", 1, "reviewTime", "2026-12-02 09:00:00", "rejectReason", null, "recheckStatus", 1,
                "recheckReason", null, "createTime", "2026-12-01 12:00:00"));
        add("registrations", row("eventId", 1, "groupId", 1, "userId", 4, "bibNo", "2026002",
                "emergencyName", "李国庆", "emergencyPhone", "13900139002", "clothesSize", "XL", "status", 1,
                "reviewBy", 1, "reviewTime", "2026-12-02 09:05:00", "rejectReason", null, "recheckStatus", 1,
                "recheckReason", null, "createTime", "2026-12-01 12:10:00"));
        add("registrations", row("eventId", 1, "groupId", 2, "userId", 5, "bibNo", "2026003",
                "emergencyName", "王海", "emergencyPhone", "13900139003", "clothesSize", "M", "status", 0,
                "reviewBy", null, "reviewTime", null, "rejectReason", null, "recheckStatus", 0,
                "recheckReason", null, "createTime", "2026-12-03 09:00:00"));
        add("registrations", row("eventId", 1, "groupId", 2, "userId", 6, "bibNo", "2026004",
                "emergencyName", "赵山", "emergencyPhone", "13900139004", "clothesSize", "L", "status", 2,
                "reviewBy", 1, "reviewTime", "2026-12-03 10:00:00", "rejectReason", "资格材料不完整",
                "recheckStatus", 0, "recheckReason", null, "createTime", "2026-12-03 09:30:00"));

        add("checkins", row("registrationId", 1, "eventId", 1, "operatorId", 2,
                "checkinTime", "2027-01-05 08:10:00", "status", 1));
        add("results", row("registrationId", 1, "eventId", 1, "gunTime", 1810, "chipTime", 1800,
                "paceSeconds", 360, "status", 1, "rankOverall", 1, "rankGroup", 1, "published", 1,
                "operatorId", 2, "createTime", "2027-01-05 10:30:00"));

        add("meetItems", row("eventId", 2, "name", "男子100米", "type", 0, "distanceOrSpec", "100m",
                "genderScope", "男", "topN", 2, "byBestScore", 1));
        add("meetItems", row("eventId", 2, "name", "男子跳远", "type", 1, "distanceOrSpec", "跳远",
                "genderScope", "男", "topN", 2, "byBestScore", 1));
        add("schedules", row("eventId", 2, "itemId", 1, "round", 0, "heat", 1, "lane", 1, "place", "田径场",
                "startTime", "2027-01-06T09:00:00", "status", 1, "userId", 3, "resultStatus", 1,
                "rawScore", 12.3, "convertedScore", 12.3, "scoreText", "0'12.30\"", "rank", 1,
                "recordBroken", 0, "hasResult", true, "remark", ""));
        add("schedules", row("eventId", 2, "itemId", 1, "round", 0, "heat", 1, "lane", 2, "place", "田径场",
                "startTime", "2027-01-06T09:00:00", "status", 1, "userId", 4, "resultStatus", 1,
                "rawScore", 12.8, "convertedScore", 12.8, "scoreText", "0'12.80\"", "rank", 2,
                "recordBroken", 0, "hasResult", true, "remark", ""));
        add("schedules", row("eventId", 2, "itemId", 2, "round", 0, "heat", 1, "lane", 1, "place", "沙坑",
                "startTime", "2027-01-06T10:00:00", "status", 1, "userId", 3, "resultStatus", 1,
                "rawScore", 5.6, "convertedScore", 5.6, "scoreText", "5.60米", "rank", 1,
                "recordBroken", 0, "hasResult", true, "remark", ""));
        add("schedules", row("eventId", 2, "itemId", 2, "round", 0, "heat", 1, "lane", 2, "place", "沙坑",
                "startTime", "2027-01-06T10:00:00", "status", 1, "userId", 4, "resultStatus", 1,
                "rawScore", 5.2, "convertedScore", 5.2, "scoreText", "5.20米", "rank", 2,
                "recordBroken", 0, "hasResult", true, "remark", ""));

        add("runTasks", row("term", "2026-2027-1", "name", "2026-2027 学年第一学期阳光长跑",
                "startDate", "2026-11-01", "endDate", "2027-01-15", "requiredTimes", 3, "minDistanceM", 1000,
                "maxDistanceM", 5000, "paceMinS", 180, "paceMaxS", 600, "status", 1));
        add("runRoutes", row("name", "校园环湖路线", "distanceM", 2000, "status", 1));
        add("runCheckpoints", row("routeId", 1, "seq", 1, "name", "起跑点", "longitude", 116.3001,
                "latitude", 39.9001, "status", 1));
        add("runCheckpoints", row("routeId", 1, "seq", 2, "name", "湖心桥", "longitude", 116.3022,
                "latitude", 39.9015, "status", 1));
        add("runCheckpoints", row("routeId", 1, "seq", 3, "name", "终点", "longitude", 116.3005,
                "latitude", 39.9002, "status", 1));
        add("runRecords", row("userId", 3, "taskId", 1, "routeId", 1, "startTime", "2026-12-10 07:00:00",
                "endTime", "2026-12-10 07:15:00", "distanceM", 2000, "durationSeconds", 900, "avgPaceS", 450,
                "status", 1, "rejectReason", null, "checkpointSeq", "1,2,3", "checkpointIds", "1,2,3",
                "createTime", "2026-12-10 07:20:00"));
        add("runRecords", row("userId", 4, "taskId", 1, "routeId", 1, "startTime", "2026-12-12 07:10:00",
                "endTime", "2026-12-12 07:27:00", "distanceM", 2000, "durationSeconds", 1020, "avgPaceS", 510,
                "status", 0, "rejectReason", null, "checkpointSeq", "1,2,3", "checkpointIds", "1,2,3",
                "createTime", "2026-12-12 07:30:00"));
        add("runRecords", row("userId", 5, "taskId", 1, "routeId", 1, "startTime", "2026-12-13 06:30:00",
                "endTime", "2026-12-13 06:33:00", "distanceM", 2000, "durationSeconds", 180, "avgPaceS", 90,
                "status", 3, "rejectReason", null, "checkpointSeq", "1,2,3", "checkpointIds", "1,2,3",
                "createTime", "2026-12-13 06:40:00"));
        add("runAnomalies", row("recordId", 3, "anomalyType", 1, "detail", "配速 90 秒/公里低于下限 180 秒/公里",
                "status", 0, "runDate", "2026-12-13", "handledAt", null));

        add("fitnessProjects", row("name", "1000米", "unit", "秒", "weight", 1));
        add("fitnessProjects", row("name", "立定跳远", "unit", "厘米", "weight", 0.5));
        add("fitnessStandards", row("projectId", 1, "gender", 1, "thresholdMin", 0, "thresholdMax", 230, "score", 100));
        add("fitnessStandards", row("projectId", 1, "gender", 1, "thresholdMin", 230.01, "thresholdMax", 250, "score", 80));
        add("fitnessStandards", row("projectId", 1, "gender", 1, "thresholdMin", 250.01, "thresholdMax", 270, "score", 60));
        add("fitnessStandards", row("projectId", 1, "gender", 1, "thresholdMin", 270.01, "thresholdMax", 600, "score", 30));
        add("fitnessStandards", row("projectId", 1, "gender", 2, "thresholdMin", 0, "thresholdMax", 240, "score", 100));
        add("fitnessStandards", row("projectId", 1, "gender", 2, "thresholdMin", 240.01, "thresholdMax", 260, "score", 80));
        add("fitnessStandards", row("projectId", 1, "gender", 2, "thresholdMin", 260.01, "thresholdMax", 280, "score", 60));
        add("fitnessStandards", row("projectId", 1, "gender", 2, "thresholdMin", 280.01, "thresholdMax", 600, "score", 30));
        add("fitnessStandards", row("projectId", 2, "gender", 1, "thresholdMin", 240, "thresholdMax", 300, "score", 100));
        add("fitnessStandards", row("projectId", 2, "gender", 1, "thresholdMin", 220, "thresholdMax", 239.99, "score", 80));
        add("fitnessStandards", row("projectId", 2, "gender", 1, "thresholdMin", 200, "thresholdMax", 219.99, "score", 60));
        add("fitnessStandards", row("projectId", 2, "gender", 1, "thresholdMin", 0, "thresholdMax", 199.99, "score", 30));
        add("fitnessStandards", row("projectId", 2, "gender", 2, "thresholdMin", 200, "thresholdMax", 260, "score", 100));
        add("fitnessStandards", row("projectId", 2, "gender", 2, "thresholdMin", 180, "thresholdMax", 199.99, "score", 80));
        add("fitnessStandards", row("projectId", 2, "gender", 2, "thresholdMin", 160, "thresholdMax", 179.99, "score", 60));
        add("fitnessStandards", row("projectId", 2, "gender", 2, "thresholdMin", 0, "thresholdMax", 159.99, "score", 30));
        add("fitnessRecords", row("userId", 3, "projectId", 1, "term", "2026-2027-1", "rawValue", 235,
                "score", 80, "grade", "良好", "status", 1, "recorderId", 2, "testDate", "2026-12-08",
                "batchNo", "B20261208", "createTime", "2026-12-08 10:00:00"));
        add("fitnessRecords", row("userId", 4, "projectId", 1, "term", "2026-2027-1", "rawValue", 265,
                "score", 60, "grade", "及格", "status", 1, "recorderId", 2, "testDate", "2026-12-08",
                "batchNo", "B20261208", "createTime", "2026-12-08 10:05:00"));
        add("fitnessRecords", row("userId", 5, "projectId", 1, "term", "2026-2027-1", "rawValue", 290,
                "score", 30, "grade", "不及格", "status", 2, "recorderId", 2, "testDate", "2026-12-08",
                "batchNo", "B20261208", "createTime", "2026-12-08 10:10:00"));
        add("fitnessEligibility", row("userId", 5, "term", "2026-2027-1", "reason", "1000米成绩不合格",
                "status", 1, "reviewerId", null, "reviewRemark", null, "reviewedAt", null));

        add("notices", row("title", "2026 校园秋季路跑赛报名通知", "content", "请同学们在规定时间内完成报名。",
                "scope", 0, "collegeIds", "", "status", 1, "publisherId", 1, "publishTime", "2026-12-01 10:00:00"));
        List<Map<String, Object>> questions = new ArrayList<>();
        questions.add(row("id", 1, "title", "你最喜欢的体育项目", "type", "single",
                "options", List.of("路跑", "篮球", "游泳")));
        questions.add(row("id", 2, "title", "对赛事组织的建议", "type", "text", "options", List.of()));
        add("surveys", row("title", "校园体育活动满意度调查", "description", "感谢参与，问卷每人限提交一次。",
                "questions", questions, "status", 1, "startAt", "2026-12-01T08:00:00",
                "endAt", "2027-01-20T18:00:00"));
        add("feedback", row("eventId", 2, "userId", 3, "content", "检录时间能否提前？", "contact", "13800138001",
                "reply", null, "status", 0, "createTime", "2026-12-15 09:00:00"));
        add("surveyAnswers", row("surveyId", 1, "userId", 3, "answers",
                row("1", "路跑", "2", "希望增加夜间照明"), "submitTime", "2026-12-05 10:00:00"));
        add("surveyAnswers", row("surveyId", 1, "userId", 4, "answers",
                row("1", "篮球", "2", "多设置补水点"), "submitTime", "2026-12-05 10:05:00"));
    }

    public static String escapeForLog(String text) {
        return JsonUtil.escape(text);
    }
}
