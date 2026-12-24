package com.startline.api.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC 小工具：统一使用 PreparedStatement、把结果集转成前端可直接序列化的 Map。
 * 所有 SQL 参数必须通过 params 传入，禁止拼接用户输入。
 */
public final class Sql {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Sql() {
    }

    public static List<Map<String, Object>> query(Connection conn, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int count = meta.getColumnCount();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= count; i++) {
                        Object value = rs.getObject(i);
                        if (value instanceof Timestamp ts) {
                            value = ts.toLocalDateTime().format(DATE_TIME);
                        } else if (value instanceof LocalDateTime ldt) {
                            value = ldt.format(DATE_TIME);
                        } else if (value instanceof java.sql.Date date) {
                            value = date.toLocalDate().toString();
                        } else if (value instanceof LocalDate date) {
                            value = date.toString();
                        } else if (value != null && (meta.getColumnType(i) == Types.DATE
                                || meta.getColumnType(i) == Types.TIMESTAMP
                                || meta.getColumnType(i) == Types.TIME)) {
                            String text = rs.getString(i);
                            value = text == null ? null : text.replace('T', ' ');
                        }
                        row.put(meta.getColumnLabel(i), value);
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    public static Map<String, Object> one(Connection conn, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> rows = query(conn, sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static long count(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    public static int update(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    public static long insert(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new SQLException("未获取到新记录主键");
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            int index = i + 1;
            if (value == null) {
                ps.setObject(index, null);
            } else if (value instanceof Timestamp ts) {
                ps.setTimestamp(index, ts);
            } else if (value instanceof LocalDateTime ldt) {
                ps.setTimestamp(index, Timestamp.valueOf(ldt));
            } else if (value instanceof LocalDate date) {
                ps.setDate(index, java.sql.Date.valueOf(date));
            } else if (value instanceof Boolean b) {
                ps.setInt(index, b ? 1 : 0);
            } else {
                ps.setObject(index, value);
            }
        }
    }
}
