package com.startline.api.dao.impl;

import com.startline.api.common.Values;
import com.startline.api.dao.StudentDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 学生管理 DAO：只查询 role=0 的学生，返回不含 password/salt 的视图字段。 */
public class StudentDaoImpl implements StudentDao {

    private static final String SELECT =
            "SELECT u.id, u.username, u.real_name AS realName, u.student_no AS studentNo, u.gender, "
                    + "u.college_id AS collegeId, u.major_id AS majorId, u.class_name AS className, u.phone, "
                    + "u.avatar, u.role, u.status, u.last_login_time AS lastLoginTime, u.create_time AS createTime, "
                    + "c.name AS collegeName, m.name AS majorName "
                    + "FROM t_user u LEFT JOIN t_college c ON c.id = u.college_id "
                    + "LEFT JOIN t_major m ON m.id = u.major_id ";

    @Override
    public Map<String, Object> page(int page, int size, String keyword, Long collegeId, Long majorId, Integer status) {
        StringBuilder where = new StringBuilder(" WHERE u.role = 0 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (u.username LIKE ? OR u.real_name LIKE ? OR u.student_no LIKE ? OR u.phone LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (collegeId != null) {
            where.append(" AND u.college_id = ? ");
            params.add(collegeId);
        }
        if (majorId != null) {
            where.append(" AND u.major_id = ? ");
            params.add(majorId);
        }
        if (status != null) {
            where.append(" AND u.status = ? ");
            params.add(status);
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int offset = (safePage - 1) * safeSize;
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_user u " + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(safeSize);
            listParams.add(offset);
            List<Map<String, Object>> list = Sql.query(conn,
                    SELECT + where + " ORDER BY u.id DESC LIMIT ? OFFSET ?", listParams.toArray());
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("total", total);
            result.put("list", list);
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("查询学生列表失败", e);
        }
    }

    @Override
    public Map<String, Object> findById(long id) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.one(conn, SELECT + " WHERE u.id = ? AND u.role = 0 LIMIT 1", id);
        } catch (SQLException e) {
            throw new RuntimeException("查询学生信息失败", e);
        }
    }

    @Override
    public boolean existsUsername(String username, Long excludeId) {
        return exists("SELECT COUNT(*) FROM t_user WHERE username = ? " + excludeSql(excludeId),
                excludeId == null ? new Object[]{username} : new Object[]{username, excludeId});
    }

    @Override
    public boolean existsStudentNo(String studentNo, Long excludeId) {
        return exists("SELECT COUNT(*) FROM t_user WHERE student_no = ? " + excludeSql(excludeId),
                excludeId == null ? new Object[]{studentNo} : new Object[]{studentNo, excludeId});
    }

    private static String excludeSql(Long excludeId) {
        return excludeId == null ? "" : " AND id <> ? ";
    }

    private boolean exists(String sql, Object[] params) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.count(conn, sql, params) > 0;
        } catch (SQLException e) {
            throw new RuntimeException("校验学生唯一性失败", e);
        }
    }

    @Override
    public long insert(Map<String, Object> data) {
        String sql = "INSERT INTO t_user (username, password, salt, real_name, student_no, gender, college_id, "
                + "major_id, class_name, phone, avatar, role, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, 0, 1)";
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.insert(conn, sql, Values.str(data, "username"), Values.str(data, "password"),
                    Values.str(data, "salt"), Values.str(data, "realName"), Values.str(data, "studentNo"),
                    Values.intVal(data, "gender", 1), Values.longVal(data, "collegeId"),
                    Values.longVal(data, "majorId"), Values.str(data, "className"), Values.str(data, "phone"));
        } catch (SQLException e) {
            throw new RuntimeException("新增学生失败", e);
        }
    }

    @Override
    public void update(long id, Map<String, Object> data) {
        String sql = "UPDATE t_user SET username = ?, real_name = ?, student_no = ?, gender = ?, college_id = ?, "
                + "major_id = ?, class_name = ?, phone = ? WHERE id = ? AND role = 0";
        try (Connection conn = DBUtil.getConnection()) {
            Sql.update(conn, sql, Values.str(data, "username"), Values.str(data, "realName"),
                    Values.str(data, "studentNo"), Values.intVal(data, "gender", 1),
                    Values.longVal(data, "collegeId"), Values.longVal(data, "majorId"),
                    Values.str(data, "className"), Values.str(data, "phone"), id);
        } catch (SQLException e) {
            throw new RuntimeException("更新学生失败", e);
        }
    }

    @Override
    public int updateStatus(long id, int status) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.update(conn, "UPDATE t_user SET status = ? WHERE id = ? AND role = 0", status, id);
        } catch (SQLException e) {
            throw new RuntimeException("更新学生状态失败", e);
        }
    }
}
