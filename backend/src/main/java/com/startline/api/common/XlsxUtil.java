package com.startline.api.common;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * 轻量 Excel(xlsx) 读写工具：仅依赖 JDK 自带的 ZIP + DOM 解析。
 * 读取第一个工作表（支持 inlineStr / sharedStrings / 数值），写出模板文件。
 */
public final class XlsxUtil {

    private XlsxUtil() {
    }

    public static List<List<String>> read(InputStream in) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    entries.put(entry.getName().replace('\\', '/'), zip.readAllBytes());
                }
            }
        }
        byte[] sheet = entries.get("xl/worksheets/sheet1.xml");
        if (sheet == null) {
            throw new IOException("Excel 文件缺少工作表 sheet1");
        }
        List<String> shared = readSharedStrings(entries.get("xl/sharedStrings.xml"));
        Document sheetDoc;
        try {
            sheetDoc = parse(sheet);
        } catch (Exception e) {
            throw new IOException("Excel 工作表解析失败", e);
        }
        List<List<String>> rows = new ArrayList<>();
        NodeList rowNodes = sheetDoc.getElementsByTagName("row");
        for (int i = 0; i < rowNodes.getLength(); i++) {
            Element rowEl = (Element) rowNodes.item(i);
            NodeList cells = rowEl.getElementsByTagName("c");
            List<String> values = new ArrayList<>();
            int position = 0;
            for (int j = 0; j < cells.getLength(); j++) {
                Element cell = (Element) cells.item(j);
                String ref = cell.getAttribute("r");
                int column = columnIndex(ref);
                while (position < column) {
                    values.add("");
                    position++;
                }
                values.add(cellText(cell, shared));
                position = column + 1;
            }
            if (!values.isEmpty()) {
                rows.add(values);
            }
        }
        return rows;
    }

    private static List<String> readSharedStrings(byte[] data) {
        List<String> result = new ArrayList<>();
        if (data == null) {
            return result;
        }
        try {
            Document doc = parse(data);
            NodeList items = doc.getElementsByTagName("si");
            for (int i = 0; i < items.getLength(); i++) {
                result.add(textContent(items.item(i)));
            }
        } catch (Exception ignored) {
            // 无共享字符串表时忽略
        }
        return result;
    }

    private static String cellText(Element cell, List<String> shared) {
        String type = cell.getAttribute("t");
        if ("inlineStr".equals(type)) {
            NodeList is = cell.getElementsByTagName("t");
            return is.getLength() > 0 ? is.item(0).getTextContent() : "";
        }
        NodeList valueNodes = cell.getElementsByTagName("v");
        String raw = valueNodes.getLength() > 0 ? valueNodes.item(0).getTextContent() : "";
        if ("s".equals(type)) {
            try {
                int index = Integer.parseInt(raw.trim());
                return index >= 0 && index < shared.size() ? shared.get(index) : "";
            } catch (NumberFormatException e) {
                return "";
            }
        }
        return raw == null ? "" : raw.trim();
    }

    private static String textContent(Node node) {
        if (!(node instanceof Element element)) {
            return node == null ? "" : node.getTextContent();
        }
        NodeList texts = element.getElementsByTagName("t");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < texts.getLength(); i++) {
            sb.append(texts.item(i).getTextContent());
        }
        return sb.toString();
    }

    private static Document parse(byte[] data) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(data));
    }

    private static int columnIndex(String ref) {
        int index = 0;
        if (ref == null) {
            return 0;
        }
        for (int i = 0; i < ref.length(); i++) {
            char c = ref.charAt(i);
            if (c >= 'A' && c <= 'Z') {
                index = index * 26 + (c - 'A' + 1);
            } else {
                break;
            }
        }
        return Math.max(0, index - 1);
    }

    public static byte[] writeTemplate(List<String> headers, List<List<String>> sampleRows) throws IOException {
        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        List<List<String>> allRows = new ArrayList<>();
        allRows.add(headers);
        if (sampleRows != null) {
            allRows.addAll(sampleRows);
        }
        for (int r = 0; r < allRows.size(); r++) {
            sheet.append("<row r=\"").append(r + 1).append("\">");
            List<String> row = allRows.get(r);
            for (int c = 0; c < row.size(); c++) {
                String ref = columnName(c) + (r + 1);
                String value = row.get(c) == null ? "" : row.get(c);
                sheet.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                        .append(escapeXml(value)).append("</t></is></c>");
            }
            sheet.append("</row>");
        }
        sheet.append("</sheetData></worksheet>");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            put(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "</Types>");
            put(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        }
        return out.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String columnName(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index + 1;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
