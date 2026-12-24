package com.startline.api.dao.impl;

import com.startline.api.common.Values;
import com.startline.api.dao.ResultDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 路跑成绩 DAO：录入后用同一事务重算总排名与组别排名（跳跃排名）。 */
public class ResultDaoImpl implements ResultDao {

    private static final String RESULT_SELECT =
            "SELECT res.id, res.id AS resultId, res.registration_id AS registrationId, res.event_id AS eventId, "
                    + "res.gun_time AS gunTime, res.chip_time AS chipTime, res.pace_seconds AS paceSeconds, "
                    + "res.status, res.rank_overall AS rankOverall, res.rank_group AS rankGroup, "
                    + "res.published, res.operator_id AS operatorId, res.create_time AS createTime, "
                    + "res.update_time AS updateTime, r.group_id AS groupId, g.name AS groupName, "
                    + "r.bib_no AS bibNo, r.user_id AS userId, u.real_name AS realName, u.student_no AS studentNo, "
                    + "u.class_name AS className, e.name AS eventName "
                    + "FROM t_result res JOIN t_registration r ON r.id = res.registration_id "
                    + "JOIN t_event_group g ON g.id = r.group_id JOIN t_user u ON u.id = r.user_id "
                    + "JOIN t_event e ON e.id = res.event_id ";

    private static final String BOARD_SELECT =
            "SELECT r.id AS registrationId, res.id AS resultId, res.id AS id, r.event_id AS eventId, "
                    + "e.name AS eventName, r.group_id AS groupId, g.name AS groupName, r.user_id AS userId, "
                    + "r.bib_no AS bibNo, u.real_name AS realName, u.student_no AS studentNo, u.class_name AS className, "
                    + "res.gun_time AS gunTime, res.chip_time AS chipTime, res.pace_seconds AS paceSeconds, "
                    + "res.status, res.rank_overall AS rankOverall, res.rank_group AS rankGroup, res.published, "
                    + "res.create_time AS createTime, res.update_time AS updateTime "
                    + "FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id JOIN t_user u ON u.id = r.user_id ";

    @Override
    public Map<String, Object> findRegistration(Connection conn, long registrationId) {
        String sql = "SELECT r.id, r.event_id AS eventId, r.group_id AS groupId, r.user_id AS userId, "
                + "r.bib_no AS bibNo, r.status, u.real_name AS realName, g.name AS groupName, "
                + "g.distance_km AS distanceKm, e.type AS eventType, e.status AS eventStatus "
                + "FROM t_registration r JOIN t_event_group g ON g.id = r.group_id "
                + "JOIN t_event e ON e.id = r.event_id JOIN t_user u ON u.id = r.user_id "
                + "WHERE r.id = ? LIMIT 1 FOR UPDATE";
        try {
            return Sql.one(conn, sql, registrationId);
        } catch (SQLException e) {
            throw new RuntimeException("查询成绩报名信息失败", e);
        }
    }

    @Override
    public void upsert(Connection conn, Map<String, Object> data) {
        String sql = "INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, "
                + "published, operator_id) VALUES (?, ?, ?, ?, ?, ?, 1, ?) "
                + "ON DUPLICATE KEY UPDATE gun_time = VALUES(gun_time), chip_time = VALUES(chip_time), "
                + "pace_seconds = VALUES(pace_seconds), status = VALUES(status), published = 1, "
                + "operator_id = VALUES(operator_id)";
        try {
            Sql.update(conn, sql, Values.longVal(data, "registrationId"), Values.longVal(data, "eventId"),
                    data.get("gunTime"), data.get("chipTime"), data.get("paceSeconds"),
                    Values.intVal(data, "status", 1), Values.longVal(data, "operatorId"));
        } catch (SQLException e) {
            throw new RuntimeException("保存路跑成绩失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> listFinishedForRanking(Connection conn, long eventId) {
        String sql = "SELECT res.id, res.registration_id AS registrationId, res.chip_time AS chipTime, "
                + "r.group_id AS groupId FROM t_result res JOIN t_registration r ON r.id = res.registration_id "
                + "WHERE res.event_id = ? AND res.status = 1 AND res.chip_time IS NOT NULL "
                + "ORDER BY res.chip_time ASC, res.id ASC";
        try {
            return Sql.query(conn, sql, eventId);
        } catch (SQLException e) {
            throw new RuntimeException("查询待排名成绩失败", e);
        }
    }

    @Override
    public void updateRank(Connection conn, long resultId, Integer rankOverall, Integer rankGroup) {
        try {
            Sql.update(conn, "UPDATE t_result SET rank_overall = ?, rank_group = ? WHERE id = ?",
                    rankOverall, rankGroup, resultId);
        } catch (SQLException e) {
            throw new RuntimeException("更新成绩排名失败", e);
        }
    }

    @Override
    public void clearRanks(Connection conn, long eventId) {
        try {
            Sql.update(conn, "UPDATE t_result SET rank_overall = NULL, rank_group = NULL "
                    + "WHERE event_id = ? AND (status <> 1 OR chip_time IS NULL)", eventId);
        } catch (SQLException e) {
            throw new RuntimeException("清理无效成绩排名失败", e);
        }
    }

    @Override
    public Map<String, Object> findByRegistration(Connection conn, long registrationId) {
        try {
            return Sql.one(conn, RESULT_SELECT + " WHERE res.registration_id = ? LIMIT 1", registrationId);
        } catch (SQLException e) {
            throw new RuntimeException("查询成绩失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> list(Long eventId, Long groupId, String keyword, boolean includePending) {
        StringBuilder sql = new StringBuilder(BOARD_SELECT);
        sql.append(includePending ? " LEFT JOIN t_result res ON res.registration_id = r.id "
                : " JOIN t_result res ON res.registration_id = r.id ");
        sql.append(" WHERE r.status = 1 ");
        List<Object> params = new ArrayList<>();
        if (eventId != null) {
            sql.append(" AND r.event_id = ? ");
            params.add(eventId);
        }
        if (groupId != null) {
            sql.append(" AND r.group_id = ? ");
            params.add(groupId);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ? OR r.bib_no LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (includePending) {
            sql.append(" ORDER BY (res.id IS NULL) DESC, r.id ASC ");
        } else {
            sql.append(" ORDER BY (res.rank_overall IS NULL) ASC, res.rank_overall ASC, "
                    + "res.chip_time ASC, res.id ASC ");
        }
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.query(conn, sql.toString(), params.toArray());
        } catch (SQLException e) {
            throw new RuntimeException("查询成绩列表失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> listMy(long userId) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.query(conn, RESULT_SELECT + " WHERE r.user_id = ? ORDER BY res.create_time DESC, res.id DESC",
                    userId);
        } catch (SQLException e) {
            throw new RuntimeException("查询我的成绩失败", e);
        }
    }
}
