package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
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

/** 数据统计接口：后台看板概览与图表数据（仅管理员）。 */
@WebServlet(urlPatterns = {"/admin/stats/overview", "/admin/stats"})
public class StatsServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
        if ("/admin/stats/overview".equals(path)) {
            ok(resp, overview(req));
            return;
        }
        ok(resp, chart(req));
    }

    private Map<String, Object> overview(HttpServletRequest req) {
        Map<String, Object> data = new LinkedHashMap<>();
        try (Connection conn = DBUtil.getConnection()) {
            data.put("activeEventCount", count(conn, "SELECT COUNT(*) FROM t_event WHERE status = 1"));
            data.put("registrationTotal", count(conn, "SELECT COUNT(*) FROM t_registration"));
            data.put("pendingRegistrationCount", count(conn, "SELECT COUNT(*) FROM t_registration WHERE status = 0"));
            data.put("checkinTotal", count(conn, "SELECT COUNT(*) FROM t_checkin WHERE status = 1"));
            data.put("resultTotal", count(conn, "SELECT COUNT(*) FROM t_result WHERE status = 1"));
            data.put("pendingRunRecordCount", safeCount(conn, "SELECT COUNT(*) FROM t_run_record WHERE status = 0"));
            data.put("pendingEligibilityCount", safeCount(conn, "SELECT COUNT(*) FROM t_fitness_eligibility WHERE status = 1"));
            data.put("studentCount", count(conn, "SELECT COUNT(*) FROM t_user WHERE role = 0"));
        } catch (SQLException e) {
            throw new RuntimeException("查询统计概览失败", e);
        }
        Object online = getServletContext().getAttribute("onlineUsers");
        data.put("onlineUsers", online instanceof Integer ? online : 0);
        return data;
    }

    private Map<String, Object> chart(HttpServletRequest req) {
        String type = param(req, "type", "registration");
        Long eventId = null;
        String rawEvent = param(req, "eventId");
        if (rawEvent != null && !rawEvent.isBlank()) {
            try {
                eventId = Long.parseLong(rawEvent.trim());
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("赛事 ID 不合法");
            }
        }
        String sql;
        List<Object> params = new ArrayList<>();
        switch (type) {
            case "registration" -> {
                sql = "SELECT e.name AS name, COUNT(r.id) AS value FROM t_event e "
                        + "LEFT JOIN t_registration r ON r.event_id = e.id "
                        + (eventId == null ? "" : "WHERE e.id = ? ") + "GROUP BY e.id, e.name ORDER BY e.id ASC";
                if (eventId != null) {
                    params.add(eventId);
                }
            }
            case "registrationStatus" -> {
                sql = "SELECT CASE r.status WHEN 0 THEN '待审核' WHEN 1 THEN '已通过' WHEN 2 THEN '已驳回' "
                        + "WHEN 3 THEN '已退赛' ELSE '其他' END AS name, COUNT(*) AS value "
                        + "FROM t_registration r "
                        + (eventId == null ? "GROUP BY r.status ORDER BY r.status ASC"
                        : "WHERE r.event_id = ? GROUP BY r.status ORDER BY r.status ASC");
                if (eventId != null) {
                    params.add(eventId);
                }
            }
            case "checkin" -> {
                sql = "SELECT e.name AS name, COUNT(c.id) AS value FROM t_event e "
                        + "LEFT JOIN t_checkin c ON c.event_id = e.id AND c.status = 1 "
                        + (eventId == null ? "" : "WHERE e.id = ? ") + "GROUP BY e.id, e.name ORDER BY e.id ASC";
                if (eventId != null) {
                    params.add(eventId);
                }
            }
            case "survey" -> sql = "SELECT s.title AS name, COUNT(a.id) AS value FROM t_survey s "
                    + "LEFT JOIN t_survey_answer a ON a.survey_id = s.id GROUP BY s.id, s.title ORDER BY s.id ASC";
            case "run" -> sql = "SELECT e.name AS name, COUNT(r.id) AS value FROM t_event e "
                    + "LEFT JOIN t_run_record r ON r.id IS NOT NULL AND e.id IS NOT NULL "
                    + "WHERE 1 = 0 GROUP BY e.id, e.name";
            case "fitness" -> sql = "SELECT e.name AS name, COUNT(r.id) AS value FROM t_event e "
                    + "LEFT JOIN t_fitness_record r ON r.id IS NOT NULL AND e.id IS NOT NULL "
                    + "WHERE 1 = 0 GROUP BY e.id, e.name";
            default -> throw ApiException.badRequest("统计类型不合法");
        }
        List<Map<String, Object>> rows;
        try (Connection conn = DBUtil.getConnection()) {
            if ("run".equals(type) || "fitness".equals(type)) {
                rows = new ArrayList<>();
            } else {
                rows = Sql.query(conn, sql, params.toArray());
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询统计数据失败", e);
        }
        List<String> categories = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            categories.add(String.valueOf(row.get("name")));
            Object value = row.get("value");
            values.add(value instanceof Number number ? number.longValue() : 0L);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", type);
        data.put("categories", categories);
        data.put("values", values);
        return data;
    }

    private static long count(Connection conn, String sql) throws SQLException {
        return Sql.count(conn, sql);
    }

    private static long safeCount(Connection conn, String sql) {
        try {
            return Sql.count(conn, sql);
        } catch (SQLException e) {
            return 0L;
        }
    }
}
