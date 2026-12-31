package com.startline.api.dao.impl;

import com.startline.api.common.Values;
import com.startline.api.dao.RegistrationDao;
import com.startline.api.util.DBUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 报名与审核 DAO：提交、取消、审核、复核均在 Service 事务内调用这里的 Connection 方法。 */
public class RegistrationDaoImpl implements RegistrationDao {

    private static final String DETAIL_SELECT =
            "SELECT r.id, r.event_id AS eventId, e.name AS eventName, r.group_id AS groupId, g.name AS groupName, "
                    + "r.user_id AS userId, u.username, u.real_name AS realName, u.student_no AS studentNo, u.gender, "
                    + "u.phone, u.class_name AS className, c.name AS collegeName, m.name AS majorName, "
                    + "r.bib_no AS bibNo, r.emergency_name AS emergencyName, r.emergency_phone AS emergencyPhone, "
                    + "r.clothes_size AS clothesSize, r.status, r.review_by AS reviewBy, rv.real_name AS reviewerName, "
                    + "r.review_time AS reviewTime, r.reject_reason AS rejectReason, "
                    + "r.recheck_status AS recheckStatus, r.recheck_reason AS recheckReason, "
                    + "r.cancel_reason AS cancelReason, r.cancel_apply_time AS cancelApplyTime, "
                    + "r.cancel_prev_status AS cancelPrevStatus, "
                    + "r.create_time AS createTime, r.update_time AS updateTime "
                    + "FROM t_registration r "
                    + "JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id "
                    + "JOIN t_user u ON u.id = r.user_id "
                    + "LEFT JOIN t_college c ON c.id = u.college_id "
                    + "LEFT JOIN t_major m ON m.id = u.major_id "
                    + "LEFT JOIN t_user rv ON rv.id = r.review_by ";

    private static final String MY_SELECT =
            "SELECT r.id, r.event_id AS eventId, e.name AS eventName, e.event_date AS eventDate, "
                    + "e.location, r.group_id AS groupId, g.name AS groupName, r.bib_no AS bibNo, "
                    + "r.emergency_name AS emergencyName, r.emergency_phone AS emergencyPhone, "
                    + "r.clothes_size AS clothesSize, r.status, r.review_time AS reviewTime, "
                    + "r.reject_reason AS rejectReason, r.recheck_status AS recheckStatus, "
                    + "r.recheck_reason AS recheckReason, r.cancel_reason AS cancelReason, "
                    + "r.cancel_apply_time AS cancelApplyTime, r.cancel_prev_status AS cancelPrevStatus, "
                    + "r.create_time AS createTime "
                    + "FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id ";

    private static final String ADMIN_SELECT =
            "SELECT r.id, r.event_id AS eventId, e.name AS eventName, r.group_id AS groupId, g.name AS groupName, "
                    + "r.user_id AS userId, u.username, u.real_name AS realName, u.student_no AS studentNo, "
                    + "u.gender, u.phone, u.class_name AS className, c.name AS collegeName, m.name AS majorName, "
                    + "r.bib_no AS bibNo, r.emergency_name AS emergencyName, r.emergency_phone AS emergencyPhone, "
                    + "r.clothes_size AS clothesSize, r.status, r.review_by AS reviewBy, rv.real_name AS reviewerName, "
                    + "r.review_time AS reviewTime, r.reject_reason AS rejectReason, "
                    + "r.recheck_status AS recheckStatus, r.recheck_reason AS recheckReason, "
                    + "r.cancel_reason AS cancelReason, r.cancel_apply_time AS cancelApplyTime, "
                    + "r.cancel_prev_status AS cancelPrevStatus, "
                    + "r.create_time AS createTime "
                    + "FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id JOIN t_user u ON u.id = r.user_id "
                    + "LEFT JOIN t_college c ON c.id = u.college_id LEFT JOIN t_major m ON m.id = u.major_id "
                    + "LEFT JOIN t_user rv ON rv.id = r.review_by ";

    @Override
    public Map<String, Object> findEvent(Connection conn, long eventId) {
        try {
            return Sql.one(conn, "SELECT id, name, type, status, sign_start AS signStart, sign_end AS signEnd, "
                    + "event_date AS eventDate FROM t_event WHERE id = ? LIMIT 1", eventId);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名赛事失败", e);
        }
    }

    @Override
    public Map<String, Object> findGroup(Connection conn, long groupId) {
        try {
            return Sql.one(conn, "SELECT id, event_id AS eventId, name, distance_km AS distanceKm, quota, "
                    + "signed_count AS signedCount, fee, gender_limit AS genderLimit, status "
                    + "FROM t_event_group WHERE id = ? LIMIT 1", groupId);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名组别失败", e);
        }
    }

    @Override
    public Map<String, Object> findUser(Connection conn, long userId) {
        try {
            return Sql.one(conn, "SELECT id, username, real_name AS realName, student_no AS studentNo, gender, "
                    + "college_id AS collegeId, major_id AS majorId, role, status "
                    + "FROM t_user WHERE id = ? LIMIT 1", userId);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名学生失败", e);
        }
    }

    @Override
    public Map<String, Object> findExisting(Connection conn, long eventId, long userId) {
        try {
            return Sql.one(conn, "SELECT id, event_id AS eventId, group_id AS groupId, user_id AS userId, "
                    + "bib_no AS bibNo, status FROM t_registration WHERE event_id = ? AND user_id = ? FOR UPDATE",
                    eventId, userId);
        } catch (SQLException e) {
            throw new RuntimeException("查询已有报名失败", e);
        }
    }

    @Override
    public boolean bibExists(Connection conn, String bibNo) {
        try {
            return Sql.count(conn, "SELECT COUNT(*) FROM t_registration WHERE bib_no = ?", bibNo) > 0;
        } catch (SQLException e) {
            throw new RuntimeException("校验参赛号失败", e);
        }
    }

    @Override
    public long reserveQuota(Connection conn, long groupId, long eventId, int gender) {
        String sql = "UPDATE t_event_group SET signed_count = signed_count + 1 "
                + "WHERE id = ? AND event_id = ? AND status = 1 AND signed_count < quota "
                + "AND (gender_limit = 0 OR gender_limit = ?)";
        try {
            return Sql.update(conn, sql, groupId, eventId, gender);
        } catch (SQLException e) {
            throw new RuntimeException("占用组别名额失败", e);
        }
    }

    @Override
    public void releaseQuota(Connection conn, long groupId) {
        try {
            Sql.update(conn, "UPDATE t_event_group SET signed_count = GREATEST(signed_count - 1, 0) WHERE id = ?", groupId);
        } catch (SQLException e) {
            throw new RuntimeException("释放组别名额失败", e);
        }
    }

    @Override
    public long insert(Connection conn, Map<String, Object> data) {
        String sql = "INSERT INTO t_registration (event_id, group_id, user_id, bib_no, emergency_name, emergency_phone, "
                + "clothes_size, status, recheck_status) VALUES (?, ?, ?, ?, ?, ?, ?, 0, 0)";
        try {
            return Sql.insert(conn, sql, Values.longVal(data, "eventId"), Values.longVal(data, "groupId"),
                    Values.longVal(data, "userId"), Values.str(data, "bibNo"), Values.str(data, "emergencyName"),
                    Values.str(data, "emergencyPhone"), Values.str(data, "clothesSize"));
        } catch (SQLException e) {
            throw new RuntimeException("提交报名失败", e);
        }
    }

    @Override
    public void resubmit(Connection conn, long id, Map<String, Object> data) {
        String sql = "UPDATE t_registration SET group_id = ?, emergency_name = ?, emergency_phone = ?, clothes_size = ?, "
                + "status = 0, review_by = NULL, review_time = NULL, reject_reason = NULL, "
                + "recheck_status = 0, recheck_reason = NULL, cancel_reason = NULL, cancel_apply_time = NULL, "
                + "cancel_prev_status = NULL, create_time = NOW() WHERE id = ? AND status IN (2, 3)";
        try {
            int updated = Sql.update(conn, sql, Values.longVal(data, "groupId"), Values.str(data, "emergencyName"),
                    Values.str(data, "emergencyPhone"), Values.str(data, "clothesSize"), id);
            if (updated == 0) {
                throw new IllegalStateException("报名状态已变化，请刷新后重试");
            }
        } catch (SQLException e) {
            throw new RuntimeException("重新提交报名失败", e);
        }
    }

    @Override
    public Map<String, Object> findDetail(Connection conn, long id) {
        try {
            return Sql.one(conn, DETAIL_SELECT + " WHERE r.id = ? LIMIT 1", id);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名详情失败", e);
        }
    }

    @Override
    public Map<String, Object> findRecheckRow(Connection conn, long registrationId) {
        String sql = "SELECT r.id, r.event_id AS eventId, r.group_id AS groupId, r.user_id AS userId, r.status, "
                + "u.gender, u.status AS userStatus, u.college_id AS collegeId, u.major_id AS majorId, "
                + "c.status AS collegeStatus, m.status AS majorStatus, g.gender_limit AS genderLimit, "
                + "g.quota, g.signed_count AS signedCount, r.bib_no AS bibNo "
                + "FROM t_registration r JOIN t_user u ON u.id = r.user_id "
                + "JOIN t_event_group g ON g.id = r.group_id "
                + "LEFT JOIN t_college c ON c.id = u.college_id LEFT JOIN t_major m ON m.id = u.major_id "
                + "WHERE r.id = ? FOR UPDATE";
        try {
            return Sql.one(conn, sql, registrationId);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名复核信息失败", e);
        }
    }

    @Override
    public Map<String, Object> findOwnForUpdate(Connection conn, long registrationId, long userId) {
        try {
            return Sql.one(conn, "SELECT id, event_id AS eventId, group_id AS groupId, user_id AS userId, bib_no AS bibNo, "
                    + "status FROM t_registration WHERE id = ? AND user_id = ? FOR UPDATE", registrationId, userId);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名记录失败", e);
        }
    }

    @Override
    public Map<String, Object> findCancelForUpdate(Connection conn, long registrationId) {
        try {
            return Sql.one(conn, "SELECT id, event_id AS eventId, group_id AS groupId, user_id AS userId, "
                    + "bib_no AS bibNo, status, cancel_prev_status AS cancelPrevStatus, cancel_reason AS cancelReason "
                    + "FROM t_registration WHERE id = ? FOR UPDATE", registrationId);
        } catch (SQLException e) {
            throw new RuntimeException("查询取消申请记录失败", e);
        }
    }

    @Override
    public int applyCancel(Connection conn, long id, long userId, int expectedStatus, String reason) {
        try {
            return Sql.update(conn, "UPDATE t_registration SET status = 4, cancel_reason = ?, "
                            + "cancel_apply_time = NOW(), cancel_prev_status = ? "
                            + "WHERE id = ? AND user_id = ? AND status = ?",
                    reason, expectedStatus, id, userId, expectedStatus);
        } catch (SQLException e) {
            throw new RuntimeException("提交取消报名申请失败", e);
        }
    }

    @Override
    public int approveCancel(Connection conn, long id) {
        try {
            return Sql.update(conn, "UPDATE t_registration SET status = 3 WHERE id = ? AND status = 4", id);
        } catch (SQLException e) {
            throw new RuntimeException("同意取消报名失败", e);
        }
    }

    @Override
    public int rejectCancel(Connection conn, long id, int restoredStatus) {
        try {
            return Sql.update(conn, "UPDATE t_registration SET status = ? WHERE id = ? AND status = 4",
                    restoredStatus, id);
        } catch (SQLException e) {
            throw new RuntimeException("驳回取消报名失败", e);
        }
    }

    @Override
    public List<Map<String, Object>> listApprovedForRecheck(Connection conn, long eventId) {
        String sql = "SELECT r.id, r.event_id AS eventId, r.group_id AS groupId, r.user_id AS userId, r.status, "
                + "u.gender, u.status AS userStatus, u.college_id AS collegeId, u.major_id AS majorId, "
                + "c.status AS collegeStatus, m.status AS majorStatus, g.gender_limit AS genderLimit, "
                + "g.quota, g.signed_count AS signedCount, r.bib_no AS bibNo "
                + "FROM t_registration r JOIN t_user u ON u.id = r.user_id "
                + "JOIN t_event_group g ON g.id = r.group_id "
                + "LEFT JOIN t_college c ON c.id = u.college_id LEFT JOIN t_major m ON m.id = u.major_id "
                + "WHERE r.event_id = ? AND r.status = 1 ORDER BY r.id ASC FOR UPDATE";
        try {
            return Sql.query(conn, sql, eventId);
        } catch (SQLException e) {
            throw new RuntimeException("查询赛事已通过报名失败", e);
        }
    }

    @Override
    public int updateReview(Connection conn, long id, int expectedStatus, int status, long reviewer,
                            String rejectReason, int recheckStatus, String recheckReason) {
        String sql = "UPDATE t_registration SET status = ?, review_by = ?, review_time = NOW(), reject_reason = ?, "
                + "recheck_status = ?, recheck_reason = ? WHERE id = ? AND status = ?";
        try {
            return Sql.update(conn, sql, status, reviewer, rejectReason, recheckStatus, recheckReason,
                    id, expectedStatus);
        } catch (SQLException e) {
            throw new RuntimeException("更新报名审核结果失败", e);
        }
    }

    @Override
    public boolean hasCheckin(Connection conn, long registrationId) {
        try {
            return Sql.count(conn, "SELECT COUNT(*) FROM t_checkin WHERE registration_id = ? AND status = 1",
                    registrationId) > 0;
        } catch (SQLException e) {
            throw new RuntimeException("查询检录状态失败", e);
        }
    }

    @Override
    public boolean hasResult(Connection conn, long registrationId) {
        try {
            return Sql.count(conn, "SELECT COUNT(*) FROM t_result WHERE registration_id = ?",
                    registrationId) > 0;
        } catch (SQLException e) {
            throw new RuntimeException("查询成绩记录失败", e);
        }
    }

    @Override
    public Map<String, Object> findDetailById(long id) {
        try (Connection conn = DBUtil.getConnection()) {
            return findDetail(conn, id);
        } catch (SQLException e) {
            throw new RuntimeException("查询报名详情失败", e);
        }
    }

    @Override
    public Map<String, Object> pageMy(long userId, int page, int size, Integer status, String keyword) {
        StringBuilder where = new StringBuilder(" WHERE r.user_id = ? ");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (status != null) {
            where.append(" AND r.status = ? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (e.name LIKE ? OR r.bib_no LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int offset = (safePage - 1) * safeSize;
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id " + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(safeSize);
            listParams.add(offset);
            List<Map<String, Object>> list = Sql.query(conn, MY_SELECT + where
                    + " ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?", listParams.toArray());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", total);
            result.put("list", list);
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("查询我的报名失败", e);
        }
    }

    @Override
    public Map<String, Object> pageAdmin(Long eventId, Long groupId, Integer status, String keyword, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (eventId != null) {
            where.append(" AND r.event_id = ? ");
            params.add(eventId);
        }
        if (groupId != null) {
            where.append(" AND r.group_id = ? ");
            params.add(groupId);
        }
        if (status != null) {
            where.append(" AND r.status = ? ");
            params.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (u.real_name LIKE ? OR u.student_no LIKE ? OR r.bib_no LIKE ? OR u.username LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
            params.add(like);
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int offset = (safePage - 1) * safeSize;
        try (Connection conn = DBUtil.getConnection()) {
            long total = Sql.count(conn, "SELECT COUNT(*) FROM t_registration r JOIN t_event e ON e.id = r.event_id "
                    + "JOIN t_event_group g ON g.id = r.group_id JOIN t_user u ON u.id = r.user_id " + where, params.toArray());
            List<Object> listParams = new ArrayList<>(params);
            listParams.add(safeSize);
            listParams.add(offset);
            List<Map<String, Object>> list = Sql.query(conn, ADMIN_SELECT + where
                    + " ORDER BY r.create_time DESC, r.id DESC LIMIT ? OFFSET ?", listParams.toArray());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", total);
            result.put("list", list);
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("查询报名审核列表失败", e);
        }
    }
}
