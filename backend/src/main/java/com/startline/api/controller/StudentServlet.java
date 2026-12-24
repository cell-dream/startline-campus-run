package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.service.StudentService;
import com.startline.api.service.impl.StudentServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/** 学生管理接口（12/22 通用增删改查模块二）。 */
@WebServlet(urlPatterns = {"/admin/students", "/admin/students/save", "/admin/students/status"})
public class StudentServlet extends BaseApiServlet {

    private final StudentService studentService = new StudentServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        switch (path) {
            case "/admin/students" -> {
                if (!"GET".equals(method)) {
                    throw ApiException.badRequest("不支持的请求方法");
                }
                ok(resp, studentService.page(page(req), size(req), param(req, "keyword"),
                        longParam(req, "collegeId"), longParam(req, "majorId"), intParam(req, "status")));
            }
            case "/admin/students/save" -> {
                if (!"POST".equals(method)) {
                    throw ApiException.badRequest("不支持的请求方法");
                }
                Map<String, Object> body = body(req);
                ok(resp, studentService.save(Values.longVal(body, "id"), body));
            }
            case "/admin/students/status" -> {
                if (!"POST".equals(method)) {
                    throw ApiException.badRequest("不支持的请求方法");
                }
                Map<String, Object> body = body(req);
                Long id = Values.longVal(body, "id");
                Integer status = Values.intVal(body, "status");
                if (id == null || id <= 0) {
                    throw ApiException.badRequest("学生 ID 不合法");
                }
                if (status == null) {
                    throw ApiException.badRequest("请选择学生状态");
                }
                ok(resp, studentService.changeStatus(id, status));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private static Integer intParam(HttpServletRequest req, String name) {
        String raw = req.getParameter(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("查询参数不合法");
        }
    }

    private static Long longParam(HttpServletRequest req, String name) {
        String raw = req.getParameter(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("查询参数不合法");
        }
    }
}
