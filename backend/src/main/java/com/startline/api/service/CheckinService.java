package com.startline.api.service;

import java.util.List;
import java.util.Map;

/** 检录签到业务接口（12/24 核心业务模块二：一键签到核销）。 */
public interface CheckinService {

    Map<String, Object> checkin(long operatorId, Map<String, Object> body);

    List<Map<String, Object>> list(long eventId, String keyword, Integer status);
}
