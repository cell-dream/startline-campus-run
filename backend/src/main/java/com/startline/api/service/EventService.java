package com.startline.api.service;

import java.util.List;
import java.util.Map;

/** 赛事与组别业务接口。 */
public interface EventService {

    Map<String, Object> page(int page, int size, String keyword, Integer type, Integer status, boolean publicOnly);

    Map<String, Object> detail(long id);

    Map<String, Object> saveEvent(long operatorId, Map<String, Object> body);

    Map<String, Object> changeStatus(long id, int status, long operatorId);

    List<Map<String, Object>> groups(long eventId);

    Map<String, Object> saveGroup(long eventId, Map<String, Object> body);

    void deleteGroup(long id);
}
