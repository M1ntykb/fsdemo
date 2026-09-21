package com.fsdemo.sheet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SheetDiff {

    private static final String[] TRACKED = {
            "partyA", "projectName", "progress",
            "contractAmt", "completedOutput", "priorSettled", "outputVat",
            "settlePrior", "settleCurrent", "currentVat",
            "unsettledIncome", "prepay", "costUntransferred"
    };

    private SheetDiff() {
    }

    static List<String> describe(List<Map<String, Object>> before, List<Map<String, Object>> after) {
        Map<String, Map<String, Object>> oldById = index(before);
        List<String> out = new ArrayList<>();
        for (Map<String, Object> row : after) {
            String kind = String.valueOf(row.getOrDefault("kind", "DATA"));
            if (!"DATA".equals(kind) && !"UNIT".equals(kind)) {
                continue;
            }
            String id = String.valueOf(row.getOrDefault("id", ""));
            Map<String, Object> old = oldById.get(id);
            if (old == null) {
                out.add(shortId(id) + ":NEW");
                if (out.size() >= 12) {
                    break;
                }
                continue;
            }
            for (String key : TRACKED) {
                if (!same(old.get(key), row.get(key))) {
                    out.add(shortId(id) + "." + key + ":" + clip(old.get(key)) + "->" + clip(row.get(key)));
                    if (out.size() >= 12) {
                        return out;
                    }
                }
            }
        }
        return out;
    }

    private static Map<String, Map<String, Object>> index(List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            Object id = row.get("id");
            if (id != null) {
                map.put(String.valueOf(id), row);
            }
        }
        return map;
    }

    private static boolean same(Object a, Object b) {
        if (blank(a)) {
            return blank(b);
        }
        if (blank(b)) {
            return false;
        }
        BigDecimal na = asNumber(a);
        BigDecimal nb = asNumber(b);
        if (na != null && nb != null) {
            return na.compareTo(nb) == 0;
        }
        return String.valueOf(a).equals(String.valueOf(b));
    }

    private static boolean blank(Object value) {
        return value == null || "".equals(value);
    }

    private static BigDecimal asNumber(Object value) {
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String shortId(String id) {
        if (id.length() <= 8) {
            return id;
        }
        return id.substring(0, 8);
    }

    private static String clip(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        return text.length() <= 16 ? text : text.substring(0, 16);
    }
}
