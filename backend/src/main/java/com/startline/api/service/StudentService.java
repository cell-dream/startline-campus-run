package com.startline.api.service;

import java.util.Map;

/** 学生管理业务接口（12/22 通用增删改查模块二）。 */
public interface StudentService {

    Map<String, Object> page(int page, int size, String keyword, Long collegeId, Long majorId, Integer status);

    Map<String, Object> save(Long id, Map<String, Object> body);

    Map<String, Object> changeStatus(long id, int status);
}
