package com.startline.api.dao.impl;

import com.startline.api.dao.OrgDao;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 学院 / 专业 DAO 实现。 */
public class OrgDaoImpl implements OrgDao {

    private static final String SQL_LIST_COLLEGES =
            "SELECT id, name, code, status FROM t_college WHERE status = 1 ORDER BY id ASC";
    private static final String SQL_LIST_MAJORS =
            "SELECT id, college_id, name, code, status FROM t_major "
                    + "WHERE status = 1 AND college_id = ? ORDER BY id ASC";
    private static final String SQL_FIND_COLLEGE =
            "SELECT id, name, code, status FROM t_college WHERE id = ? LIMIT 1";
    private static final String SQL_FIND_MAJOR =
            "SELECT id, college_id, name, code, status FROM t_major WHERE id = ? LIMIT 1";

    @Override
    public List<College> listColleges() {
        List<College> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_COLLEGES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapCollege(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询学院列表失败", e);
        }
        return list;
    }

    @Override
    public List<Major> listMajors(long collegeId) {
        List<Major> list = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_MAJORS)) {
            ps.setLong(1, collegeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapMajor(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询专业列表失败", e);
        }
        return list;
    }

    @Override
    public College findCollegeById(long id) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_COLLEGE)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCollege(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询学院失败", e);
        }
    }

    @Override
    public Major findMajorById(long id) {
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_MAJOR)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMajor(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询专业失败", e);
        }
    }

    private College mapCollege(ResultSet rs) throws SQLException {
        College college = new College();
        college.setId(rs.getLong("id"));
        college.setName(rs.getString("name"));
        college.setCode(rs.getString("code"));
        college.setStatus(rs.getInt("status"));
        return college;
    }

    private Major mapMajor(ResultSet rs) throws SQLException {
        Major major = new Major();
        major.setId(rs.getLong("id"));
        major.setCollegeId(rs.getLong("college_id"));
        major.setName(rs.getString("name"));
        major.setCode(rs.getString("code"));
        major.setStatus(rs.getInt("status"));
        return major;
    }
}
