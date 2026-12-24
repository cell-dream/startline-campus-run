package com.startline.api.dao;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** 路跑成绩与排名数据访问接口。 */
public interface ResultDao {

    Map<String, Object> findRegistration(Connection conn, long registrationId);

    void upsert(Connection conn, Map<String, Object> data);

    List<Map<String, Object>> listFinishedForRanking(Connection conn, long eventId);

    void updateRank(Connection conn, long resultId, Integer rankOverall, Integer rankGroup);

    void clearRanks(Connection conn, long eventId);

    Map<String, Object> findByRegistration(Connection conn, long registrationId);

    List<Map<String, Object>> list(Long eventId, Long groupId, String keyword, boolean includePending);

    List<Map<String, Object>> listMy(long userId);
}
