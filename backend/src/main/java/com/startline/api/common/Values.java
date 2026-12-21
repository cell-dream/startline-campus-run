package com.startline.api.common;

import java.util.List;
import java.util.Map;

/** Map 形式的 JSON 字段读取工具，统一处理数字、布尔与文本类型转换。 */
public final class Values {

    private Values() {
    }

    public static String str(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public static String str(Map<String, Object> map, String key, String defaultValue) {
        String value = str(map, key);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    public static Long longVal(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static long longVal(Map<String, Object> map, String key, long defaultValue) {
        Long value = longVal(map, key);
        return value == null ? defaultValue : value;
    }

    public static Integer intVal(Map<String, Object> map, String key) {
        Long value = longVal(map, key);
        return value == null ? null : value.intValue();
    }

    public static int intVal(Map<String, Object> map, String key, int defaultValue) {
        Long value = longVal(map, key);
        return value == null ? defaultValue : value.intValue();
    }

    public static Double doubleVal(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static double doubleVal(Map<String, Object> map, String key, double defaultValue) {
        Double value = doubleVal(map, key);
        return value == null ? defaultValue : value;
    }

    public static boolean boolVal(Map<String, Object> map, String key, boolean defaultValue) {
        if (map == null || map.get(key) == null) {
            return defaultValue;
        }
        Object value = map.get(key);
        if (value instanceof Boolean b) {
            return b;
        }
        String text = String.valueOf(value).trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }

    public static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    public static boolean containsIgnoreCase(Object value, String keyword) {
        return value != null && keyword != null
                && String.valueOf(value).toLowerCase().contains(keyword.toLowerCase());
    }

    public static boolean in(Object value, Object... candidates) {
        if (value == null) {
            return false;
        }
        for (Object candidate : candidates) {
            if (String.valueOf(value).equals(String.valueOf(candidate))) {
                return true;
            }
        }
        return false;
    }

    public static boolean containsAny(Object value, String... keywords) {
        String text = text(value).toLowerCase();
        if (text.isEmpty()) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    public static List<String> strList(Map<String, Object> map, String key) {
        Object value = map == null ? null : map.get(key);
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
