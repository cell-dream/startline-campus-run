package com.startline.api.util;

import com.startline.api.common.ApiException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** 极简 .xlsx 读取器：解析 sharedStrings 与第一张工作表，仅用于课程项目导入模板。 */
public final class XlsxReader {

    private XlsxReader() {
    }

    public static List<List<String>> read(InputStream input) {
        Map<Integer, String> shared = new HashMap<>();
        byte[] sheet = null;
        String fallbackSheetName = null;
        byte[] fallbackSheet = null;
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if ("xl/sharedStrings.xml".equals(name)) {
                    readSharedStrings(zip.readAllBytes(), shared);
                } else if ("xl/worksheets/sheet1.xml".equals(name)) {
                    sheet = zip.readAllBytes();
                } else if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml")) {
                    if (fallbackSheet == null || name.compareTo(fallbackSheetName) < 0) {
                        fallbackSheetName = name;
                        fallbackSheet = zip.readAllBytes();
                    }
                }
            }
        } catch (IOException e) {
            throw ApiException.fileInvalid("Excel 文件无法读取，仅支持 .xlsx 格式");
        }
        if (sheet == null) {
            sheet = fallbackSheet;
        }
        if (sheet == null) {
            throw ApiException.fileInvalid("Excel 文件中未找到工作表");
        }
        return parseSheet(sheet, shared);
    }

    private static void readSharedStrings(byte[] xml, Map<Integer, String> shared) {
        try {
            Document doc = parse(xml);
            NodeList list = doc.getElementsByTagNameNS("*", "si");
            for (int i = 0; i < list.getLength(); i++) {
                shared.put(i, textOf((Element) list.item(i)));
            }
        } catch (Exception e) {
            throw ApiException.fileInvalid("Excel 共享字符串解析失败");
        }
    }

    private static List<List<String>> parseSheet(byte[] xml, Map<Integer, String> shared) {
        try {
            Document doc = parse(xml);
            List<List<String>> rows = new ArrayList<>();
            NodeList rowNodes = doc.getElementsByTagNameNS("*", "row");
            for (int r = 0; r < rowNodes.getLength(); r++) {
                Element rowEl = (Element) rowNodes.item(r);
                List<String> cells = new ArrayList<>();
                NodeList cellNodes = rowEl.getElementsByTagNameNS("*", "c");
                int nextCol = 0;
                for (int c = 0; c < cellNodes.getLength(); c++) {
                    Element cell = (Element) cellNodes.item(c);
                    int col = columnIndex(cell.getAttribute("r"));
                    if (col < 0) {
                        col = nextCol;
                    }
                    while (cells.size() < col) {
                        cells.add("");
                    }
                    String value = cellValue(cell, shared);
                    if (cells.size() == col) {
                        cells.add(value);
                    } else {
                        cells.set(col, value);
                    }
                    nextCol = col + 1;
                }
                rows.add(cells);
            }
            return rows;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.fileInvalid("Excel 工作表解析失败");
        }
    }

    private static String cellValue(Element cell, Map<Integer, String> shared) {
        String type = cell.getAttribute("t");
        if ("inlineStr".equals(type)) {
            return textOf(cell);
        }
        NodeList values = cell.getElementsByTagNameNS("*", "v");
        if (values.getLength() == 0) {
            return "";
        }
        String raw = values.item(0).getTextContent() == null ? "" : values.item(0).getTextContent().trim();
        if ("s".equals(type)) {
            try {
                return shared.getOrDefault(Integer.parseInt(raw), "");
            } catch (NumberFormatException e) {
                return "";
            }
        }
        return raw;
    }

    private static String textOf(Element el) {
        NodeList texts = el.getElementsByTagNameNS("*", "t");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < texts.getLength(); i++) {
            Node node = texts.item(i);
            sb.append(node.getTextContent() == null ? "" : node.getTextContent());
        }
        return sb.toString();
    }

    private static int columnIndex(String ref) {
        if (ref == null || ref.isEmpty()) {
            return -1;
        }
        int col = 0;
        int i = 0;
        while (i < ref.length() && Character.isLetter(ref.charAt(i))) {
            col = col * 26 + (Character.toUpperCase(ref.charAt(i)) - 'A' + 1);
            i++;
        }
        return col <= 0 ? -1 : col - 1;
    }

    private static Document parse(byte[] xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
    }
}
