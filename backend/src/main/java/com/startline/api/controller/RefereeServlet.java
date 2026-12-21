package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.store.ApiStore;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 裁判接口：检录签到、路跑成绩录入与运动会成绩录入。 */
@WebServlet(urlPatterns = {"/referee/checkin", "/referee/checkins", "/referee/results",
        "/referee/meet/results"})
public class RefereeServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/referee/checkin" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, checkin(req));
            }
            case "/referee/checkins" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, checkins(req));
            }
            case "/referee/results" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveRoadResult(req));
            }
            case "/referee/meet/results" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveMeetResult(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> checkin(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        String keyword = Values.str(body, "keyword", "");
        if (eventId == null) {
            throw ApiException.badRequest("请选择赛事");
        }
        if (keyword.isEmpty()) {
            throw ApiException.badRequest("请输入参赛号或学号");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> registration = findRegistration(store, eventId, keyword);
        if (registration == null) {
            throw ApiException.business("未找到该选手的报名记录");
        }
        if (Values.intVal(registration, "status", 0) != 1) {
            throw ApiException.business("该选手报名尚未审核通过，无法签到");
        }
        long regId = Values.longVal(registration, "id", 0);
        Map<String, Object> existing = null;
        for (Map<String, Object> item : store.all("checkins")) {
            if (eventId.equals(Values.longVal(item, "eventId"))
                    && Values.longVal(item, "registrationId", -1) == regId) {
                existing = item;
                break;
            }
        }
        if (existing != null && Values.intVal(existing, "status", 0) == 1) {
            throw ApiException.business("该选手已完成签到，请勿重复核销");
        }
        Map<String, Object> row = existing == null ? new LinkedHashMap<>() : existing;
        if (existing == null) {
            row.put("registrationId", regId);
            row.put("eventId", eventId);
            row.put("createTime", ApiStore.now());
        }
        row.put("operatorId", uid(req));
        row.put("checkinTime", ApiStore.now());
        row.put("status", 1);
        Map<String, Object> saved = existing == null ? store.add("checkins", row) : row;
        store.persist();
        return checkinView(store, saved, registration);
    }

    private Map<String, Object> checkins(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        Long eventId = Values.longVal(queryParams(req), "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择赛事");
        }
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> registration : store.all("registrations")) {
            if (!eventId.equals(Values.longVal(registration, "eventId"))
                    || Values.intVal(registration, "status", 0) != 1) {
                continue;
            }
            Map<String, Object> user = store.find("users", registration.get("userId"));
            String studentNo = Values.str(user, "studentNo");
            String realName = Values.str(user, "realName");
            String bibNo = Values.str(registration, "bibNo");
            if (!ApiUtil.matchesKeyword(keyword, studentNo, realName, bibNo)) {
                continue;
            }
            Map<String, Object> checkin = findCheckin(store, eventId, Values.longVal(registration, "id", 0));
            Map<String, Object> row = new LinkedHashMap<>();
            long regId = Values.longVal(registration, "id", 0);
            row.put("id", checkin == null ? regId : Values.longVal(checkin, "id", regId));
            row.put("checkinId", checkin == null ? null : checkin.get("id"));
            row.put("registrationId", regId);
            row.put("eventId", eventId);
            row.put("studentNo", studentNo);
            row.put("realName", realName);
            row.put("groupName", groupName(store, registration));
            row.put("bibNo", bibNo);
            row.put("registrationStatus", Values.intVal(registration, "status", 0));
            int checkinStatus = checkin == null ? 0 : Values.intVal(checkin, "status", 0);
            row.put("status", checkinStatus);
            row.put("checkinStatus", checkinStatus);
            row.put("checkinTime", checkin == null ? null : checkin.get("checkinTime"));
            rows.add(row);
        }
        rows.sort(Comparator.comparingLong(row -> Values.longVal(row, "registrationId", 0)));
        return listOf(rows);
    }

    private Map<String, Object> saveRoadResult(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long registrationId = Values.longVal(body, "registrationId");
        if (registrationId == null) {
            throw ApiException.badRequest("缺少报名记录 ID");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> registration = store.find("registrations", registrationId);
        if (registration == null) {
            throw ApiException.notFound("报名记录不存在");
        }
        if (Values.intVal(registration, "status", 0) != 1) {
            throw ApiException.business("该选手报名尚未审核通过，无法录入成绩");
        }
        int status = Values.intVal(body, "status", 1);
        if (status < 0 || status > 2) {
            throw ApiException.badRequest("成绩状态不合法");
        }
        Double gun = Values.doubleVal(body, "gunTime");
        Double chip = Values.doubleVal(body, "chipTime");
        if (status == 1 && (chip == null || chip <= 0)) {
            throw ApiException.badRequest("完赛成绩必须填写有效的芯片成绩");
        }
        if (chip != null && chip < 0 || gun != null && gun < 0) {
            throw ApiException.badRequest("成绩时间不能为负数");
        }
        long eventId = Values.longVal(registration, "eventId", 0);
        Map<String, Object> result = null;
        for (Map<String, Object> item : store.all("results")) {
            if (Values.longVal(item, "registrationId", -1) == registrationId) {
                result = item;
                break;
            }
        }
        Map<String, Object> row = result == null ? new LinkedHashMap<>() : result;
        if (result == null) {
            row.put("registrationId", registrationId);
            row.put("eventId", eventId);
            row.put("createTime", ApiStore.now());
        }
        row.put("gunTime", gun == null ? null : Math.round(gun));
        row.put("chipTime", chip == null ? null : Math.round(chip));
        row.put("status", status);
        row.put("operatorId", uid(req));
        row.put("published", 1);
        row.put("updateTime", ApiStore.now());
        if (status == 1 && chip != null) {
            double distanceKm = distanceKm(store, registration);
            row.put("paceSeconds", distanceKm > 0 ? Math.round(chip / distanceKm) : null);
        } else {
            row.put("paceSeconds", null);
        }
        Map<String, Object> saved = result == null ? store.add("results", row) : row;
        recalculateRoadRanks(store, eventId);
        store.persist();
        return ResultServlet.resultView(store, saved, registration);
    }

    private void recalculateRoadRanks(ApiStore store, long eventId) {
        List<Map<String, Object>> finished = new ArrayList<>();
        for (Map<String, Object> result : store.all("results")) {
            if (Values.longVal(result, "eventId", -1) == eventId && Values.intVal(result, "status", 0) == 1
                    && Values.doubleVal(result, "chipTime") != null) {
                finished.add(result);
                result.put("rankOverall", null);
                result.put("rankGroup", null);
            }
        }
        finished.sort(Comparator.comparingDouble(item -> Values.doubleVal(item, "chipTime", 0)));
        int overall = 1;
        Map<Long, Integer> groupRanks = new LinkedHashMap<>();
        for (Map<String, Object> result : finished) {
            result.put("rankOverall", overall++);
            Map<String, Object> registration = store.find("registrations", result.get("registrationId"));
            long groupId = registration == null ? 0 : Values.longVal(registration, "groupId", 0);
            int rank = groupRanks.merge(groupId, 1, Integer::sum);
            result.put("rankGroup", rank);
        }
    }

    private Map<String, Object> saveMeetResult(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long arrangementId = Values.longVal(body, "arrangementId");
        if (arrangementId == null) {
            throw ApiException.badRequest("缺少赛程安排 ID");
        }
        Double raw = ApiUtil.number(body.get("rawScore"));
        if (raw == null) {
            throw ApiException.badRequest("原始成绩格式不正确");
        }
        int status = Values.intVal(body, "status", 1);
        if (status < 0 || status > 2) {
            throw ApiException.badRequest("成绩状态不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> schedule = store.find("schedules", arrangementId);
        if (schedule == null) {
            throw ApiException.notFound("赛程安排不存在");
        }
        Map<String, Object> item = store.find("meetItems", schedule.get("itemId"));
        if (item == null) {
            throw ApiException.notFound("比赛项目不存在");
        }
        int itemType = Values.intVal(item, "type", 0);
        String unit = Values.str(body, "unit", "auto");
        double converted;
        String scoreText;
        if (itemType == 0) {
            converted = raw;
            scoreText = ApiUtil.raceText(converted);
        } else {
            if ("cm".equalsIgnoreCase(unit)) {
                converted = ApiUtil.round(raw / 100.0, 2);
            } else {
                converted = ApiUtil.round(raw, 2);
            }
            scoreText = String.format("%.2f米", converted);
        }
        schedule.put("rawScore", ApiUtil.round(raw, 2));
        schedule.put("convertedScore", converted);
        schedule.put("score", converted);
        schedule.put("scoreText", scoreText);
        schedule.put("resultStatus", status);
        schedule.put("hasResult", true);
        schedule.put("recordBroken", 0);
        schedule.put("operatorId", uid(req));
        schedule.put("resultTime", ApiStore.now());
        schedule.put("remark", status == 0 ? "未完赛" : status == 2 ? "弃赛" : "");
        Integer rank = recalculateMeetRanks(store, schedule, itemType);
        store.persist();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("arrangementId", arrangementId);
        data.put("converted", converted);
        data.put("scoreText", scoreText);
        data.put("rank", rank);
        data.put("recordBroken", schedule.get("recordBroken"));
        data.put("status", status);
        return data;
    }

    private Integer recalculateMeetRanks(ApiStore store, Map<String, Object> target, int itemType) {
        long eventId = Values.longVal(target, "eventId", 0);
        long itemId = Values.longVal(target, "itemId", 0);
        int round = Values.intVal(target, "round", 0);
        List<Map<String, Object>> group = new ArrayList<>();
        for (Map<String, Object> row : store.all("schedules")) {
            if (Values.longVal(row, "eventId", -1) == eventId && Values.longVal(row, "itemId", -1) == itemId
                    && Values.intVal(row, "round", 0) == round) {
                row.put("rank", null);
                if (Values.intVal(row, "resultStatus", 0) == 1 && row.get("convertedScore") != null) {
                    group.add(row);
                }
            }
        }
        Comparator<Map<String, Object>> comparator = Comparator.comparingDouble(
                row -> Values.doubleVal(row, "convertedScore", 0));
        if (itemType == 1) {
            comparator = comparator.reversed();
        }
        group.sort(comparator);
        int index = 1;
        Integer targetRank = null;
        for (Map<String, Object> row : group) {
            row.put("rank", index);
            if (row == target) {
                targetRank = index;
            }
            index++;
        }
        return targetRank;
    }

    private Map<String, Object> findRegistration(ApiStore store, long eventId, String keyword) {
        for (Map<String, Object> registration : store.all("registrations")) {
            if (Values.longVal(registration, "eventId", -1) != eventId) {
                continue;
            }
            if (keyword.equals(Values.str(registration, "bibNo"))) {
                return registration;
            }
            Map<String, Object> user = store.find("users", registration.get("userId"));
            if (user != null && keyword.equals(Values.str(user, "studentNo"))) {
                return registration;
            }
        }
        return null;
    }

    private Map<String, Object> findCheckin(ApiStore store, long eventId, long registrationId) {
        for (Map<String, Object> item : store.all("checkins")) {
            if (Values.longVal(item, "eventId", -1) == eventId
                    && Values.longVal(item, "registrationId", -1) == registrationId) {
                return item;
            }
        }
        return null;
    }

    private Map<String, Object> checkinView(ApiStore store, Map<String, Object> checkin,
            Map<String, Object> registration) {
        Map<String, Object> user = store.find("users", registration.get("userId"));
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", checkin.get("id"));
        view.put("checkinId", checkin.get("id"));
        view.put("registrationId", registration.get("id"));
        view.put("eventId", registration.get("eventId"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("groupName", groupName(store, registration));
        view.put("bibNo", registration.get("bibNo"));
        view.put("registrationStatus", Values.intVal(registration, "status", 0));
        view.put("status", Values.intVal(checkin, "status", 1));
        view.put("checkinStatus", Values.intVal(checkin, "status", 1));
        view.put("checkinTime", checkin.get("checkinTime"));
        return view;
    }

    private String groupName(ApiStore store, Map<String, Object> registration) {
        Map<String, Object> group = store.find("groups", registration.get("groupId"));
        return group == null ? null : Values.str(group, "name");
    }

    private double distanceKm(ApiStore store, Map<String, Object> registration) {
        Map<String, Object> group = store.find("groups", registration.get("groupId"));
        if (group == null) {
            return 0;
        }
        Double distance = Values.doubleVal(group, "distanceKm");
        return distance == null ? 0 : distance;
    }
}
