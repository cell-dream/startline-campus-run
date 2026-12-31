package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Pages;
import com.startline.api.common.Values;
import com.startline.api.dao.OrgDao;
import com.startline.api.dao.impl.OrgDaoImpl;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.util.DBUtil;
import com.startline.api.util.PasswordUtil;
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
import java.util.regex.Pattern;

/** 角色管理接口：管理学生、管理员、裁判/录入员三类账号及其角色与启禁用状态。 */
@WebServlet(urlPatterns = {"/admin/roles", "/admin/roles/save", "/admin/roles/status"})
public class RoleServlet extends BaseApiServlet {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{4,20}$");
    private static final Pattern STUDENT_NO = Pattern.compile("^[A-Za-z0-9]{4,20}$");
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String SELECT =
            "SELECT u.id, u.username, u.real_name AS realName, u.student_no AS studentNo, u.gender, "
                    + "u.college_id AS collegeId, u.major_id AS majorId, u.class_name AS className, u.phone, "
                    + "u.avatar, u.role, u.status, u.last_login_time AS lastLoginTime, u.create_time AS createTime, "
                    + "c.name AS collegeName, m.name AS majorName "
                    + "FROM t_user u LEFT JOIN t_college c ON c.id = u.college_id "
                    + "LEFT JOIN t_major m ON m.id = u.major_id ";

    private final OrgDao orgDao = new OrgDaoImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        switch (path) {
            case "/admin/roles" -> {
                requireMethod(method, "GET");
                list(req, resp);
            }
            case "/admin/roles/save" -> {
                requireMethod(method, "POST");
                save(req, resp);
            }
            case "/admin/roles/status" -> {
                requireMethod(method, "POST");
                toggleStatus(req, resp);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void list(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String keyword = param(req, "keyword");
        Integer role = optionalInt(req, "role");
        Integer status = optionalInt(req, "status");
        Long collegeId = optionalLong(req, "collegeId");
        Long majorId = optionalLong(req, "majorId");
        if (role != null && (role < 0 || role > 2)) {
            throw ApiException.badRequest("角色筛选不合法");
        }
        if (status != null && status != 0 && status != 1) {
            throw ApiException.badRequest("账号状态不合法");
        }
        int page = Math.max(page(req), 1);
        int size = Math.min(Math.max(size(req), 1), 100);
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (u.username LIKE ? OR u.real_name LIKE ? OR u.student_no LIKE ? OR u.phone LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (role != null) {
            where.append(" AND u.role = ? ");
            params.add(role);
        }
        if (status != null) {
            where.append(" AND u.status = ? ");
            params.add(status);
        }
        if (collegeId != null) {
            where.append(" AND u.college_id = ? ");
            params.add(collegeId);
        }
        if (majorId != null) {
            where.append(" AND u.major_id = ? ");
            params.add(majorId);
        }
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_user u" + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(size);
            listParams.add((page - 1) * size);
            List<Map<String, Object>> rows = Sql.query(conn,
                    SELECT + where + " ORDER BY u.role ASC, u.id DESC LIMIT ? OFFSET ?", listParams.toArray());
            ok(resp, Pages.of(page, size, total, rows));
        } catch (SQLException e) {
            throw new RuntimeException("查询角色列表失败", e);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        String username = required(body, "username", "请输入登录账号");
        if (!USERNAME.matcher(username).matches()) {
            throw ApiException.badRequest("登录账号为 4-20 位字母、数字或下划线");
        }
        String realName = required(body, "realName", "请输入真实姓名");
        if (realName.length() > 32) {
            throw ApiException.badRequest("真实姓名不能超过 32 个字符");
        }
        Integer role = Values.intVal(body, "role");
        if (role == null) {
            role = 0;
        }
        if (role < 0 || role > 2) {
            throw ApiException.badRequest("角色只允许学生 0、管理员 1、裁判/录入员 2");
        }
        if (id == null && role == 1) {
            throw ApiException.business("系统只保留一个管理员账号，不能新增管理员");
        }
        Integer gender = Values.intVal(body, "gender");
        if (gender == null) {
            gender = role == 0 ? 1 : 0;
        }
        if (gender < 0 || gender > 2) {
            throw ApiException.badRequest("性别参数不合法");
        }
        String studentNo = trimToNull(Values.str(body, "studentNo"));
        if (role == 0) {
            if (studentNo == null || !STUDENT_NO.matcher(studentNo).matches()) {
                throw ApiException.badRequest("学生学号为 4-20 位数字或字母且必填");
            }
        } else if (studentNo != null && !STUDENT_NO.matcher(studentNo).matches()) {
            throw ApiException.badRequest("学号为 4-20 位数字或字母");
        }
        Long collegeId = Values.longVal(body, "collegeId");
        Long majorId = Values.longVal(body, "majorId");
        String className = trimToNull(Values.str(body, "className"));
        if (className != null && className.length() > 32) {
            throw ApiException.badRequest("班级名称不能超过 32 个字符");
        }
        if (role == 0) {
            if (collegeId == null || collegeId <= 0 || majorId == null || majorId <= 0 || className == null) {
                throw ApiException.badRequest("学生账号必须填写学院、专业和班级");
            }
        }
        if (collegeId != null && collegeId > 0) {
            College college = orgDao.findCollegeById(collegeId);
            if (college == null || college.getStatus() == null || college.getStatus() != 1) {
                throw ApiException.badRequest("学院不存在或已停用");
            }
        } else {
            collegeId = null;
        }
        if (majorId != null && majorId > 0) {
            Major major = orgDao.findMajorById(majorId);
            if (major == null || major.getStatus() == null || major.getStatus() != 1) {
                throw ApiException.badRequest("专业不存在或已停用");
            }
            if (collegeId == null || major.getCollegeId() == null || !major.getCollegeId().equals(collegeId)) {
                throw ApiException.badRequest("专业不存在或不属于所选学院");
            }
        } else {
            majorId = null;
        }
        String phone = trimToNull(Values.str(body, "phone"));
        if (role == 0 && phone == null) {
            throw ApiException.badRequest("请输入手机号");
        }
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("手机号格式不正确");
        }
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> existing = null;
            if (id != null) {
                if (id <= 0) {
                    throw ApiException.badRequest("账号 ID 不合法");
                }
                existing = Sql.one(conn, SELECT + " WHERE u.id = ? LIMIT 1", id);
                if (existing == null) {
                    throw ApiException.notFound("账号不存在");
                }
                if (id == uid(req) && role != 1) {
                    throw ApiException.business("不能修改当前登录账号的管理员角色");
                }
                int oldRole = toInt(existing.get("role"));
                if (oldRole != 1 && role == 1) {
                    throw ApiException.business("系统只保留一个管理员账号，不能将其他账号改为管理员");
                }
                if (oldRole == 1 && role != 1) {
                    ensureAnotherActiveAdmin(conn, id);
                }
            }
            if (Sql.count(conn, "SELECT COUNT(*) FROM t_user WHERE username = ? AND id <> ?",
                    username, id == null ? -1L : id) > 0) {
                throw ApiException.business("登录账号已被占用");
            }
            if (studentNo != null && Sql.count(conn,
                    "SELECT COUNT(*) FROM t_user WHERE student_no = ? AND id <> ?",
                    studentNo, id == null ? -1L : id) > 0) {
                throw ApiException.business("该学号已存在");
            }
            long userId;
            if (id == null) {
                String salt = PasswordUtil.newSalt();
                String password = PasswordUtil.hash(salt, DEFAULT_PASSWORD);
                userId = Sql.insert(conn,
                        "INSERT INTO t_user (username, password, salt, real_name, student_no, gender, college_id, "
                                + "major_id, class_name, phone, avatar, role, status) "
                                + "VALUES (?,?,?,?,?,?,?,?,?,?,NULL,?,1)",
                        username, password, salt, realName, studentNo, gender, collegeId, majorId, className,
                        phone, role);
            } else {
                Sql.update(conn,
                        "UPDATE t_user SET username=?, real_name=?, student_no=?, gender=?, college_id=?, "
                                + "major_id=?, class_name=?, phone=?, role=? WHERE id=?",
                        username, realName, studentNo, gender, collegeId, majorId, className, phone, role, id);
                userId = id;
            }
            Map<String, Object> view = Sql.one(conn, SELECT + " WHERE u.id = ? LIMIT 1", userId);
            if (view != null && id == null) {
                view.put("defaultPassword", DEFAULT_PASSWORD);
            }
            ok(resp, view);
        } catch (SQLException e) {
            throw new RuntimeException("保存角色失败", e);
        }
    }

    private void toggleStatus(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Integer status = Values.intVal(body, "status");
        if (id == null || id <= 0) {
            throw ApiException.badRequest("账号 ID 不合法");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw ApiException.badRequest("账号状态不合法");
        }
        try (Connection conn = DBUtil.getConnection()) {
            Map<String, Object> row = Sql.one(conn, SELECT + " WHERE u.id = ? LIMIT 1", id);
            if (row == null) {
                throw ApiException.notFound("账号不存在");
            }
            if (id == uid(req) && status == 0) {
                throw ApiException.business("不能禁用当前登录账号");
            }
            if (toInt(row.get("role")) == 1 && status == 0) {
                ensureAnotherActiveAdmin(conn, id);
            }
            Sql.update(conn, "UPDATE t_user SET status = ? WHERE id = ?", status, id);
            ok(resp, Sql.one(conn, SELECT + " WHERE u.id = ? LIMIT 1", id));
        } catch (SQLException e) {
            throw new RuntimeException("更新账号状态失败", e);
        }
    }

    private void ensureAnotherActiveAdmin(Connection conn, long excludeId) throws SQLException {
        long others = Sql.count(conn,
                "SELECT COUNT(*) FROM t_user WHERE role = 1 AND status = 1 AND id <> ?", excludeId);
        if (others == 0) {
            throw ApiException.business("系统至少需要保留一个启用状态的管理员");
        }
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
