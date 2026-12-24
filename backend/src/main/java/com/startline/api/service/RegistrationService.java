package com.startline.api.service;

import java.util.Map;

/** 在线报名与审核业务接口（12/23 核心业务模块一）。 */
public interface RegistrationService {

    Map<String, Object> create(long userId, Map<String, Object> body);

    Map<String, Object> my(long userId, int page, int size, Integer status, String keyword);

    Map<String, Object> cancel(long userId, long registrationId);

    Map<String, Object> adminPage(Long eventId, Long groupId, Integer status, String keyword, int page, int size);

    Map<String, Object> review(long adminId, long registrationId, Boolean pass, String remark);

    Map<String, Object> recheck(long adminId, long eventId);
}
