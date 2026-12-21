package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.UploadUtil;
import com.startline.api.common.Values;
import com.startline.api.store.ApiStore;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 运动会接口：项目、赛程编排、秩序册、晋级、成绩公示、单位换算与反馈。 */
@WebServlet(urlPatterns = {"/admin/meet/items", "/admin/meet/items/save", "/admin/meet/items/delete",
        "/admin/meet/schedule", "/admin/meet/schedule/generate", "/admin/meet/schedule/save",
        "/admin/meet/orderbook", "/meet/units/convert", "/admin/meet/advancements",
        "/admin/meet/advancements/generate", "/admin/meet/advancements/import", "/meet/results",
        "/meet/results/awards", "/meet/results/my", "/meet/feedback", "/admin/meet/feedback/*"})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class MeetServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.matches("/admin/meet/feedback/\\d+/reply")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, replyFeedback(req, path));
            return;
        }
        switch (path) {
            case "/admin/meet/items" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listItems(req));
            }
            case "/admin/meet/items/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveItem(req));
            }
            case "/admin/meet/items/delete" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, deleteItem(req));
            }
            case "/admin/meet/schedule" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listSchedule(req));
            }
            case "/admin/meet/schedule/generate" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, generateSchedule(req));
            }
            case "/admin/meet/schedule/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveSchedule(req));
            }
            case "/admin/meet/orderbook" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, orderbook(req));
            }
            case "/meet/units/convert" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, convertUnits(req));
            }
            case "/admin/meet/advancements" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listAdvancements(req));
            }
            case "/admin/meet/advancements/generate" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, generateAdvancements(req));
            }
            case "/admin/meet/advancements/import" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, importAdvancements(req));
            }
            case "/meet/results" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listMeetResults(req, false));
            }
            case "/meet/results/awards" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listMeetResults(req, true));
            }
            case "/meet/results/my" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, myMeetResults(req));
            }
            case "/meet/feedback" -> {
                if ("GET".equals(method)) {
                    ok(resp, listFeedback(req));
                } else if ("POST".equals(method)) {
                    ok(resp, createFeedback(req));
                } else {
                    throw ApiException.badRequest("不支持的请求方法");
                }
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listItems(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String eventId = param(req, "eventId");
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("meetItems"), row ->
                ApiUtil.equalsValue(eventId, row.get("eventId"))
                        && ApiUtil.matchesKeyword(keyword, row.get("name"), row.get("distanceOrSpec")));
        ApiUtil.sortByIdAsc(rows);
        for (Map<String, Object> row : rows) {
            Map<String, Object> event = store.find("events", row.get("eventId"));
            row.put("eventName", event == null ? null : event.get("name"));
        }
        return listOf(rows);
    }

    private Map<String, Object> saveItem(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择运动会");
        }
        String name = Values.str(body, "name", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入项目名称");
        }
        int type = Values.intVal(body, "type", 0);
        if (type != 0 && type != 1) {
            throw ApiException.badRequest("项目类型不合法");
        }
        int topN = Values.intVal(body, "topN", 2);
        if (topN < 1 || topN > 20) {
            throw ApiException.badRequest("晋级名额范围为 1-20");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> event = store.find("events", eventId);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        Long id = Values.longVal(body, "id");
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            if (store.find("meetItems", id) == null) {
                throw ApiException.notFound("比赛项目不存在");
            }
            row.put("id", id);
            row.put("createTime", store.find("meetItems", id).get("createTime"));
        } else {
            row.put("createTime", ApiStore.now());
        }
        row.put("eventId", eventId);
        row.put("name", name.trim());
        row.put("type", type);
        row.put("distanceOrSpec", Values.str(body, "distanceOrSpec", ""));
        row.put("genderScope", Values.str(body, "genderScope", ""));
        row.put("topN", topN);
        row.put("byBestScore", Values.intVal(body, "byBestScore", 1));
        Map<String, Object> saved = store.upsert("meetItems", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> deleteItem(HttpServletRequest req) throws IOException {
        Long id = Values.longVal(body(req), "id");
        if (id == null) {
            throw ApiException.badRequest("缺少项目 ID");
        }
        ApiStore store = ApiStore.get();
        if (store.find("meetItems", id) == null) {
            throw ApiException.notFound("比赛项目不存在");
        }
        long scheduleCount = store.where("schedules",
                row -> id.equals(Values.longVal(row, "itemId"))).size();
        if (scheduleCount > 0) {
            throw ApiException.business("该项目已有赛程安排，无法删除");
        }
        store.remove("meetItems", id);
        store.persist();
        return null;
    }

    private Map<String, Object> listSchedule(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        Long eventId = Values.longVal(queryParams(req), "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择运动会");
        }
        String itemId = param(req, "itemId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("schedules"), row ->
                eventId.equals(Values.longVal(row, "eventId")) && ApiUtil.equalsValue(itemId, row.get("itemId")));
        rows.sort(scheduleComparator());
        List<Map<String, Object>> views = rows.stream().map(row -> scheduleView(store, row)).toList();
        return listOf(views);
    }

    private Comparator<Map<String, Object>> scheduleComparator() {
        return Comparator.comparing((Map<String, Object> row) -> Values.longVal(row, "itemId", 0))
                .thenComparingInt(row -> Values.intVal(row, "round", 0))
                .thenComparingInt(row -> Values.intVal(row, "heat", 1))
                .thenComparingInt(row -> Values.intVal(row, "lane", 1));
    }

    private Map<String, Object> generateSchedule(HttpServletRequest req) throws IOException {
        Long eventId = Values.longVal(body(req), "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择运动会");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> event = store.find("events", eventId);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        List<Map<String, Object>> items = store.where("meetItems",
                row -> eventId.equals(Values.longVal(row, "eventId")));
        ApiUtil.sortByIdAsc(items);
        if (items.isEmpty()) {
            throw ApiException.business("请先配置比赛项目后再编排赛程");
        }
        List<Map<String, Object>> participants = new ArrayList<>();
        for (Map<String, Object> registration : store.all("registrations")) {
            if (eventId.equals(Values.longVal(registration, "eventId"))
                    && Values.intVal(registration, "status", 0) == 1) {
                Map<String, Object> user = store.find("users", registration.get("userId"));
                if (user != null) {
                    participants.add(user);
                }
            }
        }
        if (participants.isEmpty()) {
            for (Map<String, Object> user : store.all("users")) {
                if (Values.intVal(user, "role", 0) == 0 && Values.intVal(user, "status", 1) == 1) {
                    participants.add(user);
                }
            }
        }
        store.all("schedules").removeIf(row -> eventId.equals(Values.longVal(row, "eventId")));
        LocalDateTime baseTime = ApiUtil.parseDateTime(Values.str(event, "eventDate") + "T09:00:00");
        if (baseTime == null) {
            baseTime = LocalDateTime.now().withHour(9).withMinute(0).withSecond(0).withNano(0);
        }
        List<Map<String, Object>> created = new ArrayList<>();
        for (int index = 0; index < items.size(); index++) {
            Map<String, Object> item = items.get(index);
            String genderScope = Values.str(item, "genderScope", "");
            List<Map<String, Object>> eligible = new ArrayList<>();
            for (Map<String, Object> user : participants) {
                int gender = Values.intVal(user, "gender", 0);
                if (genderScope.contains("男") && gender != 1) {
                    continue;
                }
                if (genderScope.contains("女") && gender != 2) {
                    continue;
                }
                eligible.add(user);
            }
            if (eligible.isEmpty()) {
                continue;
            }
            boolean track = Values.intVal(item, "type", 0) == 0;
            String place = track ? "田径场" : "田赛场地";
            String startTime = ApiUtil.formatDateTime(baseTime.plusMinutes(index * 30L));
            int lanesPerHeat = 8;
            for (int offset = 0; offset < eligible.size(); offset += lanesPerHeat) {
                int heat = offset / lanesPerHeat + 1;
                int end = Math.min(offset + lanesPerHeat, eligible.size());
                for (int i = offset; i < end; i++) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("eventId", eventId);
                    row.put("itemId", item.get("id"));
                    row.put("round", 0);
                    row.put("heat", heat);
                    row.put("lane", i - offset + 1);
                    row.put("place", place);
                    row.put("startTime", startTime);
                    row.put("status", 1);
                    row.put("userId", eligible.get(i).get("id"));
                    row.put("resultStatus", 0);
                    row.put("rawScore", null);
                    row.put("scoreText", null);
                    row.put("recordBroken", 0);
                    row.put("hasResult", false);
                    created.add(store.add("schedules", row));
                }
            }
        }
        store.persist();
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : created) {
            views.add(scheduleView(store, row));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("schedules", views);
        data.put("list", views);
        data.put("total", views.size());
        return data;
    }

    private Map<String, Object> saveSchedule(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择运动会");
        }
        Object rawSchedules = body.get("schedules");
        if (!(rawSchedules instanceof List<?> inputList)) {
            throw ApiException.badRequest("缺少赛程数据");
        }
        ApiStore store = ApiStore.get();
        if (store.find("events", eventId) == null) {
            throw ApiException.notFound("赛事不存在");
        }
        Map<Long, Map<String, Object>> existingById = new LinkedHashMap<>();
        for (Map<String, Object> row : store.all("schedules")) {
            if (eventId.equals(Values.longVal(row, "eventId"))) {
                existingById.put(Values.longVal(row, "id"), row);
            }
        }
        List<Map<String, Object>> newRows = new ArrayList<>();
        for (Object raw : inputList) {
            if (!(raw instanceof Map<?, ?> map)) {
                throw ApiException.badRequest("赛程数据格式不正确");
            }
            Map<String, Object> incoming = new LinkedHashMap<>();
            map.forEach((key, value) -> incoming.put(String.valueOf(key), value));
            Long id = Values.longVal(incoming, "id");
            Map<String, Object> existing = id == null ? null : existingById.get(id);
            Long itemId = Values.longVal(incoming, "itemId");
            Map<String, Object> item = itemId == null ? null : store.find("meetItems", itemId);
            if (item == null || !eventId.equals(Values.longVal(item, "eventId"))) {
                throw ApiException.badRequest("赛程中的比赛项目不存在或不属于当前运动会");
            }
            Long userId = Values.longVal(incoming, "userId");
            if (userId != null && store.find("users", userId) == null) {
                throw ApiException.badRequest("赛程中的运动员不存在");
            }
            String startTimeRaw = Values.str(incoming, "startTime", "");
            LocalDateTime startTime = ApiUtil.parseDateTime(startTimeRaw);
            if (startTime == null) {
                throw ApiException.badRequest("请填写正确的比赛时间");
            }
            Map<String, Object> row = existing == null ? new LinkedHashMap<>() : new LinkedHashMap<>(existing);
            if (existing == null) {
                row.put("id", store.nextId("schedules"));
                row.put("resultStatus", 0);
                row.put("rawScore", null);
                row.put("scoreText", null);
                row.put("recordBroken", 0);
                row.put("hasResult", false);
            }
            row.put("eventId", eventId);
            row.put("itemId", itemId);
            row.put("round", Values.intVal(incoming, "round", 0));
            row.put("heat", Math.max(1, Values.intVal(incoming, "heat", 1)));
            row.put("lane", Math.max(1, Values.intVal(incoming, "lane", 1)));
            row.put("place", Values.str(incoming, "place", ""));
            row.put("startTime", ApiUtil.formatDateTime(startTime));
            row.put("status", existing == null ? 1 : Values.intVal(existing, "status", 1));
            if (userId != null) {
                row.put("userId", userId);
            }
            newRows.add(row);
        }
        validateScheduleConflicts(newRows);
        List<Map<String, Object>> all = store.all("schedules");
        all.removeIf(row -> eventId.equals(Values.longVal(row, "eventId")));
        all.addAll(newRows);
        store.persist();
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : newRows) {
            views.add(scheduleView(store, row));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("schedules", views);
        data.put("list", views);
        data.put("total", views.size());
        return data;
    }

    private void validateScheduleConflicts(List<Map<String, Object>> rows) {
        Map<String, String> placeSlots = new LinkedHashMap<>();
        Map<String, Integer> athleteSlots = new LinkedHashMap<>();
        Map<String, Integer> laneSlots = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String place = Values.str(row, "place", "");
            String time = Values.str(row, "startTime", "");
            String heatKey = Values.longVal(row, "itemId", 0) + "-" + Values.intVal(row, "round", 0)
                    + "-" + Values.intVal(row, "heat", 1);
            String slot = place + "|" + time;
            String previousHeat = placeSlots.get(slot);
            if (previousHeat != null && !previousHeat.equals(heatKey)) {
                throw ApiException.business("赛程冲突：场地 " + place + " 在 " + time + " 同时安排了多场比赛");
            }
            placeSlots.put(slot, heatKey);
            Long userId = Values.longVal(row, "userId");
            if (userId != null) {
                String athleteKey = userId + "|" + time;
                if (athleteSlots.containsKey(athleteKey)) {
                    throw ApiException.business("赛程冲突：同一运动员在 " + time + " 被安排了多场比赛");
                }
                athleteSlots.put(athleteKey, 1);
            }
            String laneKey = heatKey + "|" + Values.intVal(row, "lane", 1);
            if (laneSlots.containsKey(laneKey)) {
                throw ApiException.business("赛程冲突：同一组次存在重复道次 " + Values.intVal(row, "lane", 1));
            }
            laneSlots.put(laneKey, 1);
        }
    }

    private Map<String, Object> orderbook(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        Long eventId = Values.longVal(queryParams(req), "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择运动会");
        }
        Map<String, Object> event = store.find("events", eventId);
        if (event == null) {
            throw ApiException.notFound("赛事不存在");
        }
        List<Map<String, Object>> items = store.where("meetItems",
                row -> eventId.equals(Values.longVal(row, "eventId")));
        ApiUtil.sortByIdAsc(items);
        List<Map<String, Object>> rows = store.where("schedules",
                row -> eventId.equals(Values.longVal(row, "eventId")));
        rows.sort(scheduleComparator());
        List<Map<String, Object>> views = rows.stream().map(row -> scheduleView(store, row)).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event", event);
        data.put("items", items);
        data.put("schedules", views);
        return data;
    }

    private Map<String, Object> convertUnits(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Object raw = body.containsKey("value") ? body.get("value")
                : body.containsKey("rawScore") ? body.get("rawScore") : body.get("text");
        Double number = ApiUtil.number(raw);
        if (number == null) {
            throw ApiException.badRequest("待换算数值格式不正确");
        }
        String unit = Values.str(body, "unit", Values.str(body, "from", "auto")).toLowerCase();
        int itemType = Values.intVal(body, "itemType", Values.intVal(body, "type", -1));
        if (itemType < 0) {
            itemType = unit.contains("s") && !unit.contains("cm") && !unit.contains("m") ? 0 : 1;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        double seconds = 0;
        if (itemType == 0) {
            seconds = number;
            data.put("seconds", seconds);
            data.put("scoreText", ApiUtil.raceText(seconds));
            data.put("converted", seconds);
            data.put("targetUnit", "s");
        } else {
            double meters = "cm".equals(unit) ? number / 100.0 : number;
            if ("cm".equals(Values.str(body, "to", ""))) {
                data.put("converted", ApiUtil.round(meters * 100, 2));
                data.put("targetUnit", "cm");
            } else {
                data.put("converted", ApiUtil.round(meters, 2));
                data.put("targetUnit", "m");
            }
            data.put("meters", ApiUtil.round(meters, 2));
            data.put("centimeters", ApiUtil.round(meters * 100, 2));
            data.put("scoreText", String.format("%.2f米", meters));
        }
        data.put("input", number);
        data.put("itemType", itemType);
        return data;
    }

    private Map<String, Object> listAdvancements(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String eventId = param(req, "eventId");
        String itemId = param(req, "itemId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("advancements"), row ->
                ApiUtil.equalsValue(eventId, row.get("eventId"))
                        && ApiUtil.equalsValue(itemId, row.get("itemId")));
        rows.sort(Comparator.comparing((Map<String, Object> row) -> Values.longVal(row, "itemId", 0))
                .thenComparingInt(row -> Values.intVal(row, "fromHeat", 1))
                .thenComparingInt(row -> Values.intVal(row, "rank", 999)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(advancementView(store, row));
        }
        return listOf(views);
    }

    private Map<String, Object> generateAdvancements(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long eventId = Values.longVal(body, "eventId");
        Long itemId = Values.longVal(body, "itemId");
        if (eventId == null || itemId == null) {
            throw ApiException.badRequest("请选择运动会与比赛项目");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> item = store.find("meetItems", itemId);
        if (item == null || !eventId.equals(Values.longVal(item, "eventId"))) {
            throw ApiException.notFound("比赛项目不存在");
        }
        int topN = Values.intVal(body, "topN", Values.intVal(item, "topN", 2));
        boolean byBestScore = Values.boolVal(body, "byBestScore", Values.intVal(item, "byBestScore", 1) == 1);
        List<Map<String, Object>> schedules = store.where("schedules", row ->
                eventId.equals(Values.longVal(row, "eventId")) && itemId.equals(Values.longVal(row, "itemId"))
                        && Values.intVal(row, "resultStatus", 0) == 1 && row.get("convertedScore") != null);
        Map<Integer, List<Map<String, Object>>> byHeat = new LinkedHashMap<>();
        for (Map<String, Object> schedule : schedules) {
            byHeat.computeIfAbsent(Values.intVal(schedule, "heat", 1), key -> new ArrayList<>()).add(schedule);
        }
        boolean track = Values.intVal(item, "type", 0) == 0;
        Comparator<Map<String, Object>> scoreComparator = Comparator.comparingDouble(
                row -> Values.doubleVal(row, "convertedScore", 0));
        if (!track) {
            scoreComparator = scoreComparator.reversed();
        }
        List<Map<String, Object>> selected = new ArrayList<>();
        List<Map<String, Object>> remaining = new ArrayList<>();
        for (Map.Entry<Integer, List<Map<String, Object>>> entry : byHeat.entrySet()) {
            List<Map<String, Object>> heatRows = new ArrayList<>(entry.getValue());
            heatRows.sort(Comparator
                    .comparingInt((Map<String, Object> row) -> Values.intVal(row, "rank", Integer.MAX_VALUE))
                    .thenComparing(scoreComparator));
            for (int i = 0; i < heatRows.size(); i++) {
                Map<String, Object> schedule = heatRows.get(i);
                if (i < topN) {
                    selected.add(advancementRow(store, item, schedule, entry.getKey(), i + 1, 0));
                } else {
                    remaining.add(schedule);
                }
            }
        }
        if (byBestScore && !remaining.isEmpty()) {
            remaining.sort(scoreComparator);
            int extra = Math.min(topN, remaining.size());
            for (int i = 0; i < extra; i++) {
                Map<String, Object> schedule = remaining.get(i);
                selected.add(advancementRow(store, item, schedule, Values.intVal(schedule, "heat", 1),
                        Values.intVal(schedule, "rank", i + 1), 0));
            }
        }
        store.all("advancements").removeIf(row ->
                eventId.equals(Values.longVal(row, "eventId")) && itemId.equals(Values.longVal(row, "itemId")));
        for (Map<String, Object> row : selected) {
            store.add("advancements", row);
        }
        store.persist();
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : selected) {
            views.add(advancementView(store, row));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", views);
        data.put("total", views.size());
        return data;
    }

    private Map<String, Object> advancementRow(ApiStore store, Map<String, Object> item,
            Map<String, Object> schedule, int fromHeat, int rank, int source) {
        Map<String, Object> user = store.find("users", schedule.get("userId"));
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("eventId", schedule.get("eventId"));
        row.put("itemId", schedule.get("itemId"));
        row.put("userId", schedule.get("userId"));
        row.put("fromHeat", fromHeat);
        row.put("rank", rank);
        row.put("score", Values.str(schedule, "scoreText"));
        row.put("source", source);
        row.put("createTime", ApiStore.now());
        row.put("realName", user == null ? null : user.get("realName"));
        row.put("studentNo", user == null ? null : user.get("studentNo"));
        return row;
    }

    private Map<String, Object> importAdvancements(HttpServletRequest req) throws IOException {
        ApiStore store = ApiStore.get();
        Long eventId = Values.longVal(queryParams(req), "eventId");
        Long itemId = Values.longVal(queryParams(req), "itemId");
        try {
            if (eventId == null && req.getParameter("eventId") != null) {
                eventId = Long.parseLong(req.getParameter("eventId"));
            }
            if (itemId == null && req.getParameter("itemId") != null) {
                itemId = Long.parseLong(req.getParameter("itemId"));
            }
            if (eventId == null || itemId == null) {
                throw ApiException.badRequest("缺少赛事或项目参数");
            }
            Map<String, Object> item = store.find("meetItems", itemId);
            if (item == null || !eventId.equals(Values.longVal(item, "eventId"))) {
                throw ApiException.notFound("比赛项目不存在");
            }
            Part part = req.getPart("file");
            List<List<String>> rows = UploadUtil.readRows(part);
            if (rows.isEmpty()) {
                throw ApiException.badRequest("导入文件为空");
            }
            List<String> header = rows.get(0);
            int noCol = UploadUtil.headerIndex(header, "学号", "studentNo");
            int nameCol = UploadUtil.headerIndex(header, "姓名", "realName");
            int heatCol = UploadUtil.headerIndex(header, "组次", "来源组次", "heat");
            int rankCol = UploadUtil.headerIndex(header, "名次", "rank");
            int scoreCol = UploadUtil.headerIndex(header, "成绩", "score");
            if (noCol < 0 && nameCol < 0) {
                noCol = 0;
                nameCol = 1;
                heatCol = 2;
                rankCol = 3;
                scoreCol = 4;
            }
            List<Map<String, Object>> failures = new ArrayList<>();
            List<Map<String, Object>> created = new ArrayList<>();
            int total = Math.max(0, rows.size() - 1);
            for (int i = 1; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                String studentNo = UploadUtil.cell(row, noCol);
                String realName = UploadUtil.cell(row, nameCol);
                Map<String, Object> user = studentNo.isEmpty() ? null
                        : store.findBy("users", "studentNo", studentNo);
                if (user == null && !realName.isEmpty()) {
                    for (Map<String, Object> candidate : store.all("users")) {
                        if (realName.equals(Values.str(candidate, "realName"))) {
                            user = candidate;
                            break;
                        }
                    }
                }
                if (user == null) {
                    failures.add(failure(i + 1, "未找到匹配的学生：" + (studentNo.isEmpty() ? realName : studentNo)));
                    continue;
                }
                Map<String, Object> advancement = new LinkedHashMap<>();
                advancement.put("eventId", eventId);
                advancement.put("itemId", itemId);
                advancement.put("userId", user.get("id"));
                advancement.put("fromHeat", ApiUtil.number(UploadUtil.cell(row, heatCol)));
                advancement.put("rank", (int) Math.round(
                        ApiUtil.number(UploadUtil.cell(row, rankCol)) == null ? 0
                                : ApiUtil.number(UploadUtil.cell(row, rankCol))));
                advancement.put("score", UploadUtil.cell(row, scoreCol));
                advancement.put("source", 1);
                advancement.put("realName", user.get("realName"));
                advancement.put("studentNo", user.get("studentNo"));
                advancement.put("createTime", ApiStore.now());
                created.add(advancement);
            }
            if (failures.isEmpty()) {
                Long finalEventId = eventId;
                Long finalItemId = itemId;
                store.all("advancements").removeIf(row ->
                        finalEventId.equals(Values.longVal(row, "eventId"))
                                && finalItemId.equals(Values.longVal(row, "itemId")));
                for (Map<String, Object> row : created) {
                    store.add("advancements", row);
                }
                store.persist();
            }
            Map<String, Object> receipt = new LinkedHashMap<>();
            receipt.put("total", total);
            receipt.put("success", created.size());
            receipt.put("failures", failures);
            return receipt;
        } catch (ServletException e) {
            throw ApiException.badRequest("请使用 multipart/form-data 上传文件");
        }
    }

    private Map<String, Object> failure(int row, String reason) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("row", row);
        item.put("reason", reason);
        return item;
    }

    private Map<String, Object> advancementView(ApiStore store, Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>(row);
        Map<String, Object> user = store.find("users", row.get("userId"));
        if (user != null) {
            view.put("realName", user.get("realName"));
            view.put("studentNo", user.get("studentNo"));
        }
        Map<String, Object> item = store.find("meetItems", row.get("itemId"));
        view.put("itemName", item == null ? null : item.get("name"));
        return view;
    }

    private Map<String, Object> listMeetResults(HttpServletRequest req, boolean awardsOnly) {
        ApiStore store = ApiStore.get();
        Map<String, Object> query = queryParams(req);
        Long eventId = Values.longVal(query, "eventId");
        Long itemId = Values.longVal(query, "itemId");
        String keyword = Values.str(query, "keyword");
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> schedule : store.all("schedules")) {
            if (!hasMeetResult(schedule)) {
                continue;
            }
            if (eventId != null && Values.longVal(schedule, "eventId", -1) != eventId) {
                continue;
            }
            if (itemId != null && Values.longVal(schedule, "itemId", -1) != itemId) {
                continue;
            }
            Map<String, Object> view = meetResultView(store, schedule);
            if (!ApiUtil.matchesKeyword(keyword, view.get("realName"), view.get("studentNo"),
                    view.get("itemName"), view.get("bibNo"))) {
                continue;
            }
            if (awardsOnly) {
                Map<String, Object> item = store.find("meetItems", schedule.get("itemId"));
                int topN = item == null ? 3 : Values.intVal(item, "topN", 3);
                Integer rank = Values.intVal(schedule, "rank");
                if (Values.intVal(schedule, "resultStatus", 0) != 1 || rank == null || rank > topN) {
                    continue;
                }
                if (Values.intVal(schedule, "recordBroken", 0) == 1) {
                    view.put("remark", "破纪录");
                } else {
                    view.put("remark", switch (rank) {
                        case 1 -> "冠军";
                        case 2 -> "亚军";
                        case 3 -> "季军";
                        default -> "";
                    });
                }
            }
            views.add(view);
        }
        views.sort(Comparator.comparing((Map<String, Object> row) -> Values.longVal(row, "itemId", 0))
                .thenComparingInt(row -> Values.intVal(row, "rank", Integer.MAX_VALUE))
                .thenComparingDouble(row -> Values.doubleVal(row, "convertedScore", 0)));
        return listOf(views);
    }

    private Map<String, Object> myMeetResults(HttpServletRequest req) {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> schedule : store.all("schedules")) {
            if (Values.longVal(schedule, "userId", -1) == uid && hasMeetResult(schedule)) {
                views.add(meetResultView(store, schedule));
            }
        }
        views.sort(Comparator.comparing((Map<String, Object> row) -> Values.longVal(row, "eventId", 0))
                .thenComparing(row -> Values.text(row.get("itemName"))));
        return listOf(views);
    }

    private boolean hasMeetResult(Map<String, Object> schedule) {
        if (Boolean.TRUE.equals(schedule.get("hasResult"))) {
            return true;
        }
        return schedule.get("rawScore") != null || schedule.get("scoreText") != null;
    }

    private Map<String, Object> meetResultView(ApiStore store, Map<String, Object> schedule) {
        Map<String, Object> item = store.find("meetItems", schedule.get("itemId"));
        Map<String, Object> user = store.find("users", schedule.get("userId"));
        Map<String, Object> event = store.find("events", schedule.get("eventId"));
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", schedule.get("id"));
        view.put("arrangementId", schedule.get("id"));
        view.put("eventId", schedule.get("eventId"));
        view.put("eventName", event == null ? null : event.get("name"));
        view.put("itemId", schedule.get("itemId"));
        view.put("itemName", item == null ? null : item.get("name"));
        view.put("round", schedule.get("round"));
        view.put("heat", schedule.get("heat"));
        view.put("lane", schedule.get("lane"));
        view.put("place", schedule.get("place"));
        view.put("startTime", schedule.get("startTime"));
        view.put("userId", schedule.get("userId"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("rawScore", schedule.get("rawScore"));
        view.put("convertedScore", schedule.get("convertedScore"));
        view.put("score", schedule.get("convertedScore"));
        view.put("scoreText", schedule.get("scoreText"));
        view.put("resultStatus", schedule.get("resultStatus"));
        view.put("rank", schedule.get("rank"));
        view.put("recordBroken", schedule.get("recordBroken"));
        view.put("remark", Values.str(schedule, "remark", ""));
        return view;
    }

    private Map<String, Object> scheduleView(ApiStore store, Map<String, Object> schedule) {
        Map<String, Object> item = store.find("meetItems", schedule.get("itemId"));
        Map<String, Object> user = store.find("users", schedule.get("userId"));
        Map<String, Object> event = store.find("events", schedule.get("eventId"));
        Map<String, Object> view = new LinkedHashMap<>(schedule);
        view.put("itemName", item == null ? null : item.get("name"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("eventName", event == null ? null : event.get("name"));
        if (view.get("resultStatus") == null) {
            view.put("resultStatus", 0);
        }
        return view;
    }

    private Map<String, Object> listFeedback(HttpServletRequest req) {
        if (role(req) != 1) {
            throw ApiException.forbidden("仅管理员可查看反馈列表");
        }
        ApiStore store = ApiStore.get();
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        String eventId = param(req, "eventId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("feedback"), row -> {
            if (!ApiUtil.equalsValue(status, row.get("status"))
                    || !ApiUtil.equalsValue(eventId, row.get("eventId"))) {
                return false;
            }
            Map<String, Object> user = store.find("users", row.get("userId"));
            return ApiUtil.matchesKeyword(keyword, row.get("content"), row.get("contact"),
                    row.get("reply"), Values.str(user, "realName"));
        });
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(feedbackView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> createFeedback(HttpServletRequest req) throws IOException {
        if (role(req) != 0) {
            throw ApiException.forbidden("仅学生可提交反馈");
        }
        Map<String, Object> body = body(req);
        String content = Values.str(body, "content", "");
        if (content.isBlank()) {
            throw ApiException.badRequest("请填写反馈内容");
        }
        if (content.length() > 500) {
            throw ApiException.badRequest("反馈内容不能超过 500 字");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", uid(req));
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("eventId", Values.longVal(body, "eventId"));
        row.put("userId", uid(req));
        row.put("content", content.trim());
        row.put("contact", Values.str(body, "contact", Values.str(user, "phone", "")));
        row.put("reply", null);
        row.put("status", 0);
        row.put("createTime", ApiStore.now());
        Map<String, Object> saved = store.add("feedback", row);
        store.persist();
        return feedbackView(store, saved);
    }

    private Map<String, Object> replyFeedback(HttpServletRequest req, String path) throws IOException {
        String[] parts = path.split("/");
        long id;
        try {
            id = Long.parseLong(parts[4]);
        } catch (Exception e) {
            throw ApiException.badRequest("反馈 ID 不合法");
        }
        Map<String, Object> body = body(req);
        String reply = Values.str(body, "reply", "");
        if (reply.isBlank()) {
            throw ApiException.badRequest("请填写回复内容");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> feedback = store.find("feedback", id);
        if (feedback == null) {
            throw ApiException.notFound("反馈不存在");
        }
        feedback.put("reply", reply.trim());
        feedback.put("status", Values.intVal(body, "status", 1));
        feedback.put("handlerId", uid(req));
        feedback.put("replyTime", ApiStore.now());
        feedback.put("updateTime", ApiStore.now());
        store.persist();
        return feedbackView(store, feedback);
    }

    private Map<String, Object> feedbackView(ApiStore store, Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>(row);
        Map<String, Object> user = store.find("users", row.get("userId"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        Map<String, Object> event = store.find("events", row.get("eventId"));
        view.put("eventName", event == null ? null : event.get("name"));
        return view;
    }
}
