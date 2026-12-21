package com.startline.api.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 统一响应格式 {code,msg,data} 与 JSON 读写工具。 */
public final class ApiResponse {

    public static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private ApiResponse() {
    }

    public static Map<String, Object> body(int code, String msg, Object data) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("msg", msg);
        body.put("data", data);
        return body;
    }

    public static void write(HttpServletResponse resp, int httpStatus, int code, String msg, Object data)
            throws IOException {
        resp.setStatus(httpStatus);
        resp.setContentType("application/json;charset=UTF-8");
        MAPPER.writeValue(resp.getWriter(), body(code, msg, data));
    }

    public static void ok(HttpServletResponse resp, Object data) throws IOException {
        write(resp, 200, 0, "ok", data);
    }

    public static void fail(HttpServletResponse resp, int httpStatus, int code, String msg) throws IOException {
        write(resp, httpStatus, code, msg, null);
    }

    public static Map<String, Object> readJson(HttpServletRequest req) throws IOException {
        byte[] bytes = req.getInputStream().readAllBytes();
        if (bytes.length == 0) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> body = MAPPER.readValue(bytes, MAP_TYPE);
        return body == null ? new LinkedHashMap<>() : body;
    }

    public static Map<String, Object> page(List<Map<String, Object>> all, int page, int size) {
        int current = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 100);
        int total = all.size();
        int from = Math.min((current - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", current);
        result.put("size", pageSize);
        result.put("total", total);
        result.put("pages", total == 0 ? 0 : (total + pageSize - 1) / pageSize);
        result.put("list", new ArrayList<>(all.subList(from, to)));
        return result;
    }

    public static List<Map<String, Object>> listData(List<Map<String, Object>> list) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", list.size());
        result.put("page", 1);
        result.put("size", Math.max(list.size(), 1));
        result.put("pages", list.isEmpty() ? 0 : 1);
        return Collections.singletonList(result);
    }
}
