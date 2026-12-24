package com.startline.api.service;

import java.util.List;
import java.util.Map;

/** 路跑成绩录入、排名与查询业务接口（12/24 核心业务模块二）。 */
public interface ResultService {

    Map<String, Object> save(long operatorId, Map<String, Object> body);

    List<Map<String, Object>> list(Long eventId, Long groupId, String keyword, boolean includePending);

    List<Map<String, Object>> my(long userId);

    String exportCsv(long eventId);
}
