package com.startline.api.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** 业务通用工具：筛选、排序、时间解析、CSV 转义与分页包装。 */
public final class ApiUtil {

    private static final DateTimeFormatter SPACE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ISO_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private ApiUtil() {
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    public static boolean matchesKeyword(String keyword, Object... values) {
        if (!hasText(keyword)) {
            return true;
        }
        for (Object value : values) {
            if (Values.containsIgnoreCase(value, keyword)) {
                return true;
            }
        }
        return false;
    }

    public static boolean equalsValue(Object filter, Object value) {
        if (filter == null || String.valueOf(filter).isBlank()) {
            return true;
        }
        if (value == null) {
            return false;
        }
        return String.valueOf(filter).trim().equals(String.valueOf(value).trim());
    }

    public static <T> List<T> filter(List<T> source, Predicate<T> predicate) {
        List<T> result = new ArrayList<>();
        for (T item : source) {
            if (predicate.test(item)) {
                result.add(item);
            }
        }
        return result;
    }

    public static void sortByIdAsc(List<Map<String, Object>> list) {
        list.sort(Comparator.comparingLong(row -> Values.longVal(row, "id", 0)));
    }

    public static void sortByIdDesc(List<Map<String, Object>> list) {
        list.sort((a, b) -> Long.compare(Values.longVal(b, "id", 0), Values.longVal(a, "id", 0)));
    }

    public static void sortByText(List<Map<String, Object>> list, String key) {
        list.sort(Comparator.comparing(row -> Values.text(row.get(key))));
    }

    public static String today() {
        return LocalDate.now().toString();
    }

    public static String nowText() {
        return LocalDateTime.now().format(SPACE_TIME);
    }

    public static String formatDateTime(LocalDateTime time) {
        return time == null ? null : time.format(SPACE_TIME);
    }

    /** 解析 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-ddTHH:mm:ss，失败返回 null。 */
    public static LocalDateTime parseDateTime(String text) {
        if (!hasText(text)) {
            return null;
        }
        String value = text.trim();
        try {
            return LocalDateTime.parse(value, value.contains("T") ? ISO_TIME : SPACE_TIME);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(value.replace(' ', 'T'), ISO_TIME);
            } catch (DateTimeParseException e) {
                return null;
            }
        }
    }

    public static LocalDate parseDate(String text) {
        if (!hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim().substring(0, Math.min(10, text.trim().length())));
        } catch (DateTimeParseException e) {
            LocalDateTime time = parseDateTime(text);
            return time == null ? null : time.toLocalDate();
        }
    }

    public static String csv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    public static String csvLine(Object... values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(csv(values[i]));
        }
        return sb.append("\r\n").toString();
    }

    public static double round(double value, int scale) {
        double factor = Math.pow(10, scale);
        return Math.round(value * factor) / factor;
    }

    public static Double number(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        String normalized = text.replace("\"", "").replace("”", "").replace("″", "")
                .replace("’", "'").replace("′", "'");
        java.util.regex.Matcher race = java.util.regex.Pattern
                .compile("^(\\d+)[':](\\d{1,2})(?:\\.(\\d{1,2}))?$").matcher(normalized);
        if (race.matches()) {
            double minutes = Double.parseDouble(race.group(1));
            double seconds = Double.parseDouble(race.group(2));
            String fraction = race.group(3);
            double hundredths = fraction == null ? 0 : Double.parseDouble((fraction + "00").substring(0, 2)) / 100.0;
            return round(minutes * 60 + seconds + hundredths, 2);
        }
        if (normalized.contains(":")) {
            String[] parts = normalized.split(":");
            if (parts.length == 2) {
                try {
                    return round(Double.parseDouble(parts[0]) * 60 + Double.parseDouble(parts[1]), 2);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }
        try {
            return Double.parseDouble(normalized);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String raceText(double seconds) {
        long totalHundredths = Math.round(seconds * 100);
        long minutes = totalHundredths / 6000;
        double rest = (totalHundredths % 6000) / 100.0;
        return String.format("%d'%05.2f\"", minutes, rest);
    }
}
