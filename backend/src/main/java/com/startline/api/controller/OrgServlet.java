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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 组织架构接口：学院/专业管理及注册页匿名只读接口。 */
@WebServlet(urlPatterns = {"/admin/colleges", "/admin/colleges/save", "/admin/majors", "/admin/majors/save",
        "/org/colleges", "/org/majors"})
public class OrgServlet extends BaseApiServlet {

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/admin/colleges" -> {
                requireGet(method);
                ok(resp, listColleges(req, false));
            }
            case "/org/colleges" -> {
                requireGet(method);
                ok(resp, listColleges(req, true));
            }
            case "/admin/majors" -> {
                requireGet(method);
                ok(resp, listMajors(req, false));
            }
            case "/org/majors" -> {
                requireGet(method);
                ok(resp, listMajors(req, true));
            }
            case "/admin/colleges/save" -> {
                requirePost(method);
                ok(resp, saveCollege(req));
            }
            case "/admin/majors/save" -> {
                requirePost(method);
                ok(resp, saveMajor(req));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private void requireGet(String method) {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private void requirePost(String method) {
        if (!"POST".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
    }

    private Map<String, Object> listColleges(HttpServletRequest req, boolean publicOnly) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("colleges"), row -> {
            if (publicOnly && Values.intVal(row, "status", 1) != 1) {
                return false;
            }
            if (!ApiUtil.equalsValue(status, row.get("status"))) {
                return false;
            }
            return ApiUtil.matchesKeyword(keyword, row.get("name"), row.get("code"));
        });
        ApiUtil.sortByIdAsc(rows);
        return listOf(rows);
    }

    private Map<String, Object> listMajors(HttpServletRequest req, boolean publicOnly) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String status = param(req, "status");
        String collegeId = param(req, "collegeId");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("majors"), row -> {
            if (publicOnly && Values.intVal(row, "status", 1) != 1) {
                return false;
            }
            if (!ApiUtil.equalsValue(status, row.get("status"))) {
                return false;
            }
            if (!ApiUtil.equalsValue(collegeId, row.get("collegeId"))) {
                return false;
            }
            return ApiUtil.matchesKeyword(keyword, row.get("name"), row.get("code"));
        });
        ApiUtil.sortByIdAsc(rows);
        for (Map<String, Object> row : rows) {
            Map<String, Object> college = store.find("colleges", row.get("collegeId"));
            row.put("collegeName", college == null ? null : college.get("name"));
        }
        return listOf(rows);
    }

    private Map<String, Object> saveCollege(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String name = Values.str(body, "name", "");
        String code = Values.str(body, "code", "");
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入学院名称");
        }
        if (code.isEmpty()) {
            throw ApiException.badRequest("请输入学院代码");
        }
        Long id = Values.longVal(body, "id");
        ApiStore store = ApiStore.get();
        for (Map<String, Object> item : store.all("colleges")) {
            if (id != null && id.equals(Values.longVal(item, "id"))) {
                continue;
            }
            if (name.equalsIgnoreCase(Values.str(item, "name"))) {
                throw ApiException.conflict("学院名称已存在");
            }
            if (code.equalsIgnoreCase(Values.str(item, "code"))) {
                throw ApiException.conflict("学院代码已存在");
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            row.put("id", id);
        }
        row.put("name", name);
        row.put("code", code);
        row.put("status", Values.intVal(body, "status", 1));
        Map<String, Object> saved = store.upsert("colleges", row);
        if (Values.str(saved, "createTime") == null) {
            saved.put("createTime", ApiStore.now());
        }
        store.persist();
        return saved;
    }

    private Map<String, Object> saveMajor(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long collegeId = Values.longVal(body, "collegeId");
        String name = Values.str(body, "name", "");
        String code = Values.str(body, "code", "");
        if (collegeId == null) {
            throw ApiException.badRequest("请选择所属学院");
        }
        if (name.isEmpty()) {
            throw ApiException.badRequest("请输入专业名称");
        }
        if (code.isEmpty()) {
            throw ApiException.badRequest("请输入专业代码");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> college = store.find("colleges", collegeId);
        if (college == null) {
            throw ApiException.badRequest("所属学院不存在");
        }
        Long id = Values.longVal(body, "id");
        for (Map<String, Object> item : store.all("majors")) {
            if (id != null && id.equals(Values.longVal(item, "id"))) {
                continue;
            }
            if (collegeId.equals(Values.longVal(item, "collegeId"))
                    && name.equalsIgnoreCase(Values.str(item, "name"))) {
                throw ApiException.conflict("该学院下专业名称已存在");
            }
            if (code.equalsIgnoreCase(Values.str(item, "code"))) {
                throw ApiException.conflict("专业代码已存在");
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        if (id != null) {
            row.put("id", id);
        }
        row.put("collegeId", collegeId);
        row.put("name", name);
        row.put("code", code);
        row.put("status", Values.intVal(body, "status", 1));
        Map<String, Object> saved = store.upsert("majors", row);
        if (Values.str(saved, "createTime") == null) {
            saved.put("createTime", ApiStore.now());
        }
        store.persist();
        return saved;
    }
}
