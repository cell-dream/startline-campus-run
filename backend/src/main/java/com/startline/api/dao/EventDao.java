package com.startline.api.dao;

import java.util.List;
import java.util.Map;

/** 赛事与组别数据访问接口。 */
public interface EventDao {

    Map<String, Object> page(int page, int size, String keyword, Integer type, Integer status, boolean publicOnly);

    Map<String, Object> findById(long id);

    List<Map<String, Object>> listGroups(long eventId);

    Map<String, Object> findGroupById(long id);

    Map<String, Object> findGroupByName(long eventId, String name, Long excludeId);

    long insertEvent(Map<String, Object> data);

    void updateEvent(long id, Map<String, Object> data);

    int updateEventStatus(long id, int status);

    long insertGroup(Map<String, Object> data);

    void updateGroup(long id, Map<String, Object> data);

    int deleteGroup(long id);

    long countRegistrationsByGroup(long groupId);
}
