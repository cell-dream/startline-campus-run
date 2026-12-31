package com.startline.api.dao.impl;

import com.startline.api.dao.UserDao;
import com.startline.api.entity.User;
import com.startline.api.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 用户 DAO 实现：直接操作 t_user 表，统一使用 PreparedStatement。
 */
public class UserDaoImpl implements UserDao {

    private static final String SELECT_COLUMNS =
            "SELECT u.id, u.username, u.password, u.salt, u.real_name, u.student_no, u.gender, u.college_id, u.major_id, "
                    + "u.class_name, u.phone, u.avatar, u.role, u.status, u.last_login_time, u.create_time, "
                    + "c.name AS college_name, m.name AS major_name "
                    + "FROM t_user u LEFT JOIN t_college c ON c.id = u.college_id "
                    + "LEFT JOIN t_major m ON m.id = u.major_id ";

    private static final String SQL_FIND_BY_ACCOUNT =
            SELECT_COLUMNS + "WHERE u.username = ? OR u.student_no = ? LIMIT 1";
    private static final String SQL_FIND_BY_ID = SELECT_COLUMNS + "WHERE u.id = ? LIMIT 1";
    private static final String SQL_EXISTS_USERNAME =
            "SELECT 1 FROM t_user WHERE username = ? LIMIT 1";
    private static final String SQL_EXISTS_STUDENT_NO =
            "SELECT 1 FROM t_user WHERE student_no = ? LIMIT 1";
    private static final String SQL_INSERT =
            "INSERT INTO t_user (username, password, salt, real_name, student_no, gender, college_id, major_id, "
                    + "class_name, phone, avatar, role, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_UPDATE_LAST_LOGIN =
            "UPDATE t_user SET last_login_time = NOW() WHERE id = ?";

    @Override
    public User findByAccount(String account) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ACCOUNT)) {
            ps.setString(1, account);
            ps.setString(2, account);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询用户失败", e);
        }
    }

    @Override
    public User findById(long id) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询用户失败", e);
        }
    }

    @Override
    public boolean existsUsername(String username) {
        return exists(SQL_EXISTS_USERNAME, username);
    }

    @Override
    public boolean existsStudentNo(String studentNo) {
        return exists(SQL_EXISTS_STUDENT_NO, studentNo);
    }

    private boolean exists(String sql, String value) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("校验用户唯一性失败", e);
        }
    }

    @Override
    public long insert(User user) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPassword());
            ps.setString(3, user.getSalt());
            ps.setString(4, user.getRealName());
            ps.setString(5, user.getStudentNo());
            ps.setInt(6, user.getGender() == null ? 0 : user.getGender());
            if (user.getCollegeId() == null) {
                ps.setNull(7, java.sql.Types.BIGINT);
            } else {
                ps.setLong(7, user.getCollegeId());
            }
            if (user.getMajorId() == null) {
                ps.setNull(8, java.sql.Types.BIGINT);
            } else {
                ps.setLong(8, user.getMajorId());
            }
            ps.setString(9, user.getClassName());
            ps.setString(10, user.getPhone());
            ps.setString(11, user.getAvatar());
            ps.setInt(12, user.getRole() == null ? 0 : user.getRole());
            ps.setInt(13, user.getStatus() == null ? 1 : user.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    user.setId(id);
                    return id;
                }
            }
            throw new SQLException("未获取到新用户主键");
        } catch (SQLException e) {
            throw new RuntimeException("新增用户失败", e);
        }
    }

    @Override
    public void updateLastLogin(long id) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_LAST_LOGIN)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("更新最后登录时间失败", e);
        }
    }

    @Override
    public void updateProfile(long id, String realName, String phone, String className) {
        String sql = "UPDATE t_user SET real_name = ?, phone = ?, class_name = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, realName);
            ps.setString(2, phone);
            if (className == null) {
                ps.setNull(3, java.sql.Types.VARCHAR);
            } else {
                ps.setString(3, className);
            }
            ps.setLong(4, id);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("用户不存在");
            }
        } catch (SQLException e) {
            throw new RuntimeException("更新个人资料失败", e);
        }
    }

    @Override
    public void updatePassword(long id, String salt, String password) {
        String sql = "UPDATE t_user SET salt = ?, password = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, salt);
            ps.setString(2, password);
            ps.setLong(3, id);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("用户不存在");
            }
        } catch (SQLException e) {
            throw new RuntimeException("修改密码失败", e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPassword(rs.getString("password"));
        user.setSalt(rs.getString("salt"));
        user.setRealName(rs.getString("real_name"));
        user.setStudentNo(rs.getString("student_no"));
        user.setGender(rs.getInt("gender"));
        long collegeId = rs.getLong("college_id");
        user.setCollegeId(rs.wasNull() ? null : collegeId);
        long majorId = rs.getLong("major_id");
        user.setMajorId(rs.wasNull() ? null : majorId);
        user.setClassName(rs.getString("class_name"));
        user.setPhone(rs.getString("phone"));
        user.setAvatar(rs.getString("avatar"));
        user.setRole(rs.getInt("role"));
        user.setStatus(rs.getInt("status"));
        user.setCollegeName(rs.getString("college_name"));
        user.setMajorName(rs.getString("major_name"));
        user.setLastLoginTime(rs.getString("last_login_time"));
        user.setCreateTime(rs.getString("create_time"));
        return user;
    }
}
