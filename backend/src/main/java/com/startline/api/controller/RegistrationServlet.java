package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.common.Values;
import com.startline.api.service.RegistrationService;
import com.startline.api.service.impl.RegistrationServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 报名与审核接口（12/23 核心业务模块一：提交 → 列表 → 审核 → 状态变化）。 */
@WebServlet(urlPatterns = {"/registrations", "/registrations/*", "/admin/registrations", "/admin/registrations/*"})
public class RegistrationServlet extends BaseApiServlet {

    private static final Pattern CANCEL_PATH = Pattern.compile("^/registrations/(\\d+)/cancel$");
    private static final Pattern DETAIL_PATH = Pattern.compile("^/registrations/(\\d+)$");
    private static final Pattern REVIEW_PATH = Pattern.compile("^/admin/registrations/(\\d+)/review$");
    private static final Pattern CANCEL_REVIEW_PATH = Pattern.compile("^/admin/registrations/(\\d+)/cancel-review$");
    private static final Pattern ADMIN_DETAIL_PATH = Pattern.compile("^/admin/registrations/(\\d+)$");

    private final RegistrationService registrationService = new RegistrationServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (path.startsWith("/admin/") && role(req) != 1) {
            throw ApiException.forbidden("权限不足");
        }
        if ("/registrations".equals(path)) {
            requireMethod(method, "POST");
            ok(resp, registrationService.create(uid(req), body(req)));
            return;
        }
        if ("/registrations/my".equals(path)) {
            requireMethod(method, "GET");
            ok(resp, registrationService.my(uid(req), page(req), size(req), intParam(req, "status"), param(req, "keyword")));
            return;
        }
        Matcher cancel = CANCEL_PATH.matcher(path);
        if (cancel.matches()) {
            requireMethod(method, "POST");
            ok(resp, registrationService.cancel(uid(req), Long.parseLong(cancel.group(1)),
                    Values.str(body(req), "reason")));
            return;
        }
        Matcher detail = DETAIL_PATH.matcher(path);
        if (detail.matches()) {
            requireMethod(method, "GET");
            ok(resp, registrationService.detail(Long.parseLong(detail.group(1)), uid(req), role(req)));
            return;
        }
        Matcher adminDetail = ADMIN_DETAIL_PATH.matcher(path);
        if (adminDetail.matches()) {
            requireMethod(method, "GET");
            ok(resp, registrationService.detail(Long.parseLong(adminDetail.group(1)), uid(req), role(req)));
            return;
        }
        if ("/admin/registrations".equals(path)) {
            requireMethod(method, "GET");
            ok(resp, registrationService.adminPage(longParam(req, "eventId"), longParam(req, "groupId"),
                    intParam(req, "status"), param(req, "keyword"), page(req), size(req)));
            return;
        }
        if ("/admin/registrations/recheck".equals(path)) {
            requireMethod(method, "POST");
            Map<String, Object> body = body(req);
            Long eventId = Values.longVal(body, "eventId");
            if (eventId == null || eventId <= 0) {
                throw ApiException.badRequest("请选择赛事");
            }
            ok(resp, registrationService.recheck(uid(req), eventId));
            return;
        }
        Matcher cancelReview = CANCEL_REVIEW_PATH.matcher(path);
        if (cancelReview.matches()) {
            requireMethod(method, "POST");
            Map<String, Object> body = body(req);
            if (body.get("pass") == null) {
                throw ApiException.badRequest("请选择取消申请审核结果");
            }
            Boolean pass = Values.boolVal(body, "pass", false);
            ok(resp, registrationService.reviewCancel(uid(req), Long.parseLong(cancelReview.group(1)),
                    pass, Values.str(body, "remark")));
            return;
        }
        Matcher review = REVIEW_PATH.matcher(path);
        if (review.matches()) {
            requireMethod(method, "POST");
            Map<String, Object> body = body(req);
            Object rawPass = body.get("pass");
            if (rawPass == null) {
                throw ApiException.badRequest("请选择审核结果");
            }
            Boolean pass = Values.boolVal(body, "pass", false);
            ok(resp, registrationService.review(uid(req), Long.parseLong(review.group(1)), pass,
                    Values.str(body, "remark")));
            return;
        }
        throw ApiException.notFound("接口不存在");
    }

    private static void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw ApiException.badRequest("不支持的请求方法");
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
