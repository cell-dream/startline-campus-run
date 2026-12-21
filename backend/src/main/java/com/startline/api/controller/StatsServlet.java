package com.startline.api.controller;

import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.store.ApiStore;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 数据统计接口：后台看板概览与图表数据。 */
@WebServlet(urlPatterns = {"/admin/stats/overview", "/admin/stats"})
public class StatsServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        require("GET".equals(method), "不支持的请求方法");
        if ("/admin/stats/overview".equals(path)) {
            ok(resp, overview(req));
        } else if ("/admin/stats".equals(path)) {
            ok(resp, statsData(req));
        } else {
            throw com.startline.api.common.ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> overview(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        long activeEvents = store.where("events", row -> Values.intVal(row, "status", 0) == 1).size();
        long registrations = store.all("registrations").size();
        long pendingRegistrations = store.where("registrations",
                row -> Values.intVal(row, "status", 0) == 0).size();
        long pendingRunRecords = store.where("runRecords",
                row -> Values.intVal(row, "status", 0) == 0).size();
        long pendingEligibility = store.where("fitnessEligibility",
                row -> Values.intVal(row, "status", 0) == 1).size();
        long pendingFeedback = store.where("feedback",
                row -> Values.intVal(row, "status", 0) == 0).size();
        long checkins = store.where("checkins", row -> Values.intVal(row, "status", 0) == 1).size();
        long students = store.where("users", row -> Values.intVal(row, "role", 0) == 0).size();
        Object online = req.getServletContext().getAttribute("onlineUsers");
        int onlineUsers = online instanceof Integer number ? number : 0;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("activeEventCount", activeEvents);
        data.put("publishedEventCount", activeEvents);
        data.put("eventCount", store.all("events").size());
        data.put("registrationTotal", registrations);
        data.put("registrationCount", registrations);
        data.put("pendingRegistrationCount", pendingRegistrations);
        data.put("pendingRegistrations", pendingRegistrations);
        data.put("checkinCount", checkins);
        data.put("pendingRunRecordCount", pendingRunRecords);
        data.put("pendingRunRecords", pendingRunRecords);
        data.put("pendingEligibilityCount", pendingEligibility);
        data.put("pendingEligibility", pendingEligibility);
        data.put("pendingFeedbackCount", pendingFeedback);
        data.put("studentCount", students);
        data.put("runRecordCount", store.all("runRecords").size());
        data.put("fitnessRecordCount", store.all("fitnessRecords").size());
        data.put("onlineUsers", onlineUsers);
        data.put("onlineCount", onlineUsers);
        return data;
    }

    private Map<String, Object> statsData(HttpServletRequest req) {
        String type = param(req, "type", "registration");
        Long eventId = Values.longVal(queryParams(req), "eventId");
        ApiStore store = ApiStore.get();
        List<String> categories = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        while (true) {
            switch (type) {
                case "checkin" -> {
                    for (Map<String, Object> event : eventsFor(store, eventId)) {
                        long id = Values.longVal(event, "id", 0);
                        categories.add(Values.str(event, "name", "赛事"));
                        values.add(store.where("checkins", row ->
                                Values.longVal(row, "eventId", -1) == id
                                        && Values.intVal(row, "status", 0) == 1).size());
                    }
                    break;
                }
                case "run" -> {
                    for (Map<String, Object> task : store.all("runTasks")) {
                        long id = Values.longVal(task, "id", 0);
                        categories.add(Values.str(task, "name", Values.str(task, "term", "任务")));
                        values.add(store.where("runRecords", row ->
                                Values.longVal(row, "taskId", -1) == id
                                        && Values.intVal(row, "status", 0) == 1).size());
                    }
                    break;
                }
                case "fitness" -> {
                    for (Map<String, Object> project : store.all("fitnessProjects")) {
                        long id = Values.longVal(project, "id", 0);
                        categories.add(Values.str(project, "name", "项目"));
                        values.add(store.where("fitnessRecords", row ->
                                Values.longVal(row, "projectId", -1) == id
                                        && (Values.intVal(row, "status", 0) == 1
                                        || Values.doubleVal(row, "score", 0) >= 60)).size());
                    }
                    break;
                }
                case "survey" -> {
                    for (Map<String, Object> survey : store.all("surveys")) {
                        long id = Values.longVal(survey, "id", 0);
                        categories.add(Values.str(survey, "title", "问卷"));
                        values.add(store.where("surveyAnswers", row ->
                                Values.longVal(row, "surveyId", -1) == id).size());
                    }
                    break;
                }
                default -> {
                    for (Map<String, Object> event : eventsFor(store, eventId)) {
                        long id = Values.longVal(event, "id", 0);
                        categories.add(Values.str(event, "name", "赛事"));
                        values.add(store.where("registrations", row ->
                                Values.longVal(row, "eventId", -1) == id).size());
                    }
                }
            }
            break;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", type);
        data.put("categories", categories);
        data.put("values", values);
        return data;
    }

    private List<Map<String, Object>> eventsFor(ApiStore store, Long eventId) {
        if (eventId != null) {
            Map<String, Object> event = store.find("events", eventId);
            return event == null ? List.of() : List.of(event);
        }
        List<Map<String, Object>> events = new ArrayList<>(store.all("events"));
        events.sort((a, b) -> Long.compare(Values.longVal(a, "id", 0), Values.longVal(b, "id", 0)));
        return events;
    }
}
