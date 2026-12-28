package com.startline.api.dao;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** 报名与审核数据访问接口。 */
public interface RegistrationDao {

    Map<String, Object> findEvent(Connection conn, long eventId);

    Map<String, Object> findGroup(Connection conn, long groupId);

    Map<String, Object> findUser(Connection conn, long userId);

    Map<String, Object> findExisting(Connection conn, long eventId, long userId);

    boolean bibExists(Connection conn, String bibNo);

    long reserveQuota(Connection conn, long groupId, long eventId, int gender);

    void releaseQuota(Connection conn, long groupId);

    long insert(Connection conn, Map<String, Object> data);

    void resubmit(Connection conn, long id, Map<String, Object> data);

    Map<String, Object> findDetail(Connection conn, long id);

    Map<String, Object> findRecheckRow(Connection conn, long registrationId);

    Map<String, Object> findOwnForUpdate(Connection conn, long registrationId, long userId);

    int cancel(Connection conn, long registrationId);

    List<Map<String, Object>> listApprovedForRecheck(Connection conn, long eventId);

    /** 带原状态条件更新审核结果，返回影响行数；影响行数为 0 说明状态已被并发改变。 */
    int updateReview(Connection conn, long id, int expectedStatus, int status, long reviewer,
                     String rejectReason, int recheckStatus, String recheckReason);

    /** 查询该报名是否已检录签到。 */
    boolean hasCheckin(Connection conn, long registrationId);

    /** 查询该报名是否已有成绩记录。 */
    boolean hasResult(Connection conn, long registrationId);

    /** 按主键查询报名详情（不依赖事务连接）。 */
    Map<String, Object> findDetailById(long id);

    Map<String, Object> pageMy(long userId, int page, int size, Integer status, String keyword);

    Map<String, Object> pageAdmin(Long eventId, Long groupId, Integer status, String keyword, int page, int size);
}
