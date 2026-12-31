package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.BizStatus;
import com.startline.api.common.Values;
import com.startline.api.dao.CheckinDao;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.dao.impl.CheckinDaoImpl;
import com.startline.api.dao.impl.StatusLogDaoImpl;
import com.startline.api.service.CheckinService;
import com.startline.api.util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 一键检录核销业务：仅审核通过、赛事已发布、组别启用的报名可签到；重复核销幂等拒绝。 */
public class CheckinServiceImpl implements CheckinService {

    private final CheckinDao checkinDao = new CheckinDaoImpl();
    private final StatusLogDao statusLogDao = new StatusLogDaoImpl();

    @Override
    public Map<String, Object> checkin(long operatorId, Map<String, Object> body) {
        Long eventId = Values.longVal(body, "eventId");
        Long registrationId = Values.longVal(body, "registrationId");
        String keyword = firstNotBlank(Values.str(body, "keyword"), Values.str(body, "bibNo"),
                Values.str(body, "code"));
        if (registrationId == null && (eventId == null || eventId <= 0)) {
            throw ApiException.badRequest("请选择赛事");
        }
        if (registrationId == null && (keyword == null || keyword.isBlank())) {
            throw ApiException.badRequest("请输入参赛号或学号");
        }
        if (registrationId != null && registrationId <= 0) {
            throw ApiException.badRequest("报名 ID 不合法");
        }

        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> row = checkinDao.findRegistration(conn, eventId == null ? 0 : eventId,
                    keyword == null ? null : keyword.trim(), registrationId);
            if (row == null) {
                throw ApiException.business("未找到该报名记录，请检查参赛号或学号");
            }
            long rowEventId = Values.longVal(row, "eventId", 0);
            if (eventId != null && eventId > 0 && rowEventId != eventId) {
                throw ApiException.business("该报名不属于当前赛事");
            }
            if (Values.longVal(row, "groupEventId", 0) != rowEventId) {
                throw ApiException.business("报名组别与赛事不匹配");
            }
            int eventStatus = Values.intVal(row, "eventStatus", -1);
            if (eventStatus != 1) {
                throw ApiException.business("当前赛事不在检录状态");
            }
            int registrationStatus = Values.intVal(row, "registrationStatus", -1);
            if (registrationStatus == 0) {
                throw ApiException.business("该报名尚未审核通过，不能签到");
            }
            if (registrationStatus == 2) {
                throw ApiException.business("该报名已驳回，不能签到");
            }
            if (registrationStatus == 3) {
                throw ApiException.business("该报名已取消，不能签到");
            }
            if (registrationStatus == 4) {
                throw ApiException.business("该报名正在申请取消，暂不能签到");
            }
            if (registrationStatus != 1) {
                throw ApiException.business("该报名未审核通过，不能签到");
            }
            if (Values.intVal(row, "groupStatus", 0) != 1) {
                throw ApiException.business("该组别已停用，不能签到");
            }
            int checkinStatus = Values.intVal(row, "checkinStatus", 0);
            int checkedIn = BizStatus.Checkin.CHECKED_IN.value();
            BizStatus.requireTransition(BizStatus.CHECKIN, checkinStatus, checkedIn);
            Long checkinId = Values.longVal(row, "checkinId");
            long targetRegistrationId = Values.longVal(row, "registrationId", 0);
            if (checkinId != null && checkinId > 0) {
                checkinDao.activateCheckin(conn, checkinId, operatorId);
            } else {
                checkinDao.insertCheckin(conn, targetRegistrationId, rowEventId, operatorId);
            }
            statusLogDao.insert(conn, BizStatus.CHECKIN, targetRegistrationId, checkinStatus, checkedIn, operatorId,
                    "裁判检录签到核销");
            Map<String, Object> updated = checkinDao.findRegistration(conn, rowEventId, null, targetRegistrationId);
            conn.commit();
            return updated;
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            if (isDuplicateKey(e)) {
                throw ApiException.business("该选手已签到，请勿重复核销");
            }
            throw new RuntimeException("签到核销失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            if (isDuplicateKey(e)) {
                throw ApiException.business("该选手已签到，请勿重复核销");
            }
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public List<Map<String, Object>> list(long eventId, String keyword, Integer status) {
        if (eventId <= 0) {
            throw ApiException.badRequest("请选择赛事");
        }
        if (status != null && status != 0 && status != 1) {
            throw ApiException.badRequest("签到状态不合法");
        }
        return checkinDao.list(eventId, keyword, status);
    }

    private static String firstNotBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private static void rollback(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // ignore
            }
        }
    }

    private static void close(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
                // ignore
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
