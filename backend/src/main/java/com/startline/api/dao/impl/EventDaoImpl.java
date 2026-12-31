package com.startline.api.dao.impl;

import com.startline.api.common.Values;
import com.startline.api.dao.EventDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 赛事与组别 DAO：分页在 SQL 层用 LIMIT/OFFSET 完成，同时单独查询 count。 */
public class EventDaoImpl implements EventDao {

    private static final String EVENT_COLUMNS =
            "SELECT e.id, e.name, e.type, e.description, e.location, e.sign_start AS signStart, "
                    + "e.sign_end AS signEnd, e.event_date AS eventDate, e.cover, e.status, "
                    + "e.create_by AS createBy, e.create_time AS createTime, e.update_time AS updateTime, "
                    + "(SELECT COUNT(*) FROM t_event_group g WHERE g.event_id = e.id) AS groupCount "
                    + "FROM t_event e ";

    private static final String GROUP_COLUMNS =
            "SELECT g.id, g.event_id AS eventId, g.name, g.distance_km AS distanceKm, g.quota, "
                    + "g.signed_count AS signedCount, (g.quota - g.signed_count) AS remainingQuota, "
                    + "g.fee, g.gender_limit AS genderLimit, g.status, "
                    + "g.create_time AS createTime, g.update_time AS updateTime FROM t_event_group g ";

    @Override
    public Map<String, Object> page(int page, int size, String keyword, Integer type, Integer status, boolean publicOnly) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (e.name LIKE ? OR e.location LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
        }
        if (type != null) {
            where.append(" AND e.type = ? ");
            params.add(type);
        }
        if (publicOnly) {
            where.append(" AND e.status IN (1, 2) ");
        }
        if (status != null) {
            where.append(" AND e.status = ? ");
            params.add(status);
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int offset = (safePage - 1) * safeSize;
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_event e " + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(safeSize);
            listParams.add(offset);
            List<Map<String, Object>> list = Sql.query(conn,
                    EVENT_COLUMNS + where + " ORDER BY e.id DESC LIMIT ? OFFSET ?", listParams.toArray());
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("total", total);
            result.put("list", list);
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("查询赛事列表失败", e);
        }
    }

    @Override
    public Map<String, Object> findById(long id) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.one(conn, EVENT_COLUMNS + " WHERE e.id = ? LIMIT 1", id);
        } catch (SQLException e) {
            throw new RuntimeException("查询赛事失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> listGroups(long eventId) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.query(conn, GROUP_COLUMNS + " WHERE g.event_id = ? ORDER BY g.id ASC", eventId);
        } catch (SQLException e) {
            throw new RuntimeException("查询组别列表失败", e);
        }
    }

    @Override
    public Map<String, Object> findGroupById(long id) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.one(conn, GROUP_COLUMNS + " WHERE g.id = ? LIMIT 1", id);
        } catch (SQLException e) {
            throw new RuntimeException("查询组别失败", e);
        }
    }

    @Override
    public Map<String, Object> findGroupByName(long eventId, String name, Long excludeId) {
        StringBuilder sql = new StringBuilder(GROUP_COLUMNS).append(" WHERE g.event_id = ? AND g.name = ? ");
        List<Object> params = new ArrayList<>();
        params.add(eventId);
        params.add(name);
        if (excludeId != null) {
            sql.append(" AND g.id <> ? ");
            params.add(excludeId);
        }
        sql.append(" LIMIT 1");
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.one(conn, sql.toString(), params.toArray());
        } catch (SQLException e) {
            throw new RuntimeException("校验组别名称失败", e);
        }
    }

    @Override
    public long insertEvent(Map<String, Object> data) {
        String sql = "INSERT INTO t_event (name, type, description, location, sign_start, sign_end, event_date, cover, status, create_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.insert(conn, sql,
                    Values.str(data, "name"), Values.intVal(data, "type"), Values.str(data, "description"),
                    Values.str(data, "location"), data.get("signStart"), data.get("signEnd"),
                    data.get("eventDate"), Values.str(data, "cover"), Values.intVal(data, "status", 0),
                    Values.longVal(data, "createBy"));
        } catch (SQLException e) {
            throw new RuntimeException("新增赛事失败", e);
        }
    }

    @Override
    public void updateEvent(long id, Map<String, Object> data) {
        String sql = "UPDATE t_event SET name = ?, type = ?, description = ?, location = ?, sign_start = ?, "
                + "sign_end = ?, event_date = ?, cover = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection()) {
            Sql.update(conn, sql,
                    Values.str(data, "name"), Values.intVal(data, "type"), Values.str(data, "description"),
                    Values.str(data, "location"), data.get("signStart"), data.get("signEnd"),
                    data.get("eventDate"), Values.str(data, "cover"), id);
        } catch (SQLException e) {
            throw new RuntimeException("更新赛事失败", e);
        }
    }

    @Override
    public int updateEventStatus(long id, int status) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.update(conn, "UPDATE t_event SET status = ? WHERE id = ?", status, id);
        } catch (SQLException e) {
            throw new RuntimeException("更新赛事状态失败", e);
        }
    }

    @Override
    public Map<String, Object> findForUpdate(Connection conn, long id) {
        try {
            return Sql.one(conn, "SELECT id, status, event_date AS eventDate, sign_start AS signStart, "
                    + "sign_end AS signEnd FROM t_event WHERE id = ? FOR UPDATE", id);
        } catch (SQLException e) {
            throw new RuntimeException("锁定赛事状态失败", e);
        }
    }

    @Override
    public int updateStatus(Connection conn, long id, int expectedStatus, int status) {
        try {
            return Sql.update(conn, "UPDATE t_event SET status = ? WHERE id = ? AND status = ?",
                    status, id, expectedStatus);
        } catch (SQLException e) {
            throw new RuntimeException("更新赛事状态失败", e);
        }
    }

    @Override
    public long insertGroup(Map<String, Object> data) {
        String sql = "INSERT INTO t_event_group (event_id, name, distance_km, quota, fee, gender_limit, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.insert(conn, sql,
                    Values.longVal(data, "eventId"), Values.str(data, "name"), Values.doubleVal(data, "distanceKm", 0),
                    Values.intVal(data, "quota", 0), Values.doubleVal(data, "fee", 0),
                    Values.intVal(data, "genderLimit", 0), Values.intVal(data, "status", 1));
        } catch (SQLException e) {
            throw new RuntimeException("新增组别失败", e);
        }
    }

    @Override
    public void updateGroup(long id, Map<String, Object> data) {
        String sql = "UPDATE t_event_group SET name = ?, distance_km = ?, quota = ?, fee = ?, "
                + "gender_limit = ?, status = ? WHERE id = ?";
        try (Connection conn = DBUtil.getConnection()) {
            Sql.update(conn, sql,
                    Values.str(data, "name"), Values.doubleVal(data, "distanceKm", 0),
                    Values.intVal(data, "quota", 0), Values.doubleVal(data, "fee", 0),
                    Values.intVal(data, "genderLimit", 0), Values.intVal(data, "status", 1), id);
        } catch (SQLException e) {
            throw new RuntimeException("更新组别失败", e);
        }
    }

    @Override
    public int deleteGroup(long id) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.update(conn, "DELETE FROM t_event_group WHERE id = ?", id);
        } catch (SQLException e) {
            throw new RuntimeException("删除组别失败", e);
        }
    }

    @Override
    public long countRegistrationsByGroup(long groupId) {
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.count(conn, "SELECT COUNT(*) FROM t_registration WHERE group_id = ?", groupId);
        } catch (SQLException e) {
            throw new RuntimeException("统计组别报名人数失败", e);
        }
    }
}
