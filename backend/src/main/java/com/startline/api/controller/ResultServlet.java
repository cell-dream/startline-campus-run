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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 路跑成绩查询与导出接口。 */
@WebServlet(urlPatterns = {"/results", "/results/*"})
public class ResultServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/results" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listResults(req));
            }
            case "/results/my" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, myResults(req));
            }
            case "/results/export" -> {
                require(method.equals("GET"), "不支持的请求方法");
                exportResults(req, resp);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listResults(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        Long eventId = Values.longVal(queryParams(req), "eventId");
        String keyword = param(req, "keyword");
        String groupId = param(req, "groupId");
        List<Map<String, Object>> rows = new ArrayList<>();
        if (eventId != null) {
            if (store.find("events", eventId) == null) {
                throw ApiException.notFound("赛事不存在");
            }
            for (Map<String, Object> registration : store.all("registrations")) {
                if (Values.longVal(registration, "eventId", -1) != eventId) {
                    continue;
                }
                if (!ApiUtil.equalsValue(groupId, registration.get("groupId"))) {
                    continue;
                }
                int regStatus = Values.intVal(registration, "status", 0);
                Map<String, Object> result = findResult(store, registration);
                if (regStatus != 1 && result == null) {
                    continue;
                }
                Map<String, Object> row = mergedView(store, registration, result);
                if (ApiUtil.matchesKeyword(keyword, row.get("bibNo"), row.get("realName"),
                        row.get("studentNo"), row.get("groupName"))) {
                    rows.add(row);
                }
            }
            rows.sort(Comparator
                    .comparing((Map<String, Object> row) -> row.get("chipTime") == null ? 1 : 0)
                    .thenComparing(row -> Values.intVal(row, "rankOverall", Integer.MAX_VALUE))
                    .thenComparing(row -> Values.text(row.get("bibNo"))));
        } else {
            for (Map<String, Object> result : store.all("results")) {
                Map<String, Object> registration = store.find("registrations", result.get("registrationId"));
                if (registration == null) {
                    continue;
                }
                if (!ApiUtil.equalsValue(groupId, registration.get("groupId"))) {
                    continue;
                }
                Map<String, Object> row = mergedView(store, registration, result);
                if (ApiUtil.matchesKeyword(keyword, row.get("bibNo"), row.get("realName"),
                        row.get("studentNo"), row.get("groupName"), row.get("eventName"))) {
                    rows.add(row);
                }
            }
            rows.sort(Comparator.comparingLong(row -> Values.longVal(row, "eventId", 0)));
        }
        return listOf(rows);
    }

    private Map<String, Object> myResults(HttpServletRequest req) {
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> result : store.all("results")) {
            Map<String, Object> registration = store.find("registrations", result.get("registrationId"));
            if (registration == null || Values.longVal(registration, "userId", -1) != uid) {
                continue;
            }
            rows.add(mergedView(store, registration, result));
        }
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "registrationId", 0), Values.longVal(a, "registrationId", 0)));
        return listOf(rows);
    }

    private void exportResults(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (role(req) != 1) {
            throw ApiException.forbidden("仅管理员可导出成绩榜");
        }
        Map<String, Object> query = queryParams(req);
        Long eventId = Values.longVal(query, "eventId");
        if (eventId == null) {
            throw ApiException.badRequest("请选择要导出的赛事");
        }
        Map<String, Object> data = listResults(req);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("list");
        StringBuilder csv = new StringBuilder();
        csv.append('\ufeff');
        csv.append(ApiUtil.csvLine("总排名", "组别排名", "参赛号", "姓名", "学号", "组别", "赛事",
                "芯片成绩", "枪声成绩", "配速", "状态"));
        for (Map<String, Object> row : rows) {
            Double chip = Values.doubleVal(row, "chipTime");
            Double gun = Values.doubleVal(row, "gunTime");
            Double pace = Values.doubleVal(row, "paceSeconds");
            csv.append(ApiUtil.csvLine(
                    row.get("rankOverall"), row.get("rankGroup"), row.get("bibNo"), row.get("realName"),
                    row.get("studentNo"), row.get("groupName"), row.get("eventName"),
                    chip == null ? "" : ApiUtil.raceText(chip),
                    gun == null ? "" : ApiUtil.raceText(gun),
                    pace == null ? "" : String.format("%.0f", pace) + "秒/公里",
                    resultStatusText(Values.intVal(row, "status", 0))));
        }
        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        String filename = URLEncoder.encode("成绩榜.csv", StandardCharsets.UTF_8).replace("+", "%20");
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + filename);
        resp.setContentLength(bytes.length);
        resp.getOutputStream().write(bytes);
    }

    private String resultStatusText(int status) {
        return switch (status) {
            case 1 -> "完赛";
            case 2 -> "弃赛";
            default -> "未完赛";
        };
    }

    private Map<String, Object> findResult(ApiStore store, Map<String, Object> registration) {
        long regId = Values.longVal(registration, "id", 0);
        for (Map<String, Object> result : store.all("results")) {
            if (Values.longVal(result, "registrationId", -1) == regId) {
                return result;
            }
        }
        return null;
    }

    static Map<String, Object> resultView(ApiStore store, Map<String, Object> result,
            Map<String, Object> registration) {
        return mergedView(store, registration, result);
    }

    private static Map<String, Object> mergedView(ApiStore store, Map<String, Object> registration,
            Map<String, Object> result) {
        Map<String, Object> view = new LinkedHashMap<>();
        long regId = Values.longVal(registration, "id", 0);
        Map<String, Object> event = store.find("events", registration.get("eventId"));
        Map<String, Object> group = store.find("groups", registration.get("groupId"));
        Map<String, Object> user = store.find("users", registration.get("userId"));
        view.put("id", result == null ? regId : result.get("id"));
        view.put("registrationId", regId);
        view.put("eventId", registration.get("eventId"));
        view.put("eventName", event == null ? null : event.get("name"));
        view.put("groupId", registration.get("groupId"));
        view.put("groupName", group == null ? null : group.get("name"));
        view.put("userId", registration.get("userId"));
        view.put("bibNo", registration.get("bibNo"));
        view.put("realName", user == null ? null : user.get("realName"));
        view.put("studentNo", user == null ? null : user.get("studentNo"));
        view.put("gunTime", result == null ? null : result.get("gunTime"));
        view.put("chipTime", result == null ? null : result.get("chipTime"));
        view.put("paceSeconds", result == null ? null : result.get("paceSeconds"));
        view.put("status", result == null ? null : result.get("status"));
        view.put("rankOverall", result == null ? null : result.get("rankOverall"));
        view.put("rankGroup", result == null ? null : result.get("rankGroup"));
        view.put("published", result == null ? 0 : Values.intVal(result, "published", 0));
        view.put("operatorId", result == null ? null : result.get("operatorId"));
        view.put("createTime", result == null ? null : result.get("createTime"));
        return view;
    }
}
