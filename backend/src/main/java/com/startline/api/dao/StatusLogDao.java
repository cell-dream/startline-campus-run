package com.startline.api.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 状态变更记录 DAO：写入与业务操作共用同一个 Connection，保证状态与日志同事务。 */
public interface StatusLogDao {

    /** 在调用方事务内写入一条状态变更记录。 */
    void insert(Connection conn, String bizType, long bizId, Integer fromStatus, int toStatus,
                Long operatorId, String reason) throws SQLException;

    /** 按业务类型与业务主键查询状态变更时间线（倒序）。 */
    List<Map<String, Object>> list(String bizType, long bizId) throws SQLException;

    /** 查询某条业务链记录所属学生，用于日志查询权限校验。 */
    Map<String, Object> findOwner(String bizType, long bizId) throws SQLException;
}
