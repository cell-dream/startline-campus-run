package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.BizStatus;
import com.startline.api.common.Pages;
import com.startline.api.common.Values;
import com.startline.api.dao.RegistrationDao;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.dao.impl.RegistrationDaoImpl;
import com.startline.api.dao.impl.StatusLogDaoImpl;
import com.startline.api.service.RegistrationService;
import com.startline.api.util.DBUtil;
import com.startline.api.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * 报名与审核业务实现：
 * - 提交报名在事务内完成 名额条件占用 + 写报名记录 + 状态变更记录（名额不足/重复报名回滚）；
 * - 所有状态变更统一经 BizStatus 状态机判定，非法跳转直接拦截并给出明确提示；
 * - 取消、驳回、复核不通过都只释放一次名额；
 * - 审核通过后自动做资格复核，不通过自动驳回并释放名额。
 */
public class RegistrationServiceImpl implements RegistrationService {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern CLOTHES_SIZE = Pattern.compile("^[A-Za-z0-9]{1,8}$");

    private final RegistrationDao registrationDao = new RegistrationDaoImpl();
    private final StatusLogDao statusLogDao = new StatusLogDaoImpl();

    @Override
    public Map<String, Object> create(long userId, Map<String, Object> body) {
        Long eventId = positiveLong(body, "eventId", "请选择赛事");
        Long groupId = positiveLong(body, "groupId", "请选择报名组别");
        String emergencyName = required(body, "emergencyName", "请输入紧急联系人姓名");
        if (emergencyName.length() > 32) {
            throw ApiException.badRequest("紧急联系人姓名不能超过 32 个字符");
        }
        String emergencyPhone = required(body, "emergencyPhone", "请输入紧急联系人手机号");
        if (!PHONE.matcher(emergencyPhone).matches()) {
            throw ApiException.badRequest("紧急联系人手机号格式不正确");
        }
        String clothesSize = required(body, "clothesSize", "请选择服装尺码").toUpperCase();
        if (!CLOTHES_SIZE.matcher(clothesSize).matches()) {
            throw ApiException.badRequest("服装尺码不合法");
        }

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);

            Map<String, Object> event = registrationDao.findEvent(conn, eventId);
            if (event == null) {
                throw ApiException.notFound("赛事不存在");
            }
            int eventStatus = Values.intVal(event, "status", -1);
            if (eventStatus != 1) {
                throw ApiException.business("当前赛事不在报名状态");
            }
            Object eventDateValue = event.get("eventDate");
            if (eventDateValue != null) {
                String eventDateText = String.valueOf(eventDateValue).trim();
                if (eventDateText.length() >= 10) {
                    LocalDate eventDate = LocalDate.parse(eventDateText.substring(0, 10));
                    LocalDate today = LocalDate.now();
                    if (today.isAfter(eventDate)) {
                        throw ApiException.business("比赛日期已过，不能报名");
                    }
                    if (today.equals(eventDate)) {
                        throw ApiException.business("比赛日期已到，不能报名");
                    }
                }
            }
            Timestamp signStart = DateTimeUtil.timestampOf(event.get("signStart"));
            Timestamp signEnd = DateTimeUtil.timestampOf(event.get("signEnd"));
            Timestamp now = new Timestamp(System.currentTimeMillis());
            if (signStart != null && now.before(signStart)) {
                throw ApiException.business("报名尚未开始");
            }
            if (signEnd != null && now.after(signEnd)) {
                throw ApiException.business("报名已截止");
            }

            Map<String, Object> group = registrationDao.findGroup(conn, groupId);
            if (group == null || Values.longVal(group, "eventId", -1) != eventId) {
                throw ApiException.notFound("报名组别不存在或不属于该赛事");
            }
            if (Values.intVal(group, "status", 0) != 1) {
                throw ApiException.business("该组别已停用");
            }
            Map<String, Object> user = registrationDao.findUser(conn, userId);
            if (user == null || Values.intVal(user, "status", 0) != 1) {
                throw ApiException.business("账号不存在或已被禁用");
            }
            int gender = Values.intVal(user, "gender", 0);
            int genderLimit = Values.intVal(group, "genderLimit", 0);
            if (genderLimit == 1 && gender != 1) {
                throw ApiException.business("该组别仅限男生报名");
            }
            if (genderLimit == 2 && gender != 2) {
                throw ApiException.business("该组别仅限女生报名");
            }

            Map<String, Object> existing = registrationDao.findExisting(conn, eventId, userId);
            if (existing != null && Values.intVal(existing, "status", -1) != 3
                    && Values.intVal(existing, "status", -1) != 2) {
                throw ApiException.conflict("您已报名该赛事，请勿重复报名");
            }

            int reserved = (int) registrationDao.reserveQuota(conn, groupId, eventId, gender);
            if (reserved == 0) {
                throw ApiException.business("该组别名额已满");
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("eventId", eventId);
            data.put("groupId", groupId);
            data.put("userId", userId);
            data.put("emergencyName", emergencyName);
            data.put("emergencyPhone", emergencyPhone);
            data.put("clothesSize", clothesSize);
            long registrationId;
            Integer fromStatus;
            if (existing != null) {
                registrationId = Values.longVal(existing, "id", 0);
                fromStatus = Values.intVal(existing, "status", -1);
                registrationDao.resubmit(conn, registrationId, data);
            } else {
                data.put("bibNo", nextBibNo(conn, eventId));
                registrationId = registrationDao.insert(conn, data);
                fromStatus = null;
            }
            int pending = BizStatus.Registration.PENDING.value();
            BizStatus.requireTransition(BizStatus.REGISTRATION, fromStatus, pending);
            statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, fromStatus, pending, userId,
                    existing != null ? "取消或驳回后重新提交报名" : "学生提交报名");
            Map<String, Object> detail = registrationDao.findDetail(conn, registrationId);
            conn.commit();
            return detail;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            if (isDuplicateKey(e)) {
                throw ApiException.conflict("您已报名该赛事或参赛号重复，请刷新后重试");
            }
            throw new RuntimeException("提交报名失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            if (isDuplicateKey(e)) {
                throw ApiException.conflict("您已报名该赛事或参赛号重复，请刷新后重试");
            }
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public Map<String, Object> detail(long registrationId, long operatorId, int role) {
        if (registrationId <= 0) {
            throw ApiException.badRequest("报名 ID 不合法");
        }
        Map<String, Object> registration = registrationDao.findDetailById(registrationId);
        if (registration == null) {
            throw ApiException.notFound("报名记录不存在");
        }
        if (role != 1 && Values.longVal(registration, "userId", -1) != operatorId) {
            throw ApiException.forbidden("无权查看该报名详情");
        }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("registration", registration);
            result.put("logs", statusLogDao.list(BizStatus.REGISTRATION, registrationId));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("查询报名状态记录失败", e);
        }
    }

    @Override
    public Map<String, Object> my(long userId, int page, int size, Integer status, String keyword) {
        if (status != null && (status < 0 || status > 4)) {
            throw ApiException.badRequest("报名状态不合法");
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Map<String, Object> result = registrationDao.pageMy(userId, safePage, safeSize, status, keyword);
        long total = ((Number) result.get("total")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        return Pages.of(safePage, safeSize, total, list);
    }

    @Override
    public Map<String, Object> cancel(long userId, long registrationId, String reason) {
        if (registrationId <= 0) {
            throw ApiException.badRequest("报名 ID 不合法");
        }
        String cancelReason = reason == null ? "" : reason.trim();
        if (cancelReason.isEmpty()) {
            throw ApiException.badRequest("请填写取消报名原因");
        }
        if (cancelReason.length() > 200) {
            throw ApiException.badRequest("取消报名原因不能超过 200 个字符");
        }
        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> row = registrationDao.findOwnForUpdate(conn, registrationId, userId);
            if (row == null) {
                throw ApiException.notFound("报名记录不存在");
            }
            int status = Values.intVal(row, "status", -1);
            int cancelPending = BizStatus.Registration.CANCEL_PENDING.value();
            BizStatus.requireTransition(BizStatus.REGISTRATION, status, cancelPending);
            if (status == BizStatus.Registration.APPROVED.value()
                    && (registrationDao.hasCheckin(conn, registrationId)
                        || registrationDao.hasResult(conn, registrationId))) {
                throw ApiException.conflict("该报名已检录或已有成绩，不能申请取消");
            }
            int updated = registrationDao.applyCancel(conn, registrationId, userId, status, cancelReason);
            if (updated == 0) {
                throw ApiException.conflict("报名状态已变化，请刷新后重试");
            }
            statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, status, cancelPending, userId,
                    "学生申请取消报名：" + cancelReason);
            Map<String, Object> detail = registrationDao.findDetail(conn, registrationId);
            conn.commit();
            return detail;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("提交取消报名申请失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public Map<String, Object> reviewCancel(long adminId, long registrationId, Boolean pass, String remark) {
        if (registrationId <= 0) {
            throw ApiException.badRequest("报名 ID 不合法");
        }
        if (pass == null) {
            throw ApiException.badRequest("请选择取消申请审核结果");
        }
        String reviewRemark = remark == null ? "" : remark.trim();
        if (!pass && reviewRemark.isEmpty()) {
            throw ApiException.badRequest("驳回取消申请必须填写原因");
        }
        if (reviewRemark.length() > 255) {
            throw ApiException.badRequest("审核说明不能超过 255 个字符");
        }
        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> row = registrationDao.findCancelForUpdate(conn, registrationId);
            if (row == null) {
                throw ApiException.notFound("报名记录不存在");
            }
            int currentStatus = Values.intVal(row, "status", -1);
            int cancelPending = BizStatus.Registration.CANCEL_PENDING.value();
            if (currentStatus != cancelPending) {
                throw ApiException.conflict("该报名没有待审核的取消申请");
            }
            long groupId = Values.longVal(row, "groupId", 0);
            Map<String, Object> response = new LinkedHashMap<>();
            if (pass) {
                if (registrationDao.hasCheckin(conn, registrationId)
                        || registrationDao.hasResult(conn, registrationId)) {
                    throw ApiException.conflict("该报名已检录或已有成绩，不能同意取消");
                }
                int cancelled = BizStatus.Registration.CANCELLED.value();
                BizStatus.requireTransition(BizStatus.REGISTRATION, currentStatus, cancelled);
                if (registrationDao.approveCancel(conn, registrationId) == 0) {
                    throw ApiException.conflict("报名状态已变化，请刷新后重试");
                }
                registrationDao.releaseQuota(conn, groupId);
                statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, currentStatus, cancelled, adminId,
                        "管理员同意取消报名" + (reviewRemark.isEmpty() ? "" : "：" + reviewRemark));
                response.put("passed", true);
            } else {
                int prev = Values.intVal(row, "cancelPrevStatus", 0);
                int restored = prev == BizStatus.Registration.APPROVED.value()
                        ? BizStatus.Registration.APPROVED.value() : BizStatus.Registration.PENDING.value();
                BizStatus.requireTransition(BizStatus.REGISTRATION, currentStatus, restored);
                if (registrationDao.rejectCancel(conn, registrationId, restored) == 0) {
                    throw ApiException.conflict("报名状态已变化，请刷新后重试");
                }
                statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, currentStatus, restored, adminId,
                        "管理员驳回取消申请：" + reviewRemark);
                response.put("passed", false);
            }
            response.put("reason", reviewRemark.isEmpty() ? null : reviewRemark);
            response.put("registration", registrationDao.findDetail(conn, registrationId));
            conn.commit();
            return response;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("审核取消申请失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public Map<String, Object> adminPage(Long eventId, Long groupId, Integer status, String keyword, int page, int size) {
        if (eventId != null && eventId <= 0) {
            throw ApiException.badRequest("赛事 ID 不合法");
        }
        if (groupId != null && groupId <= 0) {
            throw ApiException.badRequest("组别 ID 不合法");
        }
        if (status != null && (status < 0 || status > 4)) {
            throw ApiException.badRequest("报名状态不合法");
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Map<String, Object> result = registrationDao.pageAdmin(eventId, groupId, status, keyword, safePage, safeSize);
        long total = ((Number) result.get("total")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        return Pages.of(safePage, safeSize, total, list);
    }

    @Override
    public Map<String, Object> review(long adminId, long registrationId, Boolean pass, String remark) {
        if (registrationId <= 0) {
            throw ApiException.badRequest("报名 ID 不合法");
        }
        if (pass == null) {
            throw ApiException.badRequest("请选择审核结果");
        }
        String rejectRemark = remark == null ? "" : remark.trim();
        if (!pass && rejectRemark.isEmpty()) {
            throw ApiException.badRequest("驳回必须填写原因");
        }
        if (rejectRemark.length() > 255) {
            throw ApiException.badRequest("驳回原因不能超过 255 个字符");
        }

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> row = registrationDao.findRecheckRow(conn, registrationId);
            if (row == null) {
                throw ApiException.notFound("报名记录不存在");
            }
            int currentStatus = Values.intVal(row, "status", -1);
            long groupId = Values.longVal(row, "groupId", 0);
            if (currentStatus == BizStatus.Registration.CANCEL_PENDING.value()) {
                throw ApiException.business("该报名有待审核的取消申请，请先处理取消申请");
            }
            int approved = BizStatus.Registration.APPROVED.value();
            int rejected = BizStatus.Registration.REJECTED.value();
            boolean recheckFailed = pass && recheckReason(row) != null;
            int targetStatus = !pass || recheckFailed ? rejected : approved;
            BizStatus.requireTransition(BizStatus.REGISTRATION, currentStatus, targetStatus);

            Map<String, Object> response = new LinkedHashMap<>();
            if (!pass) {
                requireAffected(registrationDao.updateReview(conn, registrationId, currentStatus, rejected,
                        adminId, rejectRemark, 0, null), "报名状态已变化，请刷新后重试");
                registrationDao.releaseQuota(conn, groupId);
                statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, currentStatus, rejected,
                        adminId, "审核驳回：" + rejectRemark);
                response.put("registration", registrationDao.findDetail(conn, registrationId));
                response.put("recheck", null);
                response.put("passed", false);
                response.put("reason", rejectRemark);
            } else {
                String reason = recheckReason(row);
                Map<String, Object> recheck = new LinkedHashMap<>();
                if (reason == null) {
                    recheck.put("passed", true);
                    recheck.put("reason", null);
                    requireAffected(registrationDao.updateReview(conn, registrationId, currentStatus, approved,
                            adminId, null, 1, null), "报名状态已变化，请刷新后重试");
                    statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, currentStatus, approved,
                            adminId, "审核通过");
                    statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, approved, approved,
                            adminId, "资格复核通过");
                    response.put("passed", true);
                    response.put("reason", null);
                } else {
                    recheck.put("passed", false);
                    recheck.put("reason", reason);
                    requireAffected(registrationDao.updateReview(conn, registrationId, currentStatus, rejected,
                            adminId, reason, 2, reason), "报名状态已变化，请刷新后重试");
                    registrationDao.releaseQuota(conn, groupId);
                    statusLogDao.insert(conn, BizStatus.REGISTRATION, registrationId, currentStatus, rejected,
                            adminId, "审核通过但资格复核不通过：" + reason);
                    response.put("passed", false);
                    response.put("reason", reason);
                }
                response.put("recheck", recheck);
                response.put("registration", registrationDao.findDetail(conn, registrationId));
            }
            conn.commit();
            return response;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("审核报名失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public Map<String, Object> recheck(long adminId, long eventId) {
        if (eventId <= 0) {
            throw ApiException.badRequest("请选择赛事");
        }
        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> event = registrationDao.findEvent(conn, eventId);
            if (event == null) {
                throw ApiException.notFound("赛事不存在");
            }
            List<Map<String, Object>> rows = registrationDao.listApprovedForRecheck(conn, eventId);
            int total = rows.size();
            int failed = 0;
            for (Map<String, Object> row : rows) {
                long id = Values.longVal(row, "id", 0);
                int currentStatus = Values.intVal(row, "status", -1);
                String reason = recheckReason(row);
                if (reason == null) {
                    requireAffected(registrationDao.updateReview(conn, id, currentStatus, 1, adminId, null, 1, null),
                            "报名状态已变化，请刷新后重试");
                    statusLogDao.insert(conn, BizStatus.REGISTRATION, id, currentStatus, 1, adminId, "资格复核通过");
                } else {
                    failed++;
                    requireAffected(registrationDao.updateReview(conn, id, currentStatus, 2, adminId, reason, 2, reason),
                            "报名状态已变化，请刷新后重试");
                    registrationDao.releaseQuota(conn, Values.longVal(row, "groupId", 0));
                    statusLogDao.insert(conn, BizStatus.REGISTRATION, id, currentStatus, 2, adminId,
                            "资格复核不通过：" + reason);
                }
            }
            conn.commit();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", total);
            result.put("passed", total - failed);
            result.put("failed", failed);
            return result;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("批量资格复核失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    /** 资格复核规则：账号正常、学院/专业有效、性别满足组别限制；返回 null 表示通过。 */
    private static String recheckReason(Map<String, Object> row) {
        if (Values.intVal(row, "userStatus", 0) != 1) {
            return "账号已被禁用";
        }
        if (row.get("collegeId") == null || row.get("collegeStatus") == null
                || Values.intVal(row, "collegeStatus", 0) != 1) {
            return "所属学院不存在或已停用";
        }
        if (row.get("majorId") == null || row.get("majorStatus") == null
                || Values.intVal(row, "majorStatus", 0) != 1) {
            return "所属专业不存在或已停用";
        }
        int genderLimit = Values.intVal(row, "genderLimit", 0);
        int gender = Values.intVal(row, "gender", 0);
        if (genderLimit == 1 && gender != 1) {
            return "性别不符合组别限制（仅限男生）";
        }
        if (genderLimit == 2 && gender != 2) {
            return "性别不符合组别限制（仅限女生）";
        }
        return null;
    }

    private String nextBibNo(Connection conn, long eventId) {
        for (int i = 0; i < 10; i++) {
            String bib = "B" + eventId + String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
            if (!registrationDao.bibExists(conn, bib)) {
                return bib;
            }
        }
        throw new IllegalStateException("生成参赛号失败，请重试");
    }

    private static void requireAffected(int affected, String message) {
        if (affected == 0) {
            throw ApiException.conflict(message);
        }
    }

    private static Long positiveLong(Map<String, Object> body, String key, String message) {
        Long value = Values.longVal(body, key);
        if (value == null || value <= 0) {
            throw ApiException.badRequest(message);
        }
        return value;
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value.trim();
    }

    private static void rollback(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // 回滚失败交给连接池回收处理
            }
        }
    }

    private static void close(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
                // 连接归还失败不覆盖业务异常
            }
        }
    }

    private static boolean isDuplicateKey(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sql) {
                if ("23000".equals(sql.getSQLState()) || sql.getErrorCode() == 1062) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
