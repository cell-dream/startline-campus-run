package com.startline.api.dao;

import java.util.Map;

/** 学生管理数据访问接口。 */
public interface StudentDao {

    Map<String, Object> page(int page, int size, String keyword, Long collegeId, Long majorId, Integer status);

    Map<String, Object> findById(long id);

    boolean existsUsername(String username, Long excludeId);

    boolean existsStudentNo(String studentNo, Long excludeId);

    long insert(Map<String, Object> data);

    void update(long id, Map<String, Object> data);

    int updateStatus(long id, int status);
}
