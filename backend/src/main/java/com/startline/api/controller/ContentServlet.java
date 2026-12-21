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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 内容运营接口：公告与调查问卷。 */
@WebServlet(urlPatterns = {"/notices", "/admin/notices/save", "/admin/notices/status", "/surveys",
        "/surveys/*", "/admin/surveys", "/admin/surveys/*"})
public class ContentServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.matches("/surveys/\\d+/answers")) {
            require(method.equals("POST"), "不支持的请求方法");
            ok(resp, submitAnswers(req, path));
            return;
        }
        if (path.matches("/surveys/\\d+")) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, surveyDetail(req, path));
            return;
        }
        if (path.matches("/admin/surveys/\\d+/stats")) {
            require(method.equals("GET"), "不支持的请求方法");
            ok(resp, surveyStats(path));
            return;
        }
        switch (path) {
            case "/notices" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listNotices(req));
            }
            case "/admin/notices/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveNotice(req));
            }
            case "/admin/notices/status" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, updateNoticeStatus(req));
            }
            case "/surveys" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listSurveys(req));
            }
            case "/admin/surveys" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, adminSurveys(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listNotices(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        boolean admin = role(req) == 1;
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        if (!admin && !ApiUtil.hasText(status)) {
            status = "1";
        }
        String finalStatus = status;
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("notices"), row ->
                (admin || Values.intVal(row, "status", 0) == 1)
                        && ApiUtil.equalsValue(finalStatus, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("title"), row.get("content")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(noticeView(store, row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> saveNotice(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String title = Values.str(body, "title", "");
        String content = Values.str(body, "content", "");
        if (title.isEmpty()) {
            throw ApiException.badRequest("请输入公告标题");
        }
        if (content.isEmpty()) {
            throw ApiException.badRequest("请输入公告正文");
        }
        int status = Values.intVal(body, "status", 0);
        if (status < 0 || status > 2) {
            throw ApiException.badRequest("公告状态不合法");
        }
        ApiStore store = ApiStore.get();
        Long id = Values.longVal(body, "id");
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            Map<String, Object> existing = store.find("notices", id);
            if (existing == null) {
                throw ApiException.notFound("公告不存在");
            }
            row.put("id", id);
            row.put("publisherId", existing.get("publisherId"));
            row.put("publishTime", existing.get("publishTime"));
            row.put("createTime", existing.get("createTime"));
        } else {
            row.put("publisherId", uid(req));
            row.put("createTime", ApiStore.now());
        }
        row.put("title", title.trim());
        row.put("content", content);
        row.put("scope", Values.intVal(body, "scope", 0));
        row.put("collegeIds", Values.str(body, "collegeIds", ""));
        row.put("status", status);
        row.put("updateTime", ApiStore.now());
        if (status == 1 && row.get("publishTime") == null) {
            row.put("publishTime", ApiStore.now());
        }
        Map<String, Object> saved = store.upsert("notices", row);
        store.persist();
        return noticeView(store, saved);
    }

    private Map<String, Object> updateNoticeStatus(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Integer status = Values.intVal(body, "status");
        if (id == null || status == null || status < 0 || status > 2) {
            throw ApiException.badRequest("参数不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> notice = store.find("notices", id);
        if (notice == null) {
            throw ApiException.notFound("公告不存在");
        }
        notice.put("status", status);
        if (status == 1 && notice.get("publishTime") == null) {
            notice.put("publishTime", ApiStore.now());
        }
        notice.put("updateTime", ApiStore.now());
        store.persist();
        return noticeView(store, notice);
    }

    private Map<String, Object> noticeView(ApiStore store, Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>(row);
        Map<String, Object> publisher = store.find("users", row.get("publisherId"));
        view.put("publisherName", publisher == null ? null : publisher.get("realName"));
        return view;
    }

    private Map<String, Object> listSurveys(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        boolean admin = role(req) == 1;
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        if (!admin && !ApiUtil.hasText(status)) {
            status = "1";
        }
        String finalStatus = status;
        Object uidAttr = req.getAttribute("uid");
        long currentUid = uidAttr instanceof Number number ? number.longValue() : -1;
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("surveys"), row ->
                (admin || Values.intVal(row, "status", 0) == 1)
                        && ApiUtil.equalsValue(finalStatus, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("title"), row.get("description")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> view = new LinkedHashMap<>(row);
            view.remove("questions");
            view.put("questionCount", row.get("questions") instanceof List<?> list ? list.size() : 0);
            view.put("answered", findAnswer(store, Values.longVal(row, "id", 0), currentUid) != null);
            views.add(view);
        }
        return pageOf(req, views);
    }

    private Map<String, Object> surveyDetail(HttpServletRequest req, String path) {
        long id = idFromPath(path, 2);
        ApiStore store = ApiStore.get();
        Map<String, Object> survey = store.find("surveys", id);
        if (survey == null) {
            throw ApiException.notFound("问卷不存在");
        }
        boolean admin = role(req) == 1;
        if (!admin && Values.intVal(survey, "status", 0) != 1) {
            throw ApiException.notFound("问卷不存在或未开放");
        }
        Object uidAttr = req.getAttribute("uid");
        long currentUid = uidAttr instanceof Number number ? number.longValue() : -1;
        Map<String, Object> answer = findAnswer(store, id, currentUid);
        Map<String, Object> view = new LinkedHashMap<>(survey);
        view.put("answered", answer != null);
        view.put("myAnswer", answer == null ? null : answer.get("answers"));
        return view;
    }

    private Map<String, Object> submitAnswers(HttpServletRequest req, String path) throws IOException {
        long id = idFromPath(path, 2);
        long uid = uid(req);
        ApiStore store = ApiStore.get();
        Map<String, Object> survey = store.find("surveys", id);
        if (survey == null || Values.intVal(survey, "status", 0) != 1) {
            throw ApiException.notFound("问卷不存在或未开放");
        }
        LocalDateTime start = ApiUtil.parseDateTime(Values.str(survey, "startAt"));
        LocalDateTime end = ApiUtil.parseDateTime(Values.str(survey, "endAt"));
        LocalDateTime now = LocalDateTime.now();
        if (start != null && now.isBefore(start)) {
            throw ApiException.business("问卷尚未开始");
        }
        if (end != null && now.isAfter(end)) {
            throw ApiException.business("问卷已结束");
        }
        Map<String, Object> body = body(req);
        Object answers = body.containsKey("answers") ? body.get("answers") : body;
        if (answers == null || (answers instanceof Map<?, ?> map && map.isEmpty())
                || (answers instanceof List<?> list && list.isEmpty())) {
            throw ApiException.badRequest("请填写问卷答案");
        }
        if (findAnswer(store, id, uid) != null) {
            throw ApiException.conflict("您已提交过该问卷，请勿重复提交");
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("surveyId", id);
        row.put("userId", uid);
        row.put("answers", answers);
        row.put("submitTime", ApiStore.now());
        row.put("createTime", ApiStore.now());
        Map<String, Object> saved = store.add("surveyAnswers", row);
        store.persist();
        return saved;
    }

    private Map<String, Object> adminSurveys(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String status = param(req, "status");
        String keyword = param(req, "keyword");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("surveys"), row ->
                ApiUtil.equalsValue(status, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("title"), row.get("description")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> view = new LinkedHashMap<>(row);
            long surveyId = Values.longVal(row, "id", 0);
            view.put("answerCount", store.where("surveyAnswers", ans ->
                    Values.longVal(ans, "surveyId", -1) == surveyId).size());
            views.add(view);
        }
        return pageOf(req, views);
    }

    private Map<String, Object> surveyStats(String path) {
        long id = idFromPath(path, 3);
        ApiStore store = ApiStore.get();
        Map<String, Object> survey = store.find("surveys", id);
        if (survey == null) {
            throw ApiException.notFound("问卷不存在");
        }
        List<Map<String, Object>> answers = store.where("surveyAnswers",
                row -> Values.longVal(row, "surveyId", -1) == id);
        List<Map<String, Object>> questionStats = new ArrayList<>();
        if (survey.get("questions") instanceof List<?> questions) {
            for (Object rawQuestion : questions) {
                if (!(rawQuestion instanceof Map<?, ?> map)) {
                    continue;
                }
                Map<String, Object> question = new LinkedHashMap<>();
                map.forEach((key, value) -> question.put(String.valueOf(key), value));
                Map<String, Object> stat = new LinkedHashMap<>(question);
                List<Map<String, Object>> counts = new ArrayList<>();
                List<Object> textAnswers = new ArrayList<>();
                String questionId = Values.str(question, "id");
                String questionTitle = Values.str(question, "title");
                List<Object> options = question.get("options") instanceof List<?> list
                        ? new ArrayList<>(list) : List.of();
                Map<String, Integer> optionCounts = new LinkedHashMap<>();
                for (Object option : options) {
                    optionCounts.put(String.valueOf(option), 0);
                }
                for (Map<String, Object> answer : answers) {
                    Object value = extractAnswer(answer.get("answers"), questionId, questionTitle);
                    if (value == null) {
                        continue;
                    }
                    if (value instanceof List<?> selected) {
                        for (Object item : selected) {
                            String text = String.valueOf(item);
                            if (optionCounts.containsKey(text)) {
                                optionCounts.put(text, optionCounts.get(text) + 1);
                            }
                        }
                    } else {
                        String text = String.valueOf(value);
                        if (optionCounts.containsKey(text)) {
                            optionCounts.put(text, optionCounts.get(text) + 1);
                        } else {
                            textAnswers.add(value);
                        }
                    }
                }
                for (Map.Entry<String, Integer> entry : optionCounts.entrySet()) {
                    Map<String, Object> count = new LinkedHashMap<>();
                    count.put("option", entry.getKey());
                    count.put("count", entry.getValue());
                    counts.add(count);
                }
                stat.put("counts", counts);
                stat.put("textAnswers", textAnswers);
                questionStats.add(stat);
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("surveyId", id);
        data.put("title", survey.get("title"));
        data.put("total", answers.size());
        data.put("questions", questionStats);
        return data;
    }

    private Object extractAnswer(Object answers, String questionId, String questionTitle) {
        if (answers instanceof Map<?, ?> map) {
            if (questionId != null && map.containsKey(questionId)) {
                return map.get(questionId);
            }
            if (questionTitle != null && map.containsKey(questionTitle)) {
                return map.get(questionTitle);
            }
            return null;
        }
        if (answers instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    Object id = map.get("questionId") != null ? map.get("questionId") : map.get("id");
                    Object title = map.get("title");
                    if ((questionId != null && questionId.equals(String.valueOf(id)))
                            || (questionTitle != null && questionTitle.equals(String.valueOf(title)))) {
                        return map.get("answer") != null ? map.get("answer") : map.get("value");
                    }
                }
            }
        }
        return null;
    }

    private Map<String, Object> findAnswer(ApiStore store, long surveyId, long userId) {
        if (userId < 0) {
            return null;
        }
        for (Map<String, Object> row : store.all("surveyAnswers")) {
            if (Values.longVal(row, "surveyId", -1) == surveyId
                    && Values.longVal(row, "userId", -2) == userId) {
                return row;
            }
        }
        return null;
    }

    private long idFromPath(String path, int index) {
        String[] parts = path.split("/");
        if (index >= parts.length) {
            throw ApiException.badRequest("路径参数缺失");
        }
        try {
            return Long.parseLong(parts[index]);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("路径参数不合法");
        }
    }
}
