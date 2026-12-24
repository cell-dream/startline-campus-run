package com.startline.api.dao.impl;

import com.startline.api.dao.CheckinDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 检录签到 DAO。 */
public class CheckinDaoImpl implements CheckinDao {

    private static final String ROSTER_SELECT =
            "SELECT r.id AS registrationId, r.event_id AS eventId, e.name AS eventName, e.status AS eventStatus, "
                    + "r.group_id AS groupId, g.event_id AS groupEventId, g.name AS groupName, g.status AS groupStatus, "
                    + "r.user_id AS userId, r.bib_no AS bibNo, "
                    + "r.status AS registrationStatus, u.real_name AS realName, u.student_no AS studentNo, "
                    + "u.class_name AS className, u.phone, c.id AS checkinId, "
                    + "COALESCE(c.status, 0) AS checkinStatus, c.checkin_time AS checkinTime, "
                    + "c.operator_id AS operatorId "
                    + "FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id JOIN t_user u ON u.id = r.user_id "
                    + "LEFT JOIN t_checkin c ON c.registration_id = r.id ";

    @Override
    public Map<String, Object> findRegistration(Connection conn, long eventId, String keyword, Long registrationId) {
        try {
            if (registrationId != null) {
                return Sql.one(conn, ROSTER_SELECT + " WHERE r.id = ? FOR UPDATE", registrationId);
            }
            String sql = ROSTER_SELECT + " WHERE r.event_id = ? AND (r.bib_no = ? OR u.student_no = ?) ";
            List<Object> params = new ArrayList<>();
            params.add(eventId);
            params.add(keyword);
            params.add(keyword);
            Long numeric = parseLong(keyword);
            if (numeric != null) {
                sql += " OR r.id = ? ";
                params.add(numeric);
            }
            sql += " ORDER BY r.id ASC LIMIT 1 FOR UPDATE";
            return Sql.one(conn, sql, params.toArray());
        } catch (SQLException e) {
            throw new RuntimeException("查询检录报名信息失败", e);
        }
    }

    @Override
    public long insertCheckin(Connection conn, long registrationId, long eventId, long operatorId) {
        try {
            return Sql.insert(conn, "INSERT INTO t_checkin (registration_id, event_id, operator_id, checkin_time, status) "
                            + "VALUES (?, ?, ?, NOW(), 1)",
                    registrationId, eventId, operatorId);
        } catch (SQLException e) {
            throw new RuntimeException("签到核销失败", e);
        }
    }

    @Override
    public void activateCheckin(Connection conn, long checkinId, long operatorId) {
        try {
            Sql.update(conn, "UPDATE t_checkin SET status = 1, operator_id = ?, checkin_time = NOW() WHERE id = ?",
                    operatorId, checkinId);
        } catch (SQLException e) {
            throw new RuntimeException("更新签到记录失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> list(long eventId, String keyword, Integer checkinStatus) {
        StringBuilder sql = new StringBuilder(ROSTER_SELECT).append(" WHERE r.event_id = ? ");
        List<Object> params = new ArrayList<>();
        params.add(eventId);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ? OR r.bib_no LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (checkinStatus != null) {
            sql.append(" AND COALESCE(c.status, 0) = ? ");
            params.add(checkinStatus);
        }
        sql.append(" ORDER BY r.status = 1 DESC, r.id ASC");
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.query(conn, sql.toString(), params.toArray());
        } catch (SQLException e) {
            throw new RuntimeException("查询检录名单失败", e);
        }
    }

    private static Long parseLong(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
