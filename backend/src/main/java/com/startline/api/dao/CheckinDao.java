package com.startline.api.dao;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** 检录签到数据访问接口。 */
public interface CheckinDao {

    Map<String, Object> findRegistration(Connection conn, long eventId, String keyword, Long registrationId);

    long insertCheckin(Connection conn, long registrationId, long eventId, long operatorId);

    void activateCheckin(Connection conn, long checkinId, long operatorId);

    List<Map<String, Object>> list(long eventId, String keyword, Integer checkinStatus);
}
