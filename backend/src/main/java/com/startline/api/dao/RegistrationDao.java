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

    void updateReview(Connection conn, long id, int status, long reviewer, String rejectReason,
                      int recheckStatus, String recheckReason);

    Map<String, Object> pageMy(long userId, int page, int size, Integer status, String keyword);

    Map<String, Object> pageAdmin(Long eventId, Long groupId, Integer status, String keyword, int page, int size);
}
