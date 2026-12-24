package com.startline.api.util;

import com.startline.api.common.ApiException;
import com.startline.api.common.Values;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** 请求参数里的日期时间解析：兼容 yyyy-MM-dd HH:mm:ss、ISO T 格式和纯日期。 */
public final class DateTimeUtil {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private DateTimeUtil() {
    }

    public static Timestamp parseDateTime(Map<String, Object> body, String key, String label, boolean required) {
        String raw = Values.str(body, key);
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw ApiException.badRequest("请填写" + label);
            }
            return null;
        }
        String text = raw.trim().replace('T', ' ');
        try {
            if (text.length() == 10) {
                return Timestamp.valueOf(LocalDate.parse(text).atStartOfDay());
            }
            if (text.length() == 16) {
                return Timestamp.valueOf(LocalDateTime.parse(text, MINUTE));
            }
            return Timestamp.valueOf(LocalDateTime.parse(text, DATE_TIME));
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(label + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    /** 把数据库查询结果里的日期时间字符串转为 Timestamp，用于业务时间窗比较。 */
    public static Timestamp timestampOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp ts) {
            return ts;
        }
        String text = String.valueOf(value).trim().replace('T', ' ');
        if (text.isEmpty()) {
            return null;
        }
        try {
            if (text.length() == 10) {
                return Timestamp.valueOf(LocalDate.parse(text).atStartOfDay());
            }
            if (text.length() == 16) {
                return Timestamp.valueOf(LocalDateTime.parse(text, MINUTE));
            }
            return Timestamp.valueOf(LocalDateTime.parse(text, DATE_TIME));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static Date parseDate(Map<String, Object> body, String key, String label, boolean required) {
        String raw = Values.str(body, key);
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw ApiException.badRequest("请填写" + label);
            }
            return null;
        }
        String text = raw.trim();
        try {
            if (text.length() >= 10) {
                return Date.valueOf(LocalDate.parse(text.substring(0, 10)));
            }
            throw new DateTimeParseException("bad", text, 0);
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}
