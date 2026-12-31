package com.startline.api.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 体测管理接口：项目/标准、成绩录入与导入、重算、补测资格审核、我的体测与二维码。 */
@WebServlet(urlPatterns = {
        "/admin/fitness/projects", "/admin/fitness/projects/save",
        "/admin/fitness/standards", "/admin/fitness/standards/save",
        "/admin/fitness/records", "/admin/fitness/records/import", "/admin/fitness/records/recalculate",
        "/admin/fitness/eligibility", "/admin/fitness/eligibility/review",
        "/fitness/my", "/fitness/qr"
})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024 + 1024, maxRequestSize = 6 * 1024 * 1024,
        fileSizeThreshold = 64 * 1024)
public class FitnessServlet extends BaseApiServlet {

    private static final Map<String, byte[]> QR_CACHE = new ConcurrentHashMap<>();
    private static final DateTimeFormatter BATCH = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/admin/fitness/projects" -> { requireMethod(method, "GET"); listProjects(req, resp); }
            case "/admin/fitness/projects/save" -> { requireMethod(method, "POST"); saveProject(req, resp); }
            case "/admin/fitness/standards" -> { requireMethod(method, "GET"); listStandards(req, resp); }
            case "/admin/fitness/standards/save" -> { requireMethod(method, "POST"); saveStandard(req, resp); }
            case "/admin/fitness/records" -> {
                if ("GET".equals(method)) {
                    listRecords(req, resp);
                } else if ("POST".equals(method)) {
                    saveRecord(req, resp);
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            case "/admin/fitness/records/import" -> { requireMethod(method, "POST"); importRecords(req, resp); }
            case "/admin/fitness/records/recalculate" -> { requireMethod(method, "POST"); recalculate(req, resp); }
            case "/admin/fitness/eligibility" -> { requireMethod(method, "GET"); listEligibility(req, resp); }
            case "/admin/fitness/eligibility/review" -> { requireMethod(method, "POST"); reviewEligibility(req, resp); }
            case "/fitness/my" -> { requireMethod(method, "GET"); myFitness(req, resp); }
            case "/fitness/qr" -> { requireMethod(method, "GET"); qr(req, resp); }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    /* ==================== 项目与标准 ==================== */

    private void listProjects(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String keyword = param(req, "keyword");
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows;
            if (keyword != null && !keyword.isBlank()) {
                rows = Sql.query(conn,
                        "SELECT id, name, unit, weight, create_time AS createTime FROM t_fitness_project "
                                + "WHERE name LIKE ? ORDER BY id ASC", "%" + keyword + "%");
            } else {
                rows = Sql.query(conn,
                        "SELECT id, name, unit, weight, create_time AS createTime FROM t_fitness_project ORDER BY id ASC");
            }
            ok(resp, rows);
        } catch (SQLException e) {
            throw new RuntimeException("查询体测项目失败", e);
        }
    }

    private void saveProject(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        String name = Values.str(body, "name", "").trim();
        require(!name.isEmpty(), "请输入项目名称");
        require(name.length() <= 32, "项目名称不能超过 32 个字符");
        String unit = Values.str(body, "unit", "").trim();
        require(!unit.isEmpty() && unit.length() <= 16, "请选择项目单位");
        double weight = Values.doubleVal(body, "weight", 0);
        require(weight > 0 && weight <= 100, "项目权重应大于 0");
        try (Connection conn = DBUtil.getConnection()) {
            long projectId;
            if (id != null && id > 0) {
                if (Sql.one(conn, "SELECT id FROM t_fitness_project WHERE id=?", id) == null) {
                    throw ApiException.notFound("体测项目不存在");
                }
                if (Sql.count(conn, "SELECT COUNT(*) FROM t_fitness_project WHERE name=? AND id<>?", name, id) > 0) {
                    throw ApiException.conflict("项目名称已存在");
                }
                Sql.update(conn, "UPDATE t_fitness_project SET name=?, unit=?, weight=? WHERE id=?",
                        name, unit, weight, id);
                projectId = id;
            } else {
                if (Sql.count(conn, "SELECT COUNT(*) FROM t_fitness_project WHERE name=?", name) > 0) {
                    throw ApiException.conflict("项目名称已存在");
                }
                projectId = Sql.insert(conn,
                        "INSERT INTO t_fitness_project (name, unit, weight) VALUES (?,?,?)", name, unit, weight);
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, name, unit, weight FROM t_fitness_project WHERE id=?", projectId));
        } catch (SQLException e) {
            throw new RuntimeException("保存体测项目失败", e);
        }
    }

    private void listStandards(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long projectId = optionalLong(req, "projectId");
        Integer gender = optionalInt(req, "gender");
        StringBuilder sql = new StringBuilder(
                "SELECT id, project_id AS projectId, gender, threshold_min AS thresholdMin, "
                        + "threshold_max AS thresholdMax, score FROM t_fitness_standard WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (projectId != null) {
            sql.append(" AND project_id=? ");
            params.add(projectId);
        }
        if (gender != null) {
            sql.append(" AND gender=? ");
            params.add(gender);
        }
        sql.append(" ORDER BY project_id ASC, gender ASC, threshold_min ASC");
        try (Connection conn = DBUtil.getConnection()) {
            ok(resp, Sql.query(conn, sql.toString(), params.toArray()));
        } catch (SQLException e) {
            throw new RuntimeException("查询评分标准失败", e);
        }
    }

    private void saveStandard(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Long projectId = Values.longVal(body, "projectId");
        require(projectId != null && projectId > 0, "请选择体测项目");
        int gender = Values.intVal(body, "gender", 1);
        require(gender == 0 || gender == 1 || gender == 2, "性别参数不合法");
        Double min = Values.doubleVal(body, "thresholdMin");
        Double max = Values.doubleVal(body, "thresholdMax");
        require(min != null && max != null, "请输入阈值上下限");
        require(min <= max, "阈值下限不能大于上限");
        double score = Values.doubleVal(body, "score", -1);
        require(score >= 0 && score <= 100, "得分应在 0-100 之间");
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_fitness_project WHERE id=?", projectId) == null) {
                throw ApiException.notFound("体测项目不存在");
            }
            long excludeId = id == null ? -1L : id;
            long overlap = Sql.count(conn,
                    "SELECT COUNT(*) FROM t_fitness_standard WHERE project_id=? AND gender=? AND id<>? "
                            + "AND NOT (threshold_max < ? OR threshold_min > ?)",
                    projectId, gender, excludeId, min, max);
            if (overlap > 0) {
                throw ApiException.business("评分区间与已有标准重叠");
            }
            long standardId;
            if (id != null && id > 0) {
                int affected = Sql.update(conn,
                        "UPDATE t_fitness_standard SET project_id=?, gender=?, threshold_min=?, threshold_max=?, score=? "
                                + "WHERE id=?",
                        projectId, gender, min, max, score, id);
                if (affected == 0) {
                    throw ApiException.notFound("评分标准不存在");
                }
                standardId = id;
            } else {
                standardId = Sql.insert(conn,
                        "INSERT INTO t_fitness_standard (project_id, gender, threshold_min, threshold_max, score) "
                                + "VALUES (?,?,?,?,?)", projectId, gender, min, max, score);
            }
            ok(resp, Sql.one(conn,
                    "SELECT id, project_id AS projectId, gender, threshold_min AS thresholdMin, "
                            + "threshold_max AS thresholdMax, score FROM t_fitness_standard WHERE id=?", standardId));
        } catch (SQLException e) {
            throw new RuntimeException("保存评分标准失败", e);
        }
    }

    /* ==================== 成绩 ==================== */

    private void listRecords(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long projectId = optionalLong(req, "projectId");
        String term = param(req, "term");
        Integer status = optionalInt(req, "status");
        String keyword = param(req, "keyword");
        int page = page(req);
        int size = size(req);
        StringBuilder from = new StringBuilder(
                " FROM t_fitness_record r JOIN t_user u ON u.id=r.user_id "
                        + "JOIN t_fitness_project p ON p.id=r.project_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (projectId != null) {
            from.append(" AND r.project_id=? ");
            params.add(projectId);
        }
        if (term != null && !term.isBlank()) {
            from.append(" AND r.term=? ");
            params.add(term.trim());
        }
        if (status != null) {
            from.append(" AND r.status=? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            from.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT r.id, r.user_id AS userId, u.student_no AS studentNo, u.real_name AS realName, "
                            + "r.project_id AS projectId, p.name AS projectName, p.name AS itemName, p.unit, "
                            + "r.term, r.raw_value AS rawValue, r.raw_value AS value, r.score, r.grade, r.status, "
                            + "r.recorder_id AS recorderId, r.test_date AS testDate, r.batch_no AS batchNo, "
                            + "r.create_time AS createTime" + from
                            + " ORDER BY r.test_date DESC, r.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询体测成绩失败", e);
        }
    }

    private void saveRecord(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long userId = Values.longVal(body, "userId");
        Long projectId = Values.longVal(body, "projectId");
        require(userId != null && userId > 0, "请填写学生 ID");
        require(projectId != null && projectId > 0, "请选择体测项目");
        String term = Values.str(body, "term", "").trim();
        if (term.isEmpty()) {
            term = currentTerm();
        }
        require(term.length() <= 16, "学期格式不正确");
        Double rawValue = Values.doubleVal(body, "rawValue");
        require(rawValue != null, "请输入原始成绩");
        require(rawValue >= 0, "原始成绩不能为负数");
        Date testDate = DateTimeUtil.parseDate(body, "testDate", "测试日期", false);
        if (testDate == null) {
            testDate = Date.valueOf(LocalDate.now());
        }
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> user = Sql.one(conn,
                    "SELECT id, real_name AS realName, student_no AS studentNo, gender, role FROM t_user WHERE id=?", userId);
            if (user == null) {
                throw ApiException.notFound("学生不存在");
            }
            require(toInt(user.get("role")) == 0, "只能为学生账号录入体测成绩");
            Map<String, Object> project = Sql.one(conn,
                    "SELECT id, name, unit FROM t_fitness_project WHERE id=?", projectId);
            if (project == null) {
                throw ApiException.notFound("体测项目不存在");
            }
            Evaluation evaluation = evaluate(conn, toInt(user.get("gender")), projectId, rawValue);
            upsertRecord(conn, userId, projectId, term, rawValue, evaluation, uid(req), testDate, null);
            syncEligibility(conn, userId, term, evaluation.pass,
                    "体测成绩不合格：" + project.get("name"));
            Map<String, Object> row = Sql.one(conn,
                    "SELECT r.id, r.user_id AS userId, u.student_no AS studentNo, u.real_name AS realName, "
                            + "r.project_id AS projectId, p.name AS projectName, r.term, r.raw_value AS rawValue, "
                            + "r.score, r.grade, r.status, r.test_date AS testDate, r.batch_no AS batchNo "
                            + "FROM t_fitness_record r JOIN t_user u ON u.id=r.user_id "
                            + "JOIN t_fitness_project p ON p.id=r.project_id "
                            + "WHERE r.user_id=? AND r.project_id=? AND r.term=?", userId, projectId, term);
            if (row != null) {
                row.put("pass", evaluation.pass);
                row.put("unit", project.get("unit"));
            }
            ok(resp, row);
        } catch (SQLException e) {
            throw new RuntimeException("录入体测成绩失败", e);
        }
    }

    private void importRecords(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long projectId = optionalLong(req, "projectId");
        require(projectId != null && projectId > 0, "请选择体测项目");
        String term = param(req, "term");
        if (term == null || term.isBlank()) {
            term = currentTerm();
        }
        Part part;
        try {
            part = req.getPart("file");
        } catch (Exception e) {
            throw ApiException.fileInvalid("请上传 .xlsx 成绩文件");
        }
        if (part == null || part.getSize() <= 0) {
            throw ApiException.fileInvalid("请上传 .xlsx 成绩文件");
        }
        String fileName = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName().toLowerCase();
        if (!fileName.endsWith(".xlsx")) {
            throw ApiException.fileInvalid("仅支持 .xlsx 格式的成绩文件");
        }
        List<List<String>> rows;
        try {
            rows = XlsxReader.read(part.getInputStream());
        } catch (IOException e) {
            throw ApiException.fileInvalid("成绩文件无法读取");
        }
        if (rows.size() < 2) {
            throw ApiException.fileInvalid("成绩文件中没有可导入的数据");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.one(conn, "SELECT id FROM t_fitness_project WHERE id=?", projectId) == null) {
                throw ApiException.notFound("体测项目不存在");
            }
            Map<String, Map<String, Object>> students = new HashMap<>();
            for (Map<String, Object> u : Sql.query(conn,
                    "SELECT id, real_name AS realName, student_no AS studentNo, gender FROM t_user WHERE role=0")) {
                if (u.get("studentNo") != null) {
                    students.put(String.valueOf(u.get("studentNo")).trim(), u);
                }
            }
            List<String> header = rows.get(0);
            int colNo = headerIndex(header, "学号", 0);
            int colValue = headerIndex(header, "原始值", 1);
            String batchNo = "B" + LocalDateTime.now().format(BATCH);
            List<Map<String, Object>> failures = new ArrayList<>();
            int success = 0;
            Date today = Date.valueOf(LocalDate.now());
            conn.setAutoCommit(false);
            try {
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
                    Map<String, Object> student = students.get(studentNo);
                    if (student == null) {
                        failures.add(failure(i + 1, "学号不存在：" + studentNo));
                        continue;
                    }
                    Double rawValue = parseDouble(cell(cells, colValue));
                    if (rawValue == null) {
                        failures.add(failure(i + 1, "原始成绩不是有效数字"));
                        continue;
                    }
                    if (rawValue < 0) {
                        failures.add(failure(i + 1, "原始成绩不能为负数"));
                        continue;
                    }
                    long userId = ((Number) student.get("id")).longValue();
                    Evaluation evaluation = evaluate(conn, toInt(student.get("gender")), projectId, rawValue);
                    upsertRecord(conn, userId, projectId, term, rawValue, evaluation, uid(req), today, batchNo);
                    syncEligibility(conn, userId, term, evaluation.pass,
                            "体测成绩不合格：" + Sql.one(conn, "SELECT name FROM t_fitness_project WHERE id=?", projectId).get("name"));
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
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("导入体测成绩失败", e);
        }
    }

    private void recalculate(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long projectId = Values.longVal(body, "projectId");
        String where = projectId == null ? "" : " AND r.project_id=?";
        try (Connection conn = DBUtil.getConnection()) {
            List<Object> params = new ArrayList<>();
            if (projectId != null) {
                params.add(projectId);
            }
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT r.id, r.user_id AS userId, r.project_id AS projectId, r.term, r.raw_value AS rawValue, "
                            + "u.gender, p.name AS projectName FROM t_fitness_record r "
                            + "JOIN t_user u ON u.id=r.user_id JOIN t_fitness_project p ON p.id=r.project_id "
                            + "WHERE 1=1" + where, params.toArray());
            int updated = 0;
            conn.setAutoCommit(false);
            try {
                for (Map<String, Object> row : rows) {
                    long id = ((Number) row.get("id")).longValue();
                    long userId = ((Number) row.get("userId")).longValue();
                    long pId = ((Number) row.get("projectId")).longValue();
                    double rawValue = ((Number) row.get("rawValue")).doubleValue();
                    Evaluation evaluation = evaluate(conn, toInt(row.get("gender")), pId, rawValue);
                    Sql.update(conn,
                            "UPDATE t_fitness_record SET score=?, grade=?, status=? WHERE id=?",
                            evaluation.score, evaluation.grade, evaluation.pass ? 1 : 2, id);
                    syncEligibility(conn, userId, String.valueOf(row.get("term")), evaluation.pass,
                            "体测成绩不合格：" + row.get("projectName"));
                    updated++;
                }
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("updated", updated);
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("重算体测成绩失败", e);
        }
    }

    /* ==================== 补测资格 ==================== */

    private void listEligibility(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String term = param(req, "term");
        Integer status = optionalInt(req, "status");
        String keyword = param(req, "keyword");
        int page = page(req);
        int size = size(req);
        StringBuilder from = new StringBuilder(
                " FROM t_fitness_eligibility e JOIN t_user u ON u.id=e.user_id "
                        + "LEFT JOIN t_user rv ON rv.id=e.reviewer_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (term != null && !term.isBlank()) {
            from.append(" AND e.term=? ");
            params.add(term.trim());
        }
        if (status != null) {
            from.append(" AND e.status=? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            from.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ?) ");
            String like = "%" + keyword + "%";
            params.add(like);
            params.add(like);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*)" + from, params.toArray());
            List<Object> pageParams = new ArrayList<>(params);
            pageParams.add(size);
            pageParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    "SELECT e.id, e.user_id AS userId, u.student_no AS studentNo, u.real_name AS realName, "
                            + "e.term, e.reason, e.status, e.reviewer_id AS reviewerId, rv.real_name AS reviewerName, "
                            + "e.review_remark AS reviewRemark, e.reviewed_at AS reviewedAt, e.create_time AS createTime"
                            + from + " ORDER BY e.create_time DESC, e.id DESC LIMIT ? OFFSET ?",
                    pageParams.toArray());
            ok(resp, pageResult(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询补测资格失败", e);
        }
    }

    private void reviewEligibility(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        require(id != null && id > 0, "补测资格 ID 不合法");
        boolean pass = Values.boolVal(body, "pass", false);
        String remark = Values.str(body, "remark", "");
        if (!pass) {
            require(remark != null && !remark.isBlank(), "不通过时必须填写审核意见");
        }
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> row = Sql.one(conn, "SELECT id, status FROM t_fitness_eligibility WHERE id=?", id);
            if (row == null) {
                throw ApiException.notFound("补测资格记录不存在");
            }
            if (toInt(row.get("status")) != 1) {
                throw ApiException.conflict("只有待审核的补测资格可以审核");
            }
            Sql.update(conn,
                    "UPDATE t_fitness_eligibility SET status=?, reviewer_id=?, review_remark=?, reviewed_at=NOW() WHERE id=?",
                    pass ? 2 : 3, uid(req), remark == null || remark.isBlank() ? null : remark.trim(), id);
            ok(resp, Sql.one(conn,
                    "SELECT id, user_id AS userId, term, reason, status, reviewer_id AS reviewerId, "
                            + "review_remark AS reviewRemark, reviewed_at AS reviewedAt FROM t_fitness_eligibility WHERE id=?",
                    id));
        } catch (SQLException e) {
            throw new RuntimeException("审核补测资格失败", e);
        }
    }

    /* ==================== 我的体测 / 二维码 ==================== */

    private void myFitness(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String term = param(req, "term");
        if (term == null || term.isBlank()) {
            term = currentTerm();
        }
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> items = Sql.query(conn,
                    "SELECT r.id, r.project_id AS projectId, p.name AS projectName, p.name AS itemName, "
                            + "p.unit, r.raw_value AS rawValue, r.raw_value AS value, r.score, r.grade, "
                            + "r.status, r.test_date AS testDate, r.term FROM t_fitness_record r "
                            + "JOIN t_fitness_project p ON p.id=r.project_id "
                            + "WHERE r.user_id=? AND r.term=? ORDER BY p.id ASC", uid(req), term);
            double totalScore = 0;
            double weightSum = 0;
            for (Map<String, Object> item : items) {
                if (toInt(item.get("status")) == 3 || item.get("score") == null) {
                    continue;
                }
                Double weight = Sql.one(conn, "SELECT weight FROM t_fitness_project WHERE id=?",
                        item.get("projectId")) == null ? null
                        : ((Number) Sql.one(conn, "SELECT weight FROM t_fitness_project WHERE id=?",
                        item.get("projectId")).get("weight")).doubleValue();
                double w = weight == null ? 1.0 : weight;
                totalScore += ((Number) item.get("score")).doubleValue() * w;
                weightSum += w;
            }
            Double weighted = weightSum > 0 ? Math.round(totalScore / weightSum * 10.0) / 10.0 : null;
            Map<String, Object> eligibility = Sql.one(conn,
                    "SELECT id, term, reason, status, reviewer_id AS reviewerId, review_remark AS reviewRemark, "
                            + "reviewed_at AS reviewedAt FROM t_fitness_eligibility WHERE user_id=? AND term=?",
                    uid(req), term);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("term", term);
            data.put("items", items);
            data.put("records", items);
            data.put("totalScore", weighted);
            data.put("eligibility", eligibility);
            data.put("eligibilityStatus", eligibility == null ? null : eligibility.get("status"));
            ok(resp, data);
        } catch (SQLException e) {
            throw new RuntimeException("查询我的体测失败", e);
        }
    }

    private void qr(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String term = param(req, "term");
        if (term == null || term.isBlank()) {
            term = currentTerm();
        }
        String key = uid(req) + "|" + term;
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> user = Sql.one(conn,
                    "SELECT id, real_name AS realName, student_no AS studentNo FROM t_user WHERE id=?", uid(req));
            if (user == null) {
                throw ApiException.notFound("用户不存在");
            }
            String cacheKey = key + "|" + user.get("studentNo");
            byte[] png = QR_CACHE.get(cacheKey);
            if (png == null) {
                String text = "STARTLINE|FITNESS|" + user.get("studentNo") + "|" + user.get("realName") + "|" + term;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try {
                    BitMatrix matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 320, 320);
                    int width = matrix.getWidth();
                    int height = matrix.getHeight();
                    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                    for (int y = 0; y < height; y++) {
                        for (int x = 0; x < width; x++) {
                            image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                        }
                    }
                    ImageIO.write(image, "png", out);
                    png = out.toByteArray();
                    QR_CACHE.put(cacheKey, png);
                } catch (Exception e) {
                    throw new RuntimeException("生成体测二维码失败", e);
                }
            }
            resp.setContentType("image/png");
            resp.setHeader("Cache-Control", "no-store");
            resp.setContentLength(png.length);
            resp.getOutputStream().write(png);
            resp.flushBuffer();
        } catch (SQLException e) {
            throw new RuntimeException("查询体测二维码失败", e);
        }
    }

    /* ==================== 评分逻辑与工具 ==================== */

    private record Evaluation(double score, String grade, boolean pass) {
    }

    private Evaluation evaluate(Connection conn, int userGender, long projectId, double rawValue) throws SQLException {
        List<Map<String, Object>> standards = Sql.query(conn,
                "SELECT gender, threshold_min AS thresholdMin, threshold_max AS thresholdMax, score "
                        + "FROM t_fitness_standard WHERE project_id=? AND gender IN (?, 0) "
                        + "ORDER BY CASE WHEN gender=? THEN 0 WHEN gender=0 THEN 1 ELSE 2 END, threshold_min ASC",
                projectId, userGender, userGender);
        Double score = null;
        for (Map<String, Object> standard : standards) {
            double min = ((Number) standard.get("thresholdMin")).doubleValue();
            double max = ((Number) standard.get("thresholdMax")).doubleValue();
            if (rawValue >= min && rawValue <= max) {
                score = ((Number) standard.get("score")).doubleValue();
                break;
            }
        }
        double finalScore = score == null ? 0.0 : score;
        String grade;
        if (finalScore >= 90) {
            grade = "优秀";
        } else if (finalScore >= 80) {
            grade = "良好";
        } else if (finalScore >= 60) {
            grade = "及格";
        } else {
            grade = "不及格";
        }
        return new Evaluation(finalScore, grade, finalScore >= 60);
    }

    private void upsertRecord(Connection conn, long userId, long projectId, String term, double rawValue,
                              Evaluation evaluation, long recorderId, Date testDate, String batchNo) throws SQLException {
        Sql.update(conn,
                "INSERT INTO t_fitness_record (user_id, project_id, term, raw_value, score, grade, status, "
                        + "recorder_id, test_date, batch_no) VALUES (?,?,?,?,?,?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE raw_value=VALUES(raw_value), score=VALUES(score), "
                        + "grade=VALUES(grade), status=VALUES(status), recorder_id=VALUES(recorder_id), "
                        + "test_date=VALUES(test_date), batch_no=VALUES(batch_no), update_time=NOW()",
                userId, projectId, term, rawValue, evaluation.score, evaluation.grade,
                evaluation.pass ? 1 : 2, recorderId, testDate, batchNo);
    }

    private void syncEligibility(Connection conn, long userId, String term, boolean pass, String reason) throws SQLException {
        if (pass) {
            // 重测/重算后成绩合格时，自动关闭此前仍在待审核的补测资格
            Sql.update(conn,
                    "UPDATE t_fitness_eligibility SET status=4, "
                            + "review_remark=COALESCE(review_remark, '成绩已合格，自动关闭'), reviewed_at=NOW() "
                            + "WHERE user_id=? AND term=? AND status=1",
                    userId, term);
            return;
        }
        Sql.update(conn,
                "INSERT INTO t_fitness_eligibility (user_id, term, reason, status) VALUES (?,?,?,1) "
                        + "ON DUPLICATE KEY UPDATE reason=VALUES(reason), "
                        + "status=IF(status IN (2, 4), status, 1), update_time=NOW()",
                userId, term, reason);
    }

    private static String currentTerm() {
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        int month = now.getMonthValue();
        if (month >= 8) {
            return year + "-" + (year + 1) + "-1";
        }
        if (month == 1) {
            return (year - 1) + "-" + year + "-1";
        }
        return (year - 1) + "-" + year + "-2";
    }

    private static Map<String, Object> failure(int row, String reason) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("row", row);
        m.put("reason", reason);
        return m;
    }

    private static int headerIndex(List<String> header, String name, int fallback) {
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

    private static Double parseDouble(String text) {
        try {
            return Double.parseDouble(text);
        } catch (Exception e) {
            return null;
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
