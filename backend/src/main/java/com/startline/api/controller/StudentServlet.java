package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.ApiUtil;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.UploadUtil;
import com.startline.api.common.Values;
import com.startline.api.common.XlsxUtil;
import com.startline.api.store.ApiStore;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 学生管理接口：列表、新增/编辑、启停、批量导入与模板下载。 */
@WebServlet(urlPatterns = {"/admin/students", "/admin/students/save", "/admin/students/status",
        "/admin/students/import", "/admin/students/import/template"})
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class StudentServlet extends BaseApiServlet {

    private static final String DEFAULT_PASSWORD = "123456";

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        switch (path) {
            case "/admin/students" -> {
                require(method.equals("GET"), "不支持的请求方法");
                ok(resp, listStudents(req));
            }
            case "/admin/students/save" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, saveStudent(req));
            }
            case "/admin/students/status" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, updateStatus(req));
            }
            case "/admin/students/import" -> {
                require(method.equals("POST"), "不支持的请求方法");
                ok(resp, importStudents(req));
            }
            case "/admin/students/import/template" -> {
                require(method.equals("GET"), "不支持的请求方法");
                downloadTemplate(resp);
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private Map<String, Object> listStudents(HttpServletRequest req) {
        ApiStore store = ApiStore.get();
        String keyword = param(req, "keyword");
        String collegeId = param(req, "collegeId");
        String majorId = param(req, "majorId");
        String status = param(req, "status");
        List<Map<String, Object>> rows = ApiUtil.filter(store.all("users"), row ->
                Values.intVal(row, "role", 0) == 0
                        && ApiUtil.equalsValue(collegeId, row.get("collegeId"))
                        && ApiUtil.equalsValue(majorId, row.get("majorId"))
                        && ApiUtil.equalsValue(status, row.get("status"))
                        && ApiUtil.matchesKeyword(keyword, row.get("realName"), row.get("studentNo"),
                        row.get("username"), row.get("phone")));
        rows.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
        List<Map<String, Object>> views = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            views.add(store.userView(row));
        }
        return pageOf(req, views);
    }

    private Map<String, Object> saveStudent(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        String username = Values.str(body, "username", "");
        String realName = Values.str(body, "realName", "");
        String studentNo = Values.str(body, "studentNo", "");
        Long collegeId = Values.longVal(body, "collegeId");
        Long majorId = Values.longVal(body, "majorId");
        String className = Values.str(body, "className", "");
        String phone = Values.str(body, "phone", "");
        if (username.length() < 4 || username.length() > 20) {
            throw ApiException.badRequest("登录账号长度为 4-20 位");
        }
        if (realName.isEmpty()) {
            throw ApiException.badRequest("请输入学生姓名");
        }
        if (!studentNo.matches("[A-Za-z0-9]{4,20}")) {
            throw ApiException.badRequest("学号为 4-20 位数字或字母");
        }
        if (collegeId == null || majorId == null) {
            throw ApiException.badRequest("请选择学院与专业");
        }
        if (className.isEmpty()) {
            throw ApiException.badRequest("请输入班级");
        }
        if (!phone.isEmpty() && !phone.matches("1\\d{10}")) {
            throw ApiException.badRequest("手机号格式不正确");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> college = store.find("colleges", collegeId);
        Map<String, Object> major = store.find("majors", majorId);
        if (college == null) {
            throw ApiException.badRequest("学院不存在");
        }
        if (major == null || !collegeId.equals(Values.longVal(major, "collegeId"))) {
            throw ApiException.badRequest("专业不存在或不属于所选学院");
        }
        Long id = Values.longVal(body, "id");
        Map<String, Object> existing = id == null ? null : store.find("users", id);
        if (id != null && (existing == null || Values.intVal(existing, "role", 0) != 0)) {
            throw ApiException.notFound("学生不存在");
        }
        for (Map<String, Object> item : store.all("users")) {
            if (existing != null && existing == item) {
                continue;
            }
            if (username.equalsIgnoreCase(Values.str(item, "username"))) {
                throw ApiException.conflict("登录账号已存在");
            }
            if (studentNo.equalsIgnoreCase(Values.str(item, "studentNo"))) {
                throw ApiException.conflict("学号已存在");
            }
        }
        Map<String, Object> row = existing == null ? new LinkedHashMap<>() : existing;
        int gender = Values.intVal(body, "gender", 1);
        if (gender < 0 || gender > 2) {
            throw ApiException.badRequest("性别不合法");
        }
        row.put("username", username);
        row.put("realName", realName.trim());
        row.put("studentNo", studentNo);
        row.put("gender", gender);
        row.put("collegeId", collegeId);
        row.put("majorId", majorId);
        row.put("className", className.trim());
        row.put("phone", phone);
        String password = Values.str(body, "password", "");
        if (existing == null) {
            if (password.isBlank()) {
                password = DEFAULT_PASSWORD;
            }
            if (password.length() < 6 || password.length() > 32) {
                throw ApiException.badRequest("密码长度为 6-32 位");
            }
            String salt = newSalt();
            row.put("salt", salt);
            row.put("password", ApiStore.hashPassword(salt, password));
            row.put("role", 0);
            row.put("status", Values.intVal(body, "status", 1));
            row.put("avatar", null);
            row.put("lastLoginTime", null);
            row.put("createTime", ApiStore.now());
            row = store.add("users", row);
        } else if (!password.isBlank()) {
            if (password.length() < 6 || password.length() > 32) {
                throw ApiException.badRequest("密码长度为 6-32 位");
            }
            String salt = newSalt();
            row.put("salt", salt);
            row.put("password", ApiStore.hashPassword(salt, password));
        }
        row.put("updateTime", ApiStore.now());
        store.persist();
        Map<String, Object> view = store.userView(row);
        view.put("defaultPassword", existing == null && Values.str(body, "password", "").isBlank()
                ? DEFAULT_PASSWORD : null);
        return view;
    }

    private Map<String, Object> updateStatus(HttpServletRequest req) throws IOException {
        Map<String, Object> body = body(req);
        Long id = Values.longVal(body, "id");
        Integer status = Values.intVal(body, "status");
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw ApiException.badRequest("参数不合法");
        }
        ApiStore store = ApiStore.get();
        Map<String, Object> user = store.find("users", id);
        if (user == null || Values.intVal(user, "role", 0) != 0) {
            throw ApiException.notFound("学生不存在");
        }
        user.put("status", status);
        user.put("updateTime", ApiStore.now());
        store.persist();
        return store.userView(user);
    }

    private Map<String, Object> importStudents(HttpServletRequest req) throws IOException {
        ApiStore store = ApiStore.get();
        try {
            Part part = req.getPart("file");
            List<List<String>> rows = UploadUtil.readRows(part);
            if (rows.isEmpty()) {
                throw ApiException.badRequest("导入文件为空");
            }
            List<String> header = rows.get(0);
            int noCol = UploadUtil.headerIndex(header, "学号", "studentNo");
            int nameCol = UploadUtil.headerIndex(header, "姓名", "realName");
            int genderCol = UploadUtil.headerIndex(header, "性别", "gender");
            int collegeCol = UploadUtil.headerIndex(header, "学院", "college");
            int majorCol = UploadUtil.headerIndex(header, "专业", "major");
            int classCol = UploadUtil.headerIndex(header, "班级", "class");
            int phoneCol = UploadUtil.headerIndex(header, "手机号", "手机", "电话", "phone");
            int usernameCol = UploadUtil.headerIndex(header, "账号", "用户名", "username");
            if (noCol < 0) {
                noCol = 0;
                nameCol = 1;
                genderCol = 2;
                collegeCol = 3;
                majorCol = 4;
                classCol = 5;
                phoneCol = 6;
                usernameCol = 7;
            }
            List<Map<String, Object>> failures = new ArrayList<>();
            int success = 0;
            int total = Math.max(0, rows.size() - 1);
            for (int i = 1; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                String studentNo = UploadUtil.cell(row, noCol);
                String realName = UploadUtil.cell(row, nameCol);
                String collegeName = UploadUtil.cell(row, collegeCol);
                String majorName = UploadUtil.cell(row, majorCol);
                if (studentNo.isEmpty() || realName.isEmpty()) {
                    failures.add(failure(i + 1, "学号或姓名为空"));
                    continue;
                }
                Map<String, Object> college = findBy(store, "colleges", "name", collegeName);
                if (college == null) {
                    failures.add(failure(i + 1, "学院不存在：" + collegeName));
                    continue;
                }
                Long collegeId = Values.longVal(college, "id");
                Map<String, Object> major = null;
                for (Map<String, Object> item : store.all("majors")) {
                    if (majorName.equals(Values.str(item, "name"))
                            && collegeId.equals(Values.longVal(item, "collegeId"))) {
                        major = item;
                        break;
                    }
                }
                if (major == null) {
                    failures.add(failure(i + 1, "专业不存在：" + collegeName + " / " + majorName));
                    continue;
                }
                String username = UploadUtil.cell(row, usernameCol);
                if (username.isEmpty()) {
                    username = studentNo;
                }
                if (store.findBy("users", "username", username) != null) {
                    failures.add(failure(i + 1, "登录账号已存在：" + username));
                    continue;
                }
                if (store.findBy("users", "studentNo", studentNo) != null) {
                    failures.add(failure(i + 1, "学号已存在：" + studentNo));
                    continue;
                }
                String genderText = UploadUtil.cell(row, genderCol);
                int gender;
                if ("男".equals(genderText)) {
                    gender = 1;
                } else if ("女".equals(genderText)) {
                    gender = 2;
                } else {
                    Double genderNumber = ApiUtil.number(genderText);
                    gender = genderNumber == null ? 1 : (int) Math.round(genderNumber);
                }
                String salt = newSalt();
                Map<String, Object> user = new LinkedHashMap<>();
                user.put("username", username);
                user.put("password", ApiStore.hashPassword(salt, DEFAULT_PASSWORD));
                user.put("salt", salt);
                user.put("realName", realName);
                user.put("studentNo", studentNo);
                user.put("gender", gender);
                user.put("collegeId", collegeId);
                user.put("majorId", Values.longVal(major, "id"));
                user.put("className", UploadUtil.cell(row, classCol));
                user.put("phone", UploadUtil.cell(row, phoneCol));
                user.put("avatar", null);
                user.put("role", 0);
                user.put("status", 1);
                user.put("lastLoginTime", null);
                user.put("createTime", ApiStore.now());
                store.add("users", user);
                success++;
            }
            store.persist();
            Map<String, Object> receipt = new LinkedHashMap<>();
            receipt.put("total", total);
            receipt.put("success", success);
            receipt.put("failures", failures);
            return receipt;
        } catch (ServletException e) {
            throw ApiException.badRequest("请使用 multipart/form-data 上传文件");
        }
    }

    private Map<String, Object> findBy(ApiStore store, String collection, String key, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (Map<String, Object> item : store.all(collection)) {
            if (value.equals(Values.str(item, key))) {
                return item;
            }
        }
        return null;
    }

    private Map<String, Object> failure(int row, String reason) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("row", row);
        item.put("reason", reason);
        return item;
    }

    private void downloadTemplate(HttpServletResponse resp) throws IOException {
        byte[] bytes = XlsxUtil.writeTemplate(
                List.of("学号", "姓名", "性别", "学院", "专业", "班级", "手机号", "账号"),
                List.of(List.of("20250105", "示例学生", "男", "计算机学院", "软件工程", "软件2301",
                        "13800138005", "20250105")));
        String filename = URLEncoder.encode("学生导入模板.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        resp.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + filename);
        resp.setContentLength(bytes.length);
        resp.getOutputStream().write(bytes);
    }

    private String newSalt() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
