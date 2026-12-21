package com.startline.api.common;

import jakarta.servlet.http.Part;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 上传文件解析工具：支持 .xlsx 与 .csv，供批量导入接口复用。 */
public final class UploadUtil {

    private UploadUtil() {
    }

    public static List<List<String>> readRows(Part part) {
        if (part == null || part.getSize() == 0) {
            throw ApiException.badRequest("请选择要导入的文件");
        }
        String filename = part.getSubmittedFileName() == null ? "" : part.getSubmittedFileName().toLowerCase();
        try {
            byte[] bytes = part.getInputStream().readAllBytes();
            if (filename.endsWith(".xlsx")) {
                return XlsxUtil.read(new ByteArrayInputStream(bytes));
            }
            if (filename.endsWith(".csv") || filename.endsWith(".txt")) {
                return parseCsv(new String(bytes, StandardCharsets.UTF_8));
            }
            if (filename.endsWith(".xls")) {
                throw ApiException.badRequest("仅支持 .xlsx 或 .csv 格式，请将文件另存为 .xlsx 后重试");
            }
            throw ApiException.badRequest("仅支持 .xlsx 或 .csv 格式");
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw ApiException.badRequest("文件解析失败：" + e.getMessage());
        }
    }

    public static String cell(List<String> row, int index) {
        if (row == null || index < 0 || index >= row.size() || row.get(index) == null) {
            return "";
        }
        return row.get(index).trim();
    }

    public static int headerIndex(List<String> header, String... names) {
        for (int i = 0; i < header.size(); i++) {
            String cell = header.get(i) == null ? "" : header.get(i).trim().toLowerCase();
            for (String name : names) {
                if (cell.equals(name.toLowerCase()) || cell.contains(name.toLowerCase())) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return rows;
        }
        String content = text.startsWith("\ufeff") ? text.substring(1) : text;
        List<String> current = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                current.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') {
                    i++;
                }
                current.add(cell.toString());
                cell.setLength(0);
                if (!(current.size() == 1 && current.get(0).isBlank())) {
                    rows.add(new ArrayList<>(current));
                }
                current.clear();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !current.isEmpty()) {
            current.add(cell.toString());
            if (!(current.size() == 1 && current.get(0).isBlank())) {
                rows.add(new ArrayList<>(current));
            }
        }
        return rows;
    }
}
