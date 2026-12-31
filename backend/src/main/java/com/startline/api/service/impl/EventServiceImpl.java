package com.startline.api.service.impl;

import com.startline.api.common.ApiException;
import com.startline.api.common.BizStatus;
import com.startline.api.common.Pages;
import com.startline.api.common.Values;
import com.startline.api.dao.EventDao;
import com.startline.api.dao.StatusLogDao;
import com.startline.api.dao.impl.EventDaoImpl;
import com.startline.api.dao.impl.StatusLogDaoImpl;
import com.startline.api.service.EventService;
import com.startline.api.util.DBUtil;
import com.startline.api.util.DateTimeUtil;
import com.startline.api.util.Sql;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 赛事与组别业务实现：分页、组合查询、增删改查与后端校验。 */
public class EventServiceImpl implements EventService {

    private final EventDao eventDao = new EventDaoImpl();
    private final StatusLogDao statusLogDao = new StatusLogDaoImpl();

    @Override
    public Map<String, Object> page(int page, int size, String keyword, Integer type, Integer status, boolean publicOnly) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        if (type != null && (type < 1 || type > 4)) {
            throw ApiException.badRequest("赛事类型不合法");
        }
        if (status != null && (status < 0 || status > 3)) {
            throw ApiException.badRequest("赛事状态不合法");
        }
        Map<String, Object> result = eventDao.page(safePage, safeSize, keyword, type, status, publicOnly);
        long total = ((Number) result.get("total")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        return Pages.of(safePage, safeSize, total, list);
    }

    @Override
    public Map<String, Object> detail(long id) {
        if (id <= 0) {
            throw ApiException.badRequest("赛事 ID 不合法");
        }
        Map<String, Object> event = eventDao.findById(id);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event", event);
        data.put("groups", eventDao.listGroups(id));
        return data;
    }

    @Override
    public Map<String, Object> saveEvent(long operatorId, Map<String, Object> body) {
        String name = required(body, "name", "请输入赛事名称");
        if (name.length() > 100) {
            throw ApiException.badRequest("赛事名称不能超过 100 个字符");
        }
        Integer type = Values.intVal(body, "type");
        if (type == null || type < 1 || type > 4) {
            throw ApiException.badRequest("请选择正确的赛事类型");
        }
        String location = required(body, "location", "请输入比赛地点");
        if (location.length() > 128) {
            throw ApiException.badRequest("比赛地点不能超过 128 个字符");
        }
        String description = Values.str(body, "description");
        if (description != null && description.length() > 2000) {
            throw ApiException.badRequest("赛事说明不能超过 2000 个字符");
        }
        String cover = Values.str(body, "cover");
        if (cover != null && cover.length() > 255) {
            throw ApiException.badRequest("封面地址不能超过 255 个字符");
        }
        Timestamp signStart = DateTimeUtil.parseDateTime(body, "signStart", "报名开始时间", true);
        Timestamp signEnd = DateTimeUtil.parseDateTime(body, "signEnd", "报名截止时间", true);
        if (!signStart.before(signEnd)) {
            throw ApiException.badRequest("报名截止时间必须晚于报名开始时间");
        }
        Date eventDate = DateTimeUtil.parseDate(body, "eventDate", "比赛日期", true);
        java.time.LocalDate today = java.time.LocalDate.now();
        if (signStart.toLocalDateTime().toLocalDate().isBefore(today)) {
            throw ApiException.badRequest("报名开始日期不能早于今天");
        }
        if (signEnd.toLocalDateTime().toLocalDate().isBefore(today)) {
            throw ApiException.badRequest("报名截止日期不能早于今天");
        }
        if (eventDate.toLocalDate().isBefore(today)) {
            throw ApiException.badRequest("比赛日期不能早于今天");
        }
        if (signEnd.toLocalDateTime().toLocalDate().isAfter(eventDate.toLocalDate())) {
            throw ApiException.badRequest("报名截止时间不能晚于比赛日期");
        }
        Long id = Values.longVal(body, "id");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", name);
        data.put("type", type);
        data.put("description", description);
        data.put("location", location);
        data.put("signStart", signStart);
        data.put("signEnd", signEnd);
        data.put("eventDate", eventDate);
        data.put("cover", cover);
        data.put("createBy", operatorId);

        if (id == null) {
            Integer status = Values.intVal(body, "status");
            if (status == null) {
                status = 0;
            }
            if (status < 0 || status > 3) {
                throw ApiException.badRequest("赛事状态不合法");
            }
            data.put("status", status);
            id = eventDao.insertEvent(data);
        } else {
            if (id <= 0) {
                throw ApiException.badRequest("赛事 ID 不合法");
            }
            if (eventDao.findById(id) == null) {
                throw ApiException.notFound("赛事不存在");
            }
            eventDao.updateEvent(id, data);
        }
        return eventDao.findById(id);
    }

    @Override
    public Map<String, Object> changeStatus(long id, int status, long operatorId) {
        if (id <= 0) {
            throw ApiException.badRequest("赛事 ID 不合法");
        }
        if (status < 0 || status > 3) {
            throw ApiException.badRequest("赛事状态不合法");
        }
        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);
            Map<String, Object> row = eventDao.findForUpdate(conn, id);
            if (row == null) {
                throw ApiException.notFound("赛事不存在");
            }
            int from = Values.intVal(row, "status", -1);
            BizStatus.requireTransition(BizStatus.EVENT, from, status);
            if (status == 1 && row.get("eventDate") != null) {
                java.time.LocalDate eventDate = java.time.LocalDate.parse(
                        String.valueOf(row.get("eventDate")).substring(0, 10));
                if (eventDate.isBefore(java.time.LocalDate.now())) {
                    throw ApiException.business("比赛日期已过，不能发布赛事");
                }
                long enabledGroups = Sql.count(conn,
                        "SELECT COUNT(*) FROM t_event_group WHERE event_id = ? AND status = 1", id);
                if (enabledGroups == 0) {
                    throw ApiException.business("请先配置至少一个启用的报名组别后再发布赛事");
                }
            }
            if (eventDao.updateStatus(conn, id, from, status) == 0) {
                throw ApiException.conflict("赛事状态已变化，请刷新后重试");
            }
            statusLogDao.insert(conn, BizStatus.EVENT, id, from, status, operatorId,
                    "赛事状态由「" + BizStatus.label(BizStatus.EVENT, from) + "」变更为「"
                            + BizStatus.label(BizStatus.EVENT, status) + "」");
            conn.commit();
            return eventDao.findById(id);
        } catch (ApiException e) {
            rollback(conn);
            throw e;
        } catch (SQLException e) {
            rollback(conn);
            throw new RuntimeException("变更赛事状态失败", e);
        } catch (RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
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

    @Override
    public List<Map<String, Object>> groups(long eventId) {
        if (eventId <= 0) {
            throw ApiException.badRequest("请选择赛事");
        }
        if (eventDao.findById(eventId) == null) {
            throw ApiException.notFound("赛事不存在");
        }
        return eventDao.listGroups(eventId);
    }

    @Override
    public Map<String, Object> saveGroup(long eventId, Map<String, Object> body) {
        if (eventId <= 0) {
            throw ApiException.badRequest("请选择赛事");
        }
        if (eventDao.findById(eventId) == null) {
            throw ApiException.notFound("赛事不存在");
        }
        String name = required(body, "name", "请输入组别名称");
        if (name.length() > 64) {
            throw ApiException.badRequest("组别名称不能超过 64 个字符");
        }
        Double distanceKm = Values.doubleVal(body, "distanceKm");
        if (distanceKm == null) {
            distanceKm = 0.0;
        }
        if (distanceKm < 0 || distanceKm > 999.99) {
            throw ApiException.badRequest("距离必须在 0 ~ 999.99 公里之间");
        }
        Integer quota = Values.intVal(body, "quota");
        if (quota == null || quota < 0 || quota > 100000) {
            throw ApiException.badRequest("名额必须在 0 ~ 100000 之间");
        }
        Double fee = Values.doubleVal(body, "fee");
        if (fee == null) {
            fee = 0.0;
        }
        if (fee < 0 || fee > 999999.99) {
            throw ApiException.badRequest("报名费不能为负数");
        }
        Integer genderLimit = Values.intVal(body, "genderLimit");
        if (genderLimit == null) {
            genderLimit = 0;
        }
        if (genderLimit < 0 || genderLimit > 2) {
            throw ApiException.badRequest("性别限制不合法");
        }
        Integer status = Values.intVal(body, "status");
        if (status == null) {
            status = 1;
        }
        if (status != 0 && status != 1) {
            throw ApiException.badRequest("组别状态不合法");
        }
        Long id = Values.longVal(body, "id");
        if (id != null) {
            if (id <= 0) {
                throw ApiException.badRequest("组别 ID 不合法");
            }
            Map<String, Object> existing = eventDao.findGroupById(id);
            if (existing == null || !eventIdEquals(existing.get("eventId"), eventId)) {
                throw ApiException.notFound("组别不存在");
            }
            long signedCount = ((Number) existing.get("signedCount")).longValue();
            if (quota < signedCount) {
                throw ApiException.business("名额不能小于已报名人数 " + signedCount);
            }
        }
        if (eventDao.findGroupByName(eventId, name, id) != null) {
            throw ApiException.business("该赛事下已存在同名组别");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventId", eventId);
        data.put("name", name);
        data.put("distanceKm", distanceKm);
        data.put("quota", quota);
        data.put("fee", fee);
        data.put("genderLimit", genderLimit);
        data.put("status", status);
        if (id == null) {
            id = eventDao.insertGroup(data);
        } else {
            eventDao.updateGroup(id, data);
        }
        return eventDao.findGroupById(id);
    }

    @Override
    public void deleteGroup(long id) {
        if (id <= 0) {
            throw ApiException.badRequest("组别 ID 不合法");
        }
        if (eventDao.findGroupById(id) == null) {
            throw ApiException.notFound("组别不存在");
        }
        if (eventDao.countRegistrationsByGroup(id) > 0) {
            throw ApiException.business("该组别已有报名记录，不能删除");
        }
        eventDao.deleteGroup(id);
    }

    private static boolean eventIdEquals(Object value, long eventId) {
        if (value instanceof Number number) {
            return number.longValue() == eventId;
        }
        return value != null && String.valueOf(value).equals(String.valueOf(eventId));
    }

    private static String required(Map<String, Object> body, String key, String message) {
        String value = Values.str(body, key);
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.badRequest(message);
        }
        return value.trim();
    }
}
