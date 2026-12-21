package com.startline.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.startline.api.common.ApiResponse;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;
import org.apache.catalina.WebResourceRoot;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 基于内嵌 Tomcat 的 HTTP 集成测试：覆盖认证鉴权、分页统一响应与核心业务链路。 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ApiIntegrationTest {

    private static Tomcat tomcat;
    private static Context webContext;
    private static String baseUrl;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter SPACE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @BeforeClass
    public static void startServer() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        Path baseDir = Files.createTempDirectory("startline-tomcat-");
        tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toString());
        tomcat.setPort(port);
        tomcat.getConnector();
        String webapp = new File("src/main/webapp").getAbsolutePath();
        Context ctx = tomcat.addWebapp("/api", webapp);
        ctx.setParentClassLoader(ApiIntegrationTest.class.getClassLoader());
        webContext = ctx;
        WebResourceRoot resources = new StandardRoot(ctx);
        resources.addPreResources(new DirResourceSet(resources, "/WEB-INF/classes",
                new File("target/classes").getAbsolutePath(), "/"));
        ctx.setResources(resources);
        tomcat.start();
        baseUrl = "http://127.0.0.1:" + port + "/api";
    }

    @AfterClass
    public static void stopServer() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    @Test
    public void test01_healthAndPublicOrg() throws Exception {
        HttpResponse<String> health = get("/health", null);
        assertEquals(200, health.statusCode());
        Map<String, Object> healthBody = json(health);
        assertEquals(0, code(healthBody));
        Map<String, Object> healthData = data(healthBody);
        assertEquals("startline-api", healthData.get("service"));
        assertNotNull(healthData.get("time"));

        HttpResponse<String> colleges = get("/org/colleges", null);
        assertEquals(200, colleges.statusCode());
        assertEquals(0, code(json(colleges)));
        List<Map<String, Object>> collegeList = list(json(colleges));
        assertTrue(collegeList.size() >= 2);

        HttpResponse<String> majors = get("/org/majors?collegeId=1", null);
        assertEquals(0, code(json(majors)));
        List<Map<String, Object>> majorList = list(json(majors));
        assertFalse(majorList.isEmpty());
        for (Map<String, Object> major : majorList) {
            assertEquals(1, ((Number) major.get("collegeId")).intValue());
        }
    }

    @Test
    public void test02_authRefreshLogoutAndPermissions() throws Exception {
        String adminToken = login("admin", "123456");
        String studentToken = login("20250101", "123456");

        HttpResponse<String> me = get("/auth/me", adminToken);
        assertEquals(0, code(json(me)));
        Map<String, Object> myData = data(json(me));
        assertEquals("admin", myData.get("username"));
        assertEquals(1, ((Number) myData.get("role")).intValue());
        assertFalse(myData.containsKey("password"));

        HttpResponse<String> anonymous = get("/admin/students", null);
        assertEquals(401, anonymous.statusCode());
        assertEquals(1002, code(json(anonymous)));

        HttpResponse<String> forbidden = get("/admin/students", studentToken);
        assertEquals(403, forbidden.statusCode());
        assertEquals(1003, code(json(forbidden)));
    }

    @Test
    public void test03_refreshTokenRotation() throws Exception {
        String captchaKey = captchaKey();
        int captchaX = peekCaptchaTargetX(captchaKey);
        Map<String, Object> loginBody = new LinkedHashMap<>();
        loginBody.put("username", "20250102");
        loginBody.put("password", "123456");
        loginBody.put("captchaKey", captchaKey);
        loginBody.put("captchaX", captchaX);
        HttpResponse<String> loginResp = post("/auth/login", loginBody, null);
        assertEquals(0, code(json(loginResp)));
        Map<String, Object> tokens = data(json(loginResp));
        String oldRefresh = (String) tokens.get("refreshToken");
        String access = (String) tokens.get("accessToken");
        assertNotNull(oldRefresh);

        HttpResponse<String> refreshResp = post("/auth/refresh", Map.of("refreshToken", oldRefresh), null);
        assertEquals(0, code(json(refreshResp)));
        Map<String, Object> newTokens = data(json(refreshResp));
        assertNotNull(newTokens.get("accessToken"));
        assertNotNull(newTokens.get("refreshToken"));

        HttpResponse<String> reuse = post("/auth/refresh", Map.of("refreshToken", oldRefresh), null);
        assertEquals(401, reuse.statusCode());

        HttpResponse<String> logout = post("/auth/logout", null, access);
        assertEquals(0, code(json(logout)));
        HttpResponse<String> afterLogout = get("/auth/me", access);
        assertEquals(401, afterLogout.statusCode());
    }

    @Test
    public void test04_paginationAndOrgStudent() throws Exception {
        String adminToken = login("admin", "123456");
        HttpResponse<String> pageResp = get("/admin/students?page=1&size=2", adminToken);
        assertEquals(0, code(json(pageResp)));
        Map<String, Object> page = data(json(pageResp));
        assertEquals(1, ((Number) page.get("page")).intValue());
        assertEquals(2, ((Number) page.get("size")).intValue());
        assertTrue(((Number) page.get("total")).intValue() >= 4);
        assertEquals(2, ((List<?>) page.get("list")).size());
        assertTrue(page.containsKey("pages"));

        // baseURL 同时兼容 pageSize 别名
        HttpResponse<String> alias = get("/admin/students?page=1&pageSize=1", adminToken);
        assertEquals(1, ((List<?>) data(json(alias)).get("list")).size());

        String studentNo = "T" + (System.currentTimeMillis() % 100000000);
        Map<String, Object> student = new LinkedHashMap<>();
        student.put("username", studentNo);
        student.put("realName", "测试学生");
        student.put("studentNo", studentNo);
        student.put("gender", 1);
        student.put("collegeId", 1);
        student.put("majorId", 1);
        student.put("className", "测试班");
        student.put("phone", "13800138999");
        HttpResponse<String> saved = post("/admin/students/save", student, adminToken);
        assertEquals(0, code(json(saved)));
        Map<String, Object> savedData = data(json(saved));
        assertEquals(studentNo, savedData.get("username"));
        assertEquals("123456", savedData.get("defaultPassword"));

        HttpResponse<String> loginResp = loginRaw(studentNo, "123456");
        assertEquals(0, code(json(loginResp)));
        Map<String, Object> loginBody = data(json(loginResp));
        Map<?, ?> userMap = (Map<?, ?>) loginBody.get("user");
        assertEquals(0, ((Number) userMap.get("role")).intValue());
    }

    @Test
    public void test05_registrationCheckinAndRoadResult() throws Exception {
        String adminToken = login("admin", "123456");
        String refereeToken = login("referee", "123456");
        String studentToken = login("20250104", "123456");

        // 创建报名窗口开放中的路跑赛事与组别，避免依赖固定日期
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("name", "集成测试路跑赛" + System.currentTimeMillis());
        event.put("type", 1);
        event.put("location", "测试田径场");
        event.put("eventDate", LocalDate.now().plusDays(2).toString());
        event.put("signStart", now.minusDays(1).format(ISO));
        event.put("signEnd", now.plusDays(1).format(ISO));
        event.put("description", "自动化测试赛事");
        HttpResponse<String> savedEvent = post("/admin/events/save", event, adminToken);
        assertEquals(0, code(json(savedEvent)));
        long eventId = longValue(data(json(savedEvent)), "id");
        HttpResponse<String> published = post("/admin/events/status",
                Map.of("id", eventId, "status", 1), adminToken);
        assertEquals(0, code(json(published)));

        Map<String, Object> group = new LinkedHashMap<>();
        group.put("eventId", eventId);
        group.put("name", "5公里测试组");
        group.put("distanceKm", 5);
        group.put("quota", 10);
        group.put("fee", 0);
        group.put("genderLimit", 0);
        group.put("status", 1);
        HttpResponse<String> savedGroup = post("/admin/groups/save", group, adminToken);
        assertEquals(0, code(json(savedGroup)));
        long groupId = longValue(data(json(savedGroup)), "id");

        HttpResponse<String> detail = get("/events/" + eventId, studentToken);
        assertEquals(0, code(json(detail)));
        assertEquals(1, ((List<?>) data(json(detail)).get("groups")).size());

        Map<String, Object> regBody = new LinkedHashMap<>();
        regBody.put("eventId", eventId);
        regBody.put("groupId", groupId);
        regBody.put("emergencyName", "紧急联系人");
        regBody.put("emergencyPhone", "13900139000");
        regBody.put("clothesSize", "L");
        HttpResponse<String> regResp = post("/registrations", regBody, studentToken);
        assertEquals(0, code(json(regResp)));
        Map<String, Object> regData = data(json(regResp));
        long registrationId = longValue(regData, "id");
        String bibNo = (String) regData.get("bibNo");
        assertNotNull(bibNo);

        HttpResponse<String> duplicate = post("/registrations", regBody, studentToken);
        assertEquals(200, duplicate.statusCode());
        assertEquals(2002, code(json(duplicate)));

        HttpResponse<String> adminRegs = get("/admin/registrations?eventId=" + eventId + "&status=0", adminToken);
        assertEquals(1, list(json(adminRegs)).size());

        HttpResponse<String> review = post("/admin/registrations/" + registrationId + "/review",
                Map.of("pass", true, "remark", ""), adminToken);
        assertEquals(0, code(json(review)));
        Map<String, Object> reviewData = data(json(review));
        assertTrue(reviewData.get("recheck") instanceof Map<?, ?>);

        HttpResponse<String> checkin = post("/referee/checkin",
                Map.of("eventId", eventId, "keyword", bibNo), refereeToken);
        assertEquals(0, code(json(checkin)));
        Map<String, Object> checkinData = data(json(checkin));
        assertEquals("赵强", checkinData.get("realName"));
        assertEquals(1, ((Number) checkinData.get("checkinStatus")).intValue());

        HttpResponse<String> again = post("/referee/checkin",
                Map.of("eventId", eventId, "keyword", bibNo), refereeToken);
        assertEquals(2001, code(json(again)));

        HttpResponse<String> checkins = get("/referee/checkins?eventId=" + eventId, refereeToken);
        List<Map<String, Object>> checkinRows = list(json(checkins));
        assertEquals(1, checkinRows.size());
        assertEquals(1, ((Number) checkinRows.get(0).get("checkinStatus")).intValue());
        assertEquals(1, ((Number) checkinRows.get(0).get("registrationStatus")).intValue());

        HttpResponse<String> result = post("/referee/results", Map.of(
                "registrationId", registrationId, "gunTime", 1500, "chipTime", 1480, "status", 1),
                refereeToken);
        assertEquals(0, code(json(result)));
        Map<String, Object> resultData = data(json(result));
        assertEquals(1480, ((Number) resultData.get("chipTime")).intValue());
        assertNotNull(resultData.get("paceSeconds"));

        HttpResponse<String> results = get("/results?eventId=" + eventId, studentToken);
        List<Map<String, Object>> resultRows = list(json(results));
        assertEquals(1, resultRows.size());
        assertEquals(bibNo, resultRows.get(0).get("bibNo"));

        HttpResponse<String> my = get("/results/my", studentToken);
        assertFalse(list(json(my)).isEmpty());

        HttpResponse<String> export = get("/results/export?eventId=" + eventId, adminToken);
        assertEquals(200, export.statusCode());
        assertTrue(export.headers().firstValue("content-type").orElse("").contains("text/csv"));
        assertTrue(export.body().contains("参赛号"));
        assertTrue(export.body().contains(bibNo));

        HttpResponse<String> exportForbidden = get("/results/export?eventId=" + eventId, studentToken);
        assertEquals(403, exportForbidden.statusCode());
    }

    @Test
    public void test06_meetFlow() throws Exception {
        String adminToken = login("admin", "123456");
        String refereeToken = login("referee", "123456");

        HttpResponse<String> scheduleResp = get("/admin/meet/schedule?eventId=2", adminToken);
        assertEquals(0, code(json(scheduleResp)));
        List<Map<String, Object>> schedules = list(json(scheduleResp));
        assertFalse(schedules.isEmpty());
        long arrangementId = longValue(schedules.get(0), "id");

        HttpResponse<String> save = post("/referee/meet/results", Map.of(
                "arrangementId", arrangementId, "rawScore", 12, "unit", "auto", "status", 1), refereeToken);
        assertEquals(0, code(json(save)));
        Map<String, Object> saved = data(json(save));
        assertNotNull(saved.get("converted"));
        assertEquals(1, ((Number) saved.get("rank")).intValue());

        HttpResponse<String> results = get("/meet/results?eventId=2", adminToken);
        assertFalse(list(json(results)).isEmpty());
        HttpResponse<String> awards = get("/meet/results/awards?eventId=2", adminToken);
        assertFalse(list(json(awards)).isEmpty());

        HttpResponse<String> convert = post("/meet/units/convert",
                Map.of("value", "3'45.50\"", "itemType", 0), adminToken);
        assertEquals(0, code(json(convert)));
        assertEquals(225.5, ((Number) data(json(convert)).get("seconds")).doubleValue(), 0.01);

        HttpResponse<String> orderbook = get("/admin/meet/orderbook?eventId=2", adminToken);
        assertEquals(0, code(json(orderbook)));
        assertTrue(data(json(orderbook)).get("schedules") instanceof List<?>);

        HttpResponse<String> feedback = post("/meet/feedback", Map.of(
                "content", "集成测试反馈", "contact", "13800138000"), login("20250101", "123456"));
        assertEquals(0, code(json(feedback)));
        long feedbackId = longValue(data(json(feedback)), "id");
        HttpResponse<String> reply = post("/admin/meet/feedback/" + feedbackId + "/reply",
                Map.of("reply", "已收到"), adminToken);
        assertEquals(0, code(json(reply)));
        assertEquals(1, ((Number) data(json(reply)).get("status")).intValue());
    }

    @Test
    public void test07_runFlow() throws Exception {
        String adminToken = login("admin", "123456");
        String studentToken = login("20250101", "123456");

        HttpResponse<String> tasks = get("/run/tasks", studentToken);
        assertEquals(0, code(json(tasks)));
        List<Map<String, Object>> taskList = list(json(tasks));
        assertFalse(taskList.isEmpty());
        long taskId = longValue(taskList.get(0), "id");
        assertTrue(taskList.get(0).containsKey("completedTimes"));

        HttpResponse<String> routes = get("/run/routes", studentToken);
        assertEquals(0, code(json(routes)));
        Map<String, Object> route = list(json(routes)).get(0);
        long routeId = longValue(route, "id");
        List<Map<String, Object>> checkpoints = (List<Map<String, Object>>) route.get("checkpoints");
        List<Integer> checkpointIds = checkpoints.stream()
                .map(item -> ((Number) item.get("id")).intValue()).toList();

        LocalDate taskStart = LocalDate.parse(String.valueOf(taskList.get(0).get("startDate")));
        LocalDate taskEnd = LocalDate.parse(String.valueOf(taskList.get(0).get("endDate")));
        LocalDate runDay = taskStart.plusDays(1);
        if (runDay.isAfter(taskEnd)) {
            runDay = taskStart;
        }
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("taskId", taskId);
        record.put("routeId", routeId);
        record.put("startTime", runDay + "T07:00:00");
        record.put("endTime", runDay + "T07:10:00");
        record.put("distanceM", 2000);
        record.put("checkpointIds", checkpointIds);
        HttpResponse<String> created = post("/run/records", record, studentToken);
        assertEquals(0, code(json(created)));
        Map<String, Object> recordData = data(json(created));
        long recordId = longValue(recordData, "id");
        assertEquals(0, ((Number) recordData.get("status")).intValue());

        HttpResponse<String> reviewed = post("/admin/run/records/" + recordId + "/review",
                Map.of("pass", true), adminToken);
        assertEquals(0, code(json(reviewed)));
        assertEquals(1, ((Number) data(json(reviewed)).get("status")).intValue());

        // 异常的里程触发异常记录生成
        record.put("distanceM", 500);
        record.put("startTime", runDay + "T08:00:00");
        record.put("endTime", runDay + "T08:05:00");
        HttpResponse<String> anomalyRecord = post("/run/records", record, studentToken);
        assertEquals(0, code(json(anomalyRecord)));
        Map<String, Object> anomalyData = data(json(anomalyRecord));
        assertEquals(3, ((Number) anomalyData.get("status")).intValue());

        HttpResponse<String> anomalies = get("/admin/run/anomalies?status=0", adminToken);
        List<Map<String, Object>> anomalyRows = list(json(anomalies));
        assertFalse(anomalyRows.isEmpty());
        long anomalyId = longValue(anomalyRows.get(0), "id");
        HttpResponse<String> handled = post("/admin/run/anomalies/" + anomalyId + "/handle",
                Map.of("status", 1), adminToken);
        assertEquals(0, code(json(handled)));
        assertEquals(1, ((Number) data(json(handled)).get("handleStatus")).intValue());
    }

    @Test
    public void test08_fitnessAndStatsAndContent() throws Exception {
        String adminToken = login("admin", "123456");
        String studentToken = login("20250101", "123456");

        HttpResponse<String> projects = get("/admin/fitness/projects", adminToken);
        assertEquals(0, code(json(projects)));
        assertFalse(list(json(projects)).isEmpty());

        Map<String, Object> record = new LinkedHashMap<>();
        record.put("userId", 3);
        record.put("projectId", 1);
        record.put("term", "2026-2027-1");
        record.put("rawValue", 235);
        HttpResponse<String> saved = post("/admin/fitness/records", record, adminToken);
        assertEquals(0, code(json(saved)));
        Map<String, Object> savedData = data(json(saved));
        assertEquals(80.0, ((Number) savedData.get("score")).doubleValue(), 0.01);
        assertEquals("良好", savedData.get("grade"));

        HttpResponse<String> mine = get("/fitness/my?term=2026-2027-1", studentToken);
        assertEquals(0, code(json(mine)));
        Map<String, Object> mineData = data(json(mine));
        assertTrue(mineData.get("items") instanceof List<?>);
        assertNotNull(mineData.get("totalScore"));

        HttpResponse<byte[]> qr = getBytes("/fitness/qr?term=2026-2027-1", studentToken);
        assertEquals(200, qr.statusCode());
        assertTrue(qr.headers().firstValue("content-type").orElse("").contains("image/png"));
        assertTrue(qr.body().length > 100);
        assertEquals((byte) 0x89, qr.body()[0]);

        HttpResponse<String> overview = get("/admin/stats/overview", adminToken);
        assertEquals(0, code(json(overview)));
        Map<String, Object> overviewData = data(json(overview));
        assertNotNull(overviewData.get("activeEventCount"));
        assertNotNull(overviewData.get("registrationTotal"));

        HttpResponse<String> stats = get("/admin/stats?type=registration", adminToken);
        assertEquals(0, code(json(stats)));
        assertTrue(data(json(stats)).get("categories") instanceof List<?>);
        assertTrue(data(json(stats)).get("values") instanceof List<?>);

        HttpResponse<String> notices = get("/notices", adminToken);
        assertEquals(0, code(json(notices)));
        assertFalse(list(json(notices)).isEmpty());

        HttpResponse<String> surveys = get("/surveys", studentToken);
        assertEquals(0, code(json(surveys)));
        List<Map<String, Object>> surveyList = list(json(surveys));
        assertFalse(surveyList.isEmpty());
        long surveyId = longValue(surveyList.get(0), "id");
        HttpResponse<String> detail = get("/surveys/" + surveyId, studentToken);
        assertEquals(0, code(json(detail)));
        assertTrue(data(json(detail)).get("questions") instanceof List<?>);

        HttpResponse<byte[]> template = getBytes("/admin/students/import/template", adminToken);
        assertEquals(200, template.statusCode());
        assertTrue(template.body().length > 100);
        assertEquals('P', (char) template.body()[0]);
        assertEquals('K', (char) template.body()[1]);
    }

    @Test
    public void test09_sliderCaptchaContractAndTolerance() throws Exception {
        HttpResponse<String> captchaResp = get("/auth/captcha", null);
        assertEquals(0, code(json(captchaResp)));
        Map<String, Object> captcha = data(json(captchaResp));
        String bgImage = String.valueOf(captcha.get("bgImage"));
        String pieceImage = String.valueOf(captcha.get("pieceImage"));
        assertTrue(bgImage.startsWith("data:image/png;base64,"));
        assertTrue(pieceImage.startsWith("data:image/png;base64,"));
        BufferedImage bg = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(
                bgImage.substring("data:image/png;base64,".length()))));
        BufferedImage piece = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(
                pieceImage.substring("data:image/png;base64,".length()))));
        assertNotNull(bg);
        assertNotNull(piece);
        assertEquals(300, bg.getWidth());
        assertEquals(160, bg.getHeight());
        assertEquals(46, piece.getWidth());
        assertEquals(46, piece.getHeight());
        assertEquals(0, piece.getRGB(0, 0) >>> 24);
        assertEquals(300, ((Number) captcha.get("bgWidth")).intValue());
        assertEquals(160, ((Number) captcha.get("bgHeight")).intValue());
        assertEquals(46, ((Number) captcha.get("pieceSize")).intValue());
        int pieceY = ((Number) captcha.get("pieceY")).intValue();
        assertTrue(pieceY >= 0 && pieceY <= 160 - 46);
        assertFalse(captcha.containsKey("targetX"));
        String key = (String) captcha.get("captchaKey");
        int targetX = peekCaptchaTargetX(key);

        // 超出 ±5 逻辑像素容差失败，且该验证码立即失效
        Map<String, Object> wrong = new LinkedHashMap<>();
        wrong.put("username", "admin");
        wrong.put("password", "123456");
        wrong.put("captchaKey", key);
        wrong.put("captchaX", targetX + 6);
        HttpResponse<String> wrongResp = post("/auth/login", wrong, null);
        assertEquals(2001, code(json(wrongResp)));

        Map<String, Object> reuse = new LinkedHashMap<>();
        reuse.put("username", "admin");
        reuse.put("password", "123456");
        reuse.put("captchaKey", key);
        reuse.put("captchaX", targetX);
        HttpResponse<String> reuseResp = post("/auth/login", reuse, null);
        assertEquals(2001, code(json(reuseResp)));

        // 容差边界内（±5）允许登录
        String nextKey = captchaKey();
        int nextTarget = peekCaptchaTargetX(nextKey);
        Map<String, Object> edge = new LinkedHashMap<>();
        edge.put("username", "admin");
        edge.put("password", "123456");
        edge.put("captchaKey", nextKey);
        edge.put("captchaX", nextTarget + 5);
        HttpResponse<String> edgeResp = post("/auth/login", edge, null);
        assertEquals(0, code(json(edgeResp)));

        // 缺少 captchaX 时不能登录
        String noXKey = captchaKey();
        Map<String, Object> missing = new LinkedHashMap<>();
        missing.put("username", "admin");
        missing.put("password", "123456");
        missing.put("captchaKey", noXKey);
        HttpResponse<String> missingResp = post("/auth/login", missing, null);
        assertEquals(2001, code(json(missingResp)));
    }

    private static int peekCaptchaTargetX(String key) throws Exception {
        ClassLoader loader = webContext.getServletContext().getClassLoader();
        Class<?> clazz = loader.loadClass("com.startline.api.controller.AuthServlet");
        Object target = clazz.getMethod("peekTargetX", String.class).invoke(null, key);
        assertNotNull("验证码目标坐标不存在", target);
        return ((Number) target).intValue();
    }

    private static String captchaKey() throws Exception {
        HttpResponse<String> response = get("/auth/captcha", null);
        assertEquals(0, code(json(response)));
        return (String) data(json(response)).get("captchaKey");
    }

    private static HttpResponse<String> loginRaw(String username, String password) throws Exception {
        String key = captchaKey();
        int captchaX = peekCaptchaTargetX(key);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        body.put("captchaKey", key);
        body.put("captchaX", captchaX);
        return post("/auth/login", body, null);
    }

    private static String login(String username, String password) throws Exception {
        HttpResponse<String> response = loginRaw(username, password);
        Map<String, Object> body = json(response);
        assertEquals("登录失败：" + body.get("msg"), 0, code(body));
        Map<String, Object> data = data(body);
        String token = (String) data.get("accessToken");
        assertNotNull(token);
        return token;
    }

    private static HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static HttpResponse<byte[]> getBytes(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static HttpResponse<String> post(String path, Object body, String token) throws Exception {
        String payload = body == null ? "" : ApiResponse.MAPPER.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> json(HttpResponse<String> response) throws Exception {
        return ApiResponse.MAPPER.readValue(response.body(), new TypeReference<LinkedHashMap<String, Object>>() {
        });
    }

    private static int code(Map<String, Object> body) {
        return ((Number) body.get("code")).intValue();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> data(Map<String, Object> body) {
        return (Map<String, Object>) body.get("data");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> body) {
        return (List<Map<String, Object>>) data(body).get("list");
    }

    private static long longValue(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).longValue();
    }
}
