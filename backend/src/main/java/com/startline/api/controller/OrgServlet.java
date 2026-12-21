package com.startline.api.controller;

import com.startline.api.common.ApiException;
import com.startline.api.common.BaseApiServlet;
import com.startline.api.entity.College;
import com.startline.api.entity.Major;
import com.startline.api.service.OrgService;
import com.startline.api.service.impl.OrgServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 公开组织接口：注册页的学院 / 专业下拉框。 */
@WebServlet(urlPatterns = {"/org/colleges", "/org/majors"})
public class OrgServlet extends BaseApiServlet {

    private final OrgService orgService = new OrgServiceImpl();

    @Override
    protected void route(HttpServletRequest req, HttpServletResponse resp, String method, String path)
            throws IOException {
        if (!"GET".equals(method)) {
            throw ApiException.badRequest("不支持的请求方法");
        }
        switch (path) {
            case "/org/colleges" -> {
                List<Map<String, Object>> list = new ArrayList<>();
                for (College college : orgService.listColleges()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", college.getId());
                    item.put("name", college.getName());
                    item.put("code", college.getCode());
                    list.add(item);
                }
                ok(resp, listOf(list));
            }
            case "/org/majors" -> {
                Long collegeId = ValuesParser.longValue(param(req, "collegeId"));
                if (collegeId == null || collegeId <= 0) {
                    throw ApiException.badRequest("请选择学院");
                }
                List<Map<String, Object>> list = new ArrayList<>();
                for (Major major : orgService.listMajors(collegeId)) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", major.getId());
                    item.put("collegeId", major.getCollegeId());
                    item.put("name", major.getName());
                    item.put("code", major.getCode());
                    list.add(item);
                }
                ok(resp, listOf(list));
            }
            default -> throw ApiException.notFound("接口不存在");
        }
    }

    private static final class ValuesParser {
        private ValuesParser() {
        }

        static Long longValue(String text) {
            if (text == null || text.isBlank()) {
                return null;
            }
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }
}
