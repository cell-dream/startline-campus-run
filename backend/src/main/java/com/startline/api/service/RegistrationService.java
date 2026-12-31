package com.startline.api.service;

import java.util.Map;

/** 在线报名与审核业务接口（12/23 核心业务模块一，12/28 补齐状态机与状态留痕）。 */
public interface RegistrationService {

    Map<String, Object> create(long userId, Map<String, Object> body);

    /** 报名详情＋状态变更时间线，供列表、详情、数据库三方一致核对。 */
    Map<String, Object> detail(long registrationId, long operatorId, int role);

    Map<String, Object> my(long userId, int page, int size, Integer status, String keyword);

    Map<String, Object> cancel(long userId, long registrationId, String reason);

    Map<String, Object> reviewCancel(long adminId, long registrationId, Boolean pass, String remark);

    Map<String, Object> adminPage(Long eventId, Long groupId, Integer status, String keyword, int page, int size);

    Map<String, Object> review(long adminId, long registrationId, Boolean pass, String remark);

    Map<String, Object> recheck(long adminId, long eventId);
}
