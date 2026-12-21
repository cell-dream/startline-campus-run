package com.startline.api.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.UploadUtil;
import com.startline.api.common.Values;
import com.startline.api.store.ApiStore;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 体测接口：项目/标准维护、成绩录入与导入、重算、补测资格审核、个人成绩与二维码。 */
@WebServlet(urlPatterns = {"/admin/fitness/projects", "/admin/fitness/projects/save", "/admin/fitness/standards",
        "/admin/fitness/standards/save", "/admin/fitness/records", "/admin/fitness/records/import",
        "/admin/fitness/records/recalculate", "/admin/fitness/eligibility", "/admin/fitness/eligibility/review",
        "/fitness/my", "/fitness/qr"})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class FitnessServlet extends BaseApiServlet {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private record ScoreResult(double score, String grade, boolean pass) {
    }

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/admin/fitness/projects" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listProjects(req));
            }
            case "/admin/fitness/projects/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveProject(req));
            }
            case "/admin/fitness/standards" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listStandards(req));
            }
            case "/admin/fitness/standards/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveStandard(req));
            }
            case "/admin/fitness/records" -> {
                if ("GET".equals(method)) {
                    ok(resp, listRecords(req));
                } else if ("POST".equals(method)) {
                    ok(resp, createRecord(req));
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            case "/admin/fitness/records/import" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, importRecords(req));
            }
            case "/admin/fitness/records/recalculate" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, recalculate(req));
            }
            case "/admin/fitness/eligibility" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listEligibility(req));
            }
            case "/admin/fitness/eligibility/review" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, reviewEligibility(req));
            }
            case "/fitness/my" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, myFitness(req));
            }
            case "/fitness/qr" -> {
                require(method.equals("GET"), "不支持的请求方法");
                writeQr(req, resp);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listProjects(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("fitnessProjects"),
                row -> ApiUtil.matchesKeyword(keyword, row.get("name"), row.get("unit")));
        ApiUtil.sortByIdAsc(rows);
        return listOf(rows);
    }

    private Map<String, Object> saveProject(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String name = Values.str(body, "name", "");
        String unit = Values.str(body, "unit", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入体测项目名称");
        }
        if (unit.isEmpty()) {
            throw ApiException.badRequest("请选择单位");
        }
        double weight = Values.doubleVal(body, "weight") == null ? 1 : Values.doubleVal(body, "weight");
        if (weight <= 0) {
            throw ApiException.badRequest("权重必须大于 0");
        }
        ApiStore store = ApiStore.get();
        Long id = Values.longVal(body, "id");
        for (Map<String, Object> item : store.all("fitnessProjects")) {
            if (id != null && id.equals(Values.longVal(item, "id"))) {
                continue;
            }
            if (name.equalsIgnoreCase(Values.str(item, "name"))) {
                throw ApiException.conflict("体测项目名称已存在");
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            if (store.find("fitnessProjects", id) == null) {
                throw ApiException.notFound("体测项目不存在");
            }
            row.put("id", id);
        }
        row.put("name", name.trim());
        row.put("unit", unit.trim());
        row.put("weight", ApiUtil.round(weight, 2));
        row.put("updateTime", ApiStore.now());
        Map<String, Object> saved = store.upsert("fitnessProjects", row);
        if (saved.get("createTime") == null) {
            saved.put("createTime", ApiStore.now());
        }
        store.persist();
        return saved;
    }

    private Map<String, Object> listStandards(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String projectId = param(req, "projectId");
        String gender = param(req, "gender");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("fitnessStandards"), row ->
                ApiUtil.equalsValue(projectId, row.get("projectId")) && ApiUtil.equalsValue(gender, row.get("gender")));
        rows.sort(Comparator.comparingInt((Map<String, Object> row) -> Values.intVal(row, "projectId", 0))
                .thenComparingInt(row -> Values.intVal(row, "gender", 0))
                .thenComparingDouble(row -> Values.doubleVal(row, "thresholdMin", 0)));
        for (Map<String, Object> row : rows) {
            Map<String, Object> project = store.find("fitnessProjects", row.get("projectId"));
            row.put("projectName", project == null ? null : project.get("name"));
            row.put("unit", project == null ? null : project.get("unit"));
        }
        return listOf(rows);
    }

    private Map<String, Object> saveStandard(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long projectId = Values.longVal(body, "projectId");
        if (projectId == null) {
            throw ApiException.badRequest("请选择体测项目");
        }
        ApiStore store = ApiStore.get();
        if (store.find("fitnessProjects", projectId) == null) {
            throw ApiException.notFound("体测项目不存在");
        }
        int gender = Values.intVal(body, "gender", 0);
        if (gender != 1 && gender != 2) {
            throw ApiException.badRequest("请选择性别");
        }
        Double min = Values.doubleVal(body, "thresholdMin");
        Double max = Values.doubleVal(body, "thresholdMax");
        if (min == null || max == null || max < min) {
            throw ApiException.badRequest("阈值范围不合法");
        }
        double score = Values.doubleVal(body, "score") == null ? 0 : Values.doubleVal(body, "score");
        if (score < 0 || score > 100) {
            throw ApiException.badRequest("得分范围为 0-100");
        }
        Long id = Values.longVal(body, "id");
        if (id != null && store.find("fitnessStandards", id) == null) {
            throw ApiException.notFound("评分标准不存在");
        }
        for (Map<String, Object> item : store.all("fitnessStandards")) {
            if (id != null && id.equals(Values.longVal(item, "id"))) {
                continue;
            }
            if (projectId.equals(Values.longVal(item, "projectId"))
                    && Values.intVal(item, "gender", 0) == gender) {
                double otherMin = Values.doubleVal(item, "thresholdMin", 0);
                double otherMax = Values.doubleVal(item, "thresholdMax", 0);
                if (min < otherMax && max > otherMin) {
                    throw ApiException.conflict("评分区间与已有标准重叠");
                }
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            row.put("id", id);
        }
        row.put("projectId", projectId);
        row.put("gender", gender);
        row.put("thresholdMin", min);
        row.put("thresholdMax", max);
        row.put("score", score);
        row.put("updateTime", ApiStore.now());
        Map<String, Object> saved = store.upsert("fitnessStandards", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> listRecords(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String projectId = param(req, "projectId");
        String term = param(req, "term");
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("fitnessRecords"), row -> {
            if (!ApiUtil.equalsValue(projectId, row.get("projectId"))
                    || !ApiUtil.equalsValue(term, row.get("term"))
                    || !ApiUtil.equalsValue(status, row.get("status"))) {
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

    private Map<String, Object> createRecord(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long userId = Values.longVal(body, "userId");
        if (userId == null) {
            userId = Values.longVal(body, "studentId");
        }
        if (userId == null && ApiUtil.hasText(Values.str(body, "studentNo"))) {
            Map<String, Object> user = ApiStore.get().findBy("users", "studentNo", Values.str(body, "studentNo"));
            userId = user == null ? null : Values.longVal(user, "id");
        }
        Long projectId = Values.longVal(body, "projectId");
        String term = Values.str(body, "term", "");
        Double rawValue = Values.doubleVal(body, "rawValue");
        if (rawValue == null) {
            rawValue = ApiUtil.number(body.get("value"));
        }
        if (rawValue == null && body.get("rawScore") != null) {
            rawValue = ApiUtil.number(body.get("rawScore"));
        }
        if (userId == null || projectId == null) {
            throw ApiException.badRequest("请填写学生与体测项目");
        }
        if (!term.matches("\\d{4}-\\d{4}-[12]")) {
            throw ApiException.badRequest("学期格式应为 2026-2027-1");
        }
        if (rawValue == null) {
            throw ApiException.badRequest("请输入有效的原始成绩");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", userId);
        if (user == null || Values.intVal(user, "role", 0) != 0) {
            throw ApiException.notFound("学生不存在");
        }
        Map<String, Object> project = store.find("fitnessProjects", projectId);
        if (project == null) {
            throw ApiException.notFound("体测项目不存在");
        }
        Map<String, Object> saved = upsertRecord(store, user, project, term, rawValue,
                Values.str(body, "testDate", ApiUtil.today()), Values.str(body, "batchNo", defaultBatchNo()), uid(req));
        syncEligibility(store, Values.longVal(user, "id", 0), term);
        store.persist();
        Map<String, Object> view = recordView(store, saved);
        return view;
    }

    private Map<String, Object> upsertRecord(ApiStore store, Map<String, Object> user, Map<String, Object> project,
            String term, double rawValue, String testDate, String batchNo, long recorderId) {
        long userId = Values.longVal(user, "id", 0);
        long projectId = Values.longVal(project, "id", 0);
        Map<String, Object> existing = null;
        for (Map<String, Object> item : store.all("fitnessRecords")) {
            if (Values.longVal(item, "userId", -1) == userId
                    && Values.longVal(item, "projectId", -1) == projectId
                    && term.equals(Values.str(item, "term"))) {
                existing = item;
                break;
            }
        }
        ScoreResult result = score(store, project, user, rawValue);
        Map<String, Object> row = existing == null ? new LinkedHashMap<>() : existing;
        if (existing == null) {
            row.put("userId", userId);
            row.put("projectId", projectId);
            row.put("term", term);
            row.put("createTime", ApiStore.now());
        }
        row.put("rawValue", ApiUtil.round(rawValue, 2));
        row.put("value", ApiUtil.round(rawValue, 2));
        row.put("score", result.score());
        row.put("grade", result.grade());
        row.put("pass", result.pass());
        row.put("status", existing != null && Values.intVal(existing, "status", 0) == 3 ? 3
                : result.pass() ? 1 : 2);
        row.put("recorderId", recorderId);
        row.put("testDate", testDate == null || testDate.isBlank() ? ApiUtil.today() : testDate);
        row.put("batchNo", batchNo == null || batchNo.isBlank() ? defaultBatchNo() : batchNo);
        row.put("updateTime", ApiStore.now());
        return existing == null ? store.add("fitnessRecords", row) : row;
    }

    private ScoreResult score(ApiStore store, Map<String, Object> project, Map<String, Object> user,
            double rawValue) {
        long projectId = Values.longVal(project, "id", 0);
        int gender = Values.intVal(user, "gender", 0);
        List<Map<String, Object>> standards = store.where("fitnessStandards",
                row -> Values.longVal(row, "projectId", -1) == projectId);
        Map<String, Object> matched = null;
        for (Map<String, Object> standard : standards) {
            if (Values.intVal(standard, "gender", 0) != gender) {
                continue;
            }
            double min = Values.doubleVal(standard, "thresholdMin", 0);
            double max = Values.doubleVal(standard, "thresholdMax", 0);
            if (rawValue >= min && rawValue <= max) {
                matched = standard;
                break;
            }
        }
        if (matched == null) {
            double bestDistance = Double.MAX_VALUE;
            for (Map<String, Object> standard : standards) {
                if (Values.intVal(standard, "gender", 0) != gender) {
                    continue;
                }
                double min = Values.doubleVal(standard, "thresholdMin", 0);
                double max = Values.doubleVal(standard, "thresholdMax", 0);
                double distance = rawValue < min ? min - rawValue : rawValue > max ? rawValue - max : 0;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    matched = standard;
                }
            }
        }
        if (matched == null) {
            throw ApiException.business("该项目尚未配置当前性别的评分标准");
        }
        double score = Values.doubleVal(matched, "score", 0);
        String grade;
        if (score >= 90) {
            grade = "优秀";
        } else if (score >= 80) {
            grade = "良好";
        } else if (score >= 60) {
            grade = "及格";
        } else {
            grade = "不及格";
        }
        return new ScoreResult(ApiUtil.round(score, 1), grade, score >= 60);
    }

    private void syncEligibility(ApiStore store, long userId, String term) {
        List<Map<String, Object>> records = store.where("fitnessRecords",
                row -> Values.longVal(row, "userId", -1) == userId && term.equals(Values.str(row, "term")));
        List<String> failingProjects = new ArrayList<>();
        for (Map<String, Object> record : records) {
            if (Values.intVal(record, "status", 0) == 2 || Values.doubleVal(record, "score", 100) < 60) {
                if (Values.intVal(record, "status", 0) != 3) {
                    Map<String, Object> project = store.find("fitnessProjects", record.get("projectId"));
                    failingProjects.add(project == null ? "未知项目" : Values.str(project, "name", "未知项目"));
                }
            }
        }
        Map<String, Object> eligibility = null;
        for (Map<String, Object> item : store.all("fitnessEligibility")) {
            if (Values.longVal(item, "userId", -1) == userId && term.equals(Values.str(item, "term"))) {
                eligibility = item;
                break;
            }
        }
        if (!failingProjects.isEmpty()) {
            String reason = "体测成绩不合格：" + String.join("、", failingProjects);
            if (eligibility == null) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("userId", userId);
                row.put("term", term);
                row.put("reason", reason);
                row.put("status", 1);
                row.put("reviewerId", null);
                row.put("reviewRemark", null);
                row.put("reviewedAt", null);
                row.put("createTime", ApiStore.now());
                store.add("fitnessEligibility", row);
            } else {
                int status = Values.intVal(eligibility, "status", 0);
                if (status == 0) {
                    eligibility.put("status", 1);
                }
                if (status == 0 || status == 1) {
                    eligibility.put("reason", reason);
                }
            }
        } else if (eligibility != null && Values.intVal(eligibility, "status", 0) == 1
                && Values.str(eligibility, "reason", "").startsWith("体测成绩不合格")) {
            store.remove("fitnessEligibility", eligibility.get("id"));
        }
    }

    private Map<String, Object> importRecords(HttpServletRequest req) throws IOException {
        ApiStore store = ApiStore.get();
        try {
            Long projectId = null;
            String projectParam = req.getParameter("projectId");
            if (projectParam != null && !projectParam.isBlank()) {
                projectId = Long.parseLong(projectParam.trim());
            }
            String term = req.getParameter("term");
            if (projectId == null || term == null || !term.trim().matches("\\d{4}-\\d{4}-[12]")) {
                throw ApiException.badRequest("缺少体测项目或学期参数");
            }
            term = term.trim();
            Map<String, Object> project = store.find("fitnessProjects", projectId);
            if (project == null) {
                throw ApiException.notFound("体测项目不存在");
            }
            Part part = req.getPart("file");
            List<List<String>> rows = UploadUtil.readRows(part);
            if (rows.isEmpty()) {
                throw ApiException.badRequest("导入文件为空");
            }
            List<String> header = rows.get(0);
            int noCol = UploadUtil.headerIndex(header, "学号", "studentNo");
            int valueCol = UploadUtil.headerIndex(header, "原始值", "原始成绩", "成绩", "value");
            if (noCol < 0) {
                noCol = 0;
            }
            if (valueCol < 0) {
                valueCol = 1;
            }
            if (valueCol == noCol) {
                valueCol = noCol + 1;
            }
            String batchNo = "B" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            List<Map<String, Object>> failures = new ArrayList<>();
            Set<Long> affectedUsers = new LinkedHashSet<>();
            int success = 0;
            int total = Math.max(0, rows.size() - 1);
            for (int i = 1; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                String studentNo = UploadUtil.cell(row, noCol);
                if (studentNo.isEmpty()) {
                    failures.add(failure(i + 1, "学号为空"));
                    continue;
                }
                Map<String, Object> user = store.findBy("users", "studentNo", studentNo);
                if (user == null) {
                    failures.add(failure(i + 1, "学号不存在：" + studentNo));
                    continue;
                }
                Double rawValue = ApiUtil.number(UploadUtil.cell(row, valueCol));
                if (rawValue == null) {
                    failures.add(failure(i + 1, "原始成绩格式不正确"));
                    continue;
                }
                try {
                    Map<String, Object> saved = upsertRecord(store, user, project, term, rawValue,
                            ApiUtil.today(), batchNo, uid(req));
                    affectedUsers.add(Values.longVal(saved, "userId", 0));
                    success++;
                } catch (ApiException e) {
                    failures.add(failure(i + 1, e.getMessage()));
                }
            }
            for (Long affected : affectedUsers) {
                syncEligibility(store, affected, term);
            }
            store.persist();
            Map<String, Object> receipt = new LinkedHashMap<>();
            receipt.put("total", total);
            receipt.put("success", success);
            receipt.put("failures", failures);
            receipt.put("batchNo", batchNo);
            return receipt;
        } catch (ServletException e) {
            throw ApiException.badRequest("请使用 multipart/form-data 上传文件");
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("体测项目参数不合法");
        }
    }

    private Map<String, Object> failure(int row, String reason) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("row", row);
        item.put("reason", reason);
        return item;
    }

    private Map<String, Object> recalculate(HttpServletRequest req) throws IOException {
        Long projectId = Values.longVal(body(req), "projectId");
        ApiStore store = ApiStore.get();
        if (projectId != null && store.find("fitnessProjects", projectId) == null) {
            throw ApiException.notFound("体测项目不存在");
        }
        int total = 0;
        int updated = 0;
        Set<String> affected = new LinkedHashSet<>();
        for (Map<String, Object> record : store.all("fitnessRecords")) {
            if (projectId != null && !projectId.equals(Values.longVal(record, "projectId"))) {
                continue;
            }
            total++;
            Map<String, Object> project = store.find("fitnessProjects", record.get("projectId"));
            Map<String, Object> user = store.find("users", record.get("userId"));
            if (project == null || user == null || Values.intVal(record, "status", 0) == 3) {
                continue;
            }
            Double rawValue = Values.doubleVal(record, "rawValue");
            if (rawValue == null) {
                continue;
            }
            ScoreResult result;
            try {
                result = score(store, project, user, rawValue);
            } catch (ApiException e) {
                continue;
            }
            record.put("score", result.score());
            record.put("grade", result.grade());
            record.put("pass", result.pass());
            record.put("status", result.pass() ? 1 : 2);
            record.put("updateTime", ApiStore.now());
            updated++;
            affected.add(Values.longVal(record, "userId", 0) + "|" + Values.str(record, "term", ""));
        }
        for (String key : affected) {
            String[] parts = key.split("\\|", -1);
            syncEligibility(store, Long.parseLong(parts[0]), parts[1]);
        }
        store.persist();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total);
        data.put("updated", updated);
        return data;
    }

    private Map<String, Object> listEligibility(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String term = param(req, "term");
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("fitnessEligibility"), row -> {
            if (!ApiUtil.equalsValue(term, row.get("term")) || !ApiUtil.equalsValue(status, row.get("status"))) {
                return false;
            }
            Map<String, Object> user = store.find("users", row.get("userId"));
            return ApiUtil.matchesKeyword(keyword, Values.str(user, "realName"), Values.str(user, "studentNo"));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(eligibilityView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> reviewEligibility(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        if (id == null) {
            throw ApiException.badRequest("缺少补测资格记录 ID");
        }
        boolean pass = Values.boolVal(body, "pass", false);
        String remark = Values.str(body, "remark", "");
        ApiStore store = ApiStore.get();
        Map<String, Object> eligibility = store.find("fitnessEligibility", id);
        if (eligibility == null) {
            throw ApiException.notFound("补测资格记录不存在");
        }
        if (Values.intVal(eligibility, "status", 0) != 1) {
            throw ApiException.conflict("该补测资格申请已处理");
        }
        if (!pass && remark.isBlank()) {
            throw ApiException.badRequest("请填写不通过原因");
        }
        eligibility.put("status", pass ? 2 : 3);
        eligibility.put("reviewRemark", pass ? (remark.isBlank() ? "通过" : remark.trim()) : remark.trim());
        eligibility.put("reviewerId", uid(req));
        eligibility.put("reviewedAt", ApiStore.now());
        eligibility.put("updateTime", ApiStore.now());
        store.persist();
        return eligibilityView(store, eligibility);
    }

    private Map<String, Object> eligibilityView(ApiStore store, Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>(row);
        Map<String, Object> user = store.find("users", row.get("userId"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("realName", user == null ? null : user.get("realName"));
        return view;
    }

    private Map<String, Object> myFitness(HttpServletRequest req) {
        long uid = uid(req);
        String term = param(req, "term", currentTerm());
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> records = store.where("fitnessRecords",
                row -> Values.longVal(row, "userId", -1) == uid && term.equals(Values.str(row, "term")));
        records.sort(Comparator.comparingLong(row -> Values.longVal(row, "id", 0)));
        List<Map<String, Object>> items = new ArrayList<>();
        double weightedSum = 0;
        double weightSum = 0;
        for (Map<String, Object> record : records) {
            Map<String, Object> view = recordView(store, record);
            items.add(view);
            Map<String, Object> project = store.find("fitnessProjects", record.get("projectId"));
            double weight = project == null ? 1 : Values.doubleVal(project, "weight", 1);
            double score = Values.doubleVal(record, "score", 0);
            weightedSum += score * weight;
            weightSum += weight;
        }
        Map<String, Object> eligibility = null;
        for (Map<String, Object> item : store.all("fitnessEligibility")) {
            if (Values.longVal(item, "userId", -1) == uid && term.equals(Values.str(item, "term"))) {
                eligibility = item;
                break;
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("term", term);
        data.put("items", items);
        data.put("records", items);
        data.put("totalScore", weightSum > 0 ? ApiUtil.round(weightedSum / weightSum, 1) : null);
        data.put("eligibility", eligibility);
        data.put("eligibilityStatus", eligibility == null ? null : Values.intVal(eligibility, "status", 0));
        return data;
    }

    private void writeQr(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        long uid = uid(req);
        String term = param(req, "term", currentTerm());
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", uid);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        List<Map<String, Object>> records = store.where("fitnessRecords",
                row -> Values.longVal(row, "userId", -1) == uid && term.equals(Values.str(row, "term")));
        double weightedSum = 0;
        double weightSum = 0;
        for (Map<String, Object> record : records) {
            Map<String, Object> project = store.find("fitnessProjects", record.get("projectId"));
            double weight = project == null ? 1 : Values.doubleVal(project, "weight", 1);
            weightedSum += Values.doubleVal(record, "score", 0) * weight;
            weightSum += weight;
        }
        String total = weightSum > 0 ? String.valueOf(ApiUtil.round(weightedSum / weightSum, 1)) : "-";
        String payload = "STARTLINE|" + uid + "|" + Values.str(user, "studentNo", "") + "|"
                + Values.str(user, "realName", "") + "|" + term + "|" + total;
        try {
            BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 240, 240,
                    Map.of(EncodeHintType.MARGIN, 1));
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < matrix.getWidth(); x++) {
                for (int y = 0; y < matrix.getHeight(); y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x14532D : 0xFFFFFF);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            byte[] bytes = out.toByteArray();
            resp.setContentType("image/png");
            resp.setHeader("Content-Disposition", "inline; filename=\"fitness-qr.png\"");
            resp.setContentLength(bytes.length);
            resp.getOutputStream().write(bytes);
        } catch (Exception e) {
            throw new IllegalStateException("二维码生成失败", e);
        }
    }

    private Map<String, Object> recordView(ApiStore store, Map<String, Object> record) {
        Map<String, Object> view = new LinkedHashMap<>(record);
        Map<String, Object> user = store.find("users", record.get("userId"));
        Map<String, Object> project = store.find("fitnessProjects", record.get("projectId"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("projectName", project == null ? null : project.get("name"));
        view.put("itemName", project == null ? null : project.get("name"));
        view.put("unit", project == null ? null : project.get("unit"));
        view.put("value", record.get("rawValue"));
        if (view.get("pass") == null && record.get("score") != null) {
            view.put("pass", Values.doubleVal(record, "score", 0) >= 60);
        }
        return view;
    }

    private String defaultBatchNo() {
        return "S" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
    }

    private String currentTerm() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        int month = today.getMonthValue();
        if (month >= 8) {
            return year + "-" + (year + 1) + "-1";
        }
        return (year - 1) + "-" + year + "-2";
    }
}
