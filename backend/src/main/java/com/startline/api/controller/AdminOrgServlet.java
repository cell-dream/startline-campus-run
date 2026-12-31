package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Pages;
import com.startline.api.common.Values;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 学院 / 专业管理接口：供学生管理页面的下拉和学院专业页使用。 */
@WebServlet(urlPatterns = {
        "/admin/colleges", "/admin/colleges/save", "/admin/colleges/delete",
        "/admin/majors", "/admin/majors/save", "/admin/majors/delete"
})
public class AdminOrgServlet extends BaseApiServlet {

    private static final String COLLEGE_SELECT = "SELECT id, name, code, status, create_time AS createTime, "
            + "update_time AS updateTime FROM t_college ";
    private static final String MAJOR_SELECT = "SELECT m.id, m.college_id AS collegeId, m.name, m.code, m.status, "
            + "c.name AS collegeName, m.create_time AS createTime, m.update_time AS updateTime "
            + "FROM t_major m JOIN t_college c ON c.id = m.college_id ";

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        switch (path) {
            case "/admin/colleges" -> {
                requireGet(method);
                listColleges(req, resp);
            }
            case "/admin/colleges/save" -> {
                requirePost(method);
                ok(resp, saveCollege(body(req)));
            }
            case "/admin/colleges/delete" -> {
                requirePost(method);
                deleteCollege(body(req));
                ok(resp, null);
            }
            case "/admin/majors" -> {
                requireGet(method);
                listMajors(req, resp);
            }
            case "/admin/majors/save" -> {
                requirePost(method);
                ok(resp, saveMajor(body(req)));
            }
            case "/admin/majors/delete" -> {
                requirePost(method);
                deleteMajor(body(req));
                ok(resp, null);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void listColleges(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String keyword = param(req, "keyword");
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (name LIKE ? OR code LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
        }
        int safePage = page(req);
        int safeSize = (req.getParameter("size") == null && req.getParameter("pageSize") == null) ? 100 : size(req);
        int offset = (safePage - 1) * safeSize;
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_college " + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(safeSize);
            listParams.add(offset);
            List<Map<String, Object>> list = Sql.query(conn,
                    COLLEGE_SELECT + where + " ORDER BY id ASC LIMIT ? OFFSET ?", listParams.toArray());
            ok(resp, Pages.of(safePage, safeSize, total, list));
        } catch (SQLException e) {
            throw new RuntimeException("查询学院列表失败", e);
        }
    }

    private void listMajors(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long collegeId = longParam(req, "collegeId");
        String keyword = param(req, "keyword");
        StringBuilder sql = new StringBuilder(MAJOR_SELECT).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (collegeId != null) {
            if (collegeId <= 0) {
                throw ApiException.badRequest("学院 ID 不合法");
            }
            sql.append(" AND m.college_id = ? ");
            params.add(collegeId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (m.name LIKE ? OR m.code LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY m.id ASC");
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> list = Sql.query(conn, sql.toString(), params.toArray());
            ok(resp, listOf(list));
        } catch (SQLException e) {
            throw new RuntimeException("查询专业列表失败", e);
        }
    }

    private Map<String, Object> saveCollege(Map<String, Object> body) {
        String name = required(body, "name", "请输入学院名称");
        String code = required(body, "code", "请输入学院代码");
        if (name.length() > 64) {
            throw ApiException.badRequest("学院名称不能超过 64 个字符");
        }
        if (code.length() > 32) {
            throw ApiException.badRequest("学院代码不能超过 32 个字符");
        }
        Integer status = Values.intVal(body, "status");
        if (status == null) {
            status = 1;
        }
        if (status != 0 && status != 1) {
            throw ApiException.badRequest("学院状态不合法");
        }
        Long id = Values.longVal(body, "id");
        if (id != null && id <= 0) {
            throw ApiException.badRequest("学院 ID 不合法");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (exists(conn, "SELECT COUNT(*) FROM t_college WHERE name = ? AND id <> ?", name, id == null ? -1L : id)) {
                throw ApiException.business("学院名称已存在");
            }
            if (exists(conn, "SELECT COUNT(*) FROM t_college WHERE code = ? AND id <> ?", code, id == null ? -1L : id)) {
                throw ApiException.business("学院代码已存在");
            }
            if (id == null) {
                id = Sql.insert(conn, "INSERT INTO t_college (name, code, status) VALUES (?, ?, ?)", name, code, status);
            } else {
                if (Sql.count(conn, "SELECT COUNT(*) FROM t_college WHERE id = ?", id) == 0) {
                    throw ApiException.notFound("学院不存在");
                }
                Sql.update(conn, "UPDATE t_college SET name = ?, code = ?, status = ? WHERE id = ?", name, code, status, id);
            }
            return Sql.one(conn, COLLEGE_SELECT + " WHERE id = ? LIMIT 1", id);
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                throw ApiException.business("学院名称或代码已存在");
            }
            throw new RuntimeException("保存学院失败", e);
        }
    }

    private Map<String, Object> saveMajor(Map<String, Object> body) {
        Long collegeId = Values.longVal(body, "collegeId");
        if (collegeId == null || collegeId <= 0) {
            throw ApiException.badRequest("请选择所属学院");
        }
        String name = required(body, "name", "请输入专业名称");
        String code = required(body, "code", "请输入专业代码");
        if (name.length() > 64) {
            throw ApiException.badRequest("专业名称不能超过 64 个字符");
        }
        if (code.length() > 32) {
            throw ApiException.badRequest("专业代码不能超过 32 个字符");
        }
        Integer status = Values.intVal(body, "status");
        if (status == null) {
            status = 1;
        }
        if (status != 0 && status != 1) {
            throw ApiException.badRequest("专业状态不合法");
        }
        Long id = Values.longVal(body, "id");
        if (id != null && id <= 0) {
            throw ApiException.badRequest("专业 ID 不合法");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.count(conn, "SELECT COUNT(*) FROM t_college WHERE id = ?", collegeId) == 0) {
                throw ApiException.badRequest("所属学院不存在");
            }
            if (exists(conn, "SELECT COUNT(*) FROM t_major WHERE college_id = ? AND name = ? AND id <> ?",
                    collegeId, name, id == null ? -1L : id)) {
                throw ApiException.business("该学院下已有同名专业");
            }
            if (exists(conn, "SELECT COUNT(*) FROM t_major WHERE code = ? AND id <> ?", code, id == null ? -1L : id)) {
                throw ApiException.business("专业代码已存在");
            }
            if (id == null) {
                id = Sql.insert(conn, "INSERT INTO t_major (college_id, name, code, status) VALUES (?, ?, ?, ?)",
                        collegeId, name, code, status);
            } else {
                if (Sql.count(conn, "SELECT COUNT(*) FROM t_major WHERE id = ?", id) == 0) {
                    throw ApiException.notFound("专业不存在");
                }
                Sql.update(conn, "UPDATE t_major SET college_id = ?, name = ?, code = ?, status = ? WHERE id = ?",
                        collegeId, name, code, status, id);
            }
            return Sql.one(conn, MAJOR_SELECT + " WHERE m.id = ? LIMIT 1", id);
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                throw ApiException.business("专业名称或代码已存在");
            }
            throw new RuntimeException("保存专业失败", e);
        }
    }

    private void deleteMajor(Map<String, Object> body) {
        Long id = Values.longVal(body, "id");
        if (id == null || id <= 0) {
            throw ApiException.badRequest("专业 ID 不合法");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.count(conn, "SELECT COUNT(*) FROM t_major WHERE id = ?", id) == 0) {
                throw ApiException.notFound("专业不存在");
            }
            long users = Sql.count(conn, "SELECT COUNT(*) FROM t_user WHERE major_id = ?", id);
            if (users > 0) {
                throw ApiException.business("该专业下存在 " + users + " 个账号，不能删除，请改为停用");
            }
            Sql.update(conn, "DELETE FROM t_major WHERE id = ?", id);
        } catch (SQLException e) {
            throw new RuntimeException("删除专业失败", e);
        }
    }

    private void deleteCollege(Map<String, Object> body) {
        Long id = Values.longVal(body, "id");
        if (id == null || id <= 0) {
            throw ApiException.badRequest("学院 ID 不合法");
        }
        try (Connection conn = DBUtil.getConnection()) {
            if (Sql.count(conn, "SELECT COUNT(*) FROM t_college WHERE id = ?", id) == 0) {
                throw ApiException.notFound("学院不存在");
            }
            long majors = Sql.count(conn, "SELECT COUNT(*) FROM t_major WHERE college_id = ?", id);
            if (majors > 0) {
                throw ApiException.business("该学院下存在 " + majors + " 个专业，请先删除专业或改为停用");
            }
            long users = Sql.count(conn, "SELECT COUNT(*) FROM t_user WHERE college_id = ?", id);
            if (users > 0) {
                throw ApiException.business("该学院下存在 " + users + " 个账号，不能删除，请改为停用");
            }
            Sql.update(conn, "DELETE FROM t_college WHERE id = ?", id);
        } catch (SQLException e) {
            throw new RuntimeException("删除学院失败", e);
        }
    }

    private static boolean exists(Connection conn, String sql, Object... params) throws SQLException {
        return Sql.count(conn, sql, params) > 0;
    }

    private static boolean isDuplicateKey(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sql) {
                if ("23000".equals(sql.getSQLState()) || sql.getErrorCode() == 1062) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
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

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value.trim();
    }

    private static Long longParam(HttpServletRequest req, String name) {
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
}
