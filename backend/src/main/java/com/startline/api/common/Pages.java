package com.startline.api.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SQL 分页结果包装：{page,size,total,pages,list}，与 docs/api.md 分页契约一致。 */
public final class Pages {

    private Pages() {
    }

    public static Map<String, Object> of(int page, int size, long total, List<Map<String, Object>> list) {
        int current = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 100);
        long safeTotal = Math.max(total, 0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("page", current);
        data.put("size", pageSize);
        data.put("total", safeTotal);
        data.put("pages", safeTotal == 0 ? 0 : (safeTotal + pageSize - 1) / pageSize);
        data.put("list", list == null ? new ArrayList<>() : list);
        return data;
    }
}
