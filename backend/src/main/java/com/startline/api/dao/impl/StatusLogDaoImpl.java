package com.startline.api.dao.impl;

import com.startline.api.common.BizStatus;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 状态变更记录 DAO 实现：日志与业务状态在同一事务内提交或回滚。 */
public class StatusLogDaoImpl implements StatusLogDao {

    private static final String SELECT =
            "SELECT l.id, l.biz_type AS bizType, l.biz_id AS bizId, l.from_status AS fromStatus, "
                    + "l.to_status AS toStatus, l.operator_id AS operatorId, u.real_name AS operatorName, "
                    + "u.username AS operatorUsername, l.reason, l.operate_time AS operateTime "
                    + "FROM t_status_log l LEFT JOIN t_user u ON u.id = l.operator_id ";

    @Override
    public void insert(Connection conn, String bizType, long bizId, Integer fromStatus, int toStatus,
                       Long operatorId, String reason) throws SQLException {
        String sql = "INSERT INTO t_status_log (biz_type, biz_id, from_status, to_status, operator_id, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        String safeReason = reason == null ? null : reason.trim();
        if (safeReason != null && safeReason.length() > 255) {
            safeReason = safeReason.substring(0, 255);
        }
        Sql.update(conn, sql, bizType, bizId, fromStatus, toStatus, operatorId, safeReason);
    }

    @Override
    public List<Map<String, Object>> list(String bizType, long bizId) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            List<Map<String, Object>> rows = new ArrayList<>(Sql.query(conn,
                    SELECT + "WHERE l.biz_type = ? AND l.biz_id = ? ORDER BY l.operate_time DESC, l.id DESC",
                    bizType, bizId));
            for (Map<String, Object> row : rows) {
                Object from = row.get("fromStatus");
                Object to = row.get("toStatus");
                row.put("fromLabel", BizStatus.label(bizType, from instanceof Number n ? n.intValue() : null));
                row.put("toLabel", BizStatus.label(bizType, to instanceof Number n ? n.intValue() : null));
                row.put("bizLabel", BizStatus.bizName(bizType));
            }
            return rows;
        }
    }

    @Override
    public Map<String, Object> findOwner(String bizType, long bizId) throws SQLException {
        String sql = switch (bizType) {
            case BizStatus.REGISTRATION ->
                    "SELECT id, user_id AS userId FROM t_registration WHERE id = ? LIMIT 1";
            case BizStatus.CHECKIN ->
                    "SELECT c.registration_id AS id, r.user_id AS userId FROM t_checkin c "
                            + "JOIN t_registration r ON r.id = c.registration_id WHERE c.registration_id = ? LIMIT 1";
            case BizStatus.RESULT ->
                    "SELECT s.registration_id AS id, r.user_id AS userId FROM t_result s "
                            + "JOIN t_registration r ON r.id = s.registration_id WHERE s.registration_id = ? LIMIT 1";
            default -> null;
        };
        if (sql == null) {
            return null;
        }
        try (Connection conn = DBUtil.getConnection()) {
            return Sql.one(conn, sql, bizId);
        }
    }
}
