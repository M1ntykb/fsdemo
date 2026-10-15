package com.fsdemo.common;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 把「UTF-8 被当成 Latin-1 存进来」的中文还原。已经是正常中文的字符串不动。 */
public final class TextEncodingRepair {

    private TextEncodingRepair() {
    }

    public static String repair(String value) {
        if (value == null || value.isEmpty() || !mojibake(value)) {
            return value;
        }
        String fixed = new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
        if (fixed.contains("\uFFFD") || cjk(fixed) <= cjk(value)) {
            return value;
        }
        return fixed;
    }

    public static Map<String, Object> repairMap(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            out.put(entry.getKey(), repairValue(entry.getValue()));
        }
        return out;
    }

    private static Object repairValue(Object value) {
        if (value instanceof String text) {
            return repair(text);
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                out.put(String.valueOf(entry.getKey()), repairValue(entry.getValue()));
            }
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            for (Object item : list) {
                out.add(repairValue(item));
            }
            return out;
        }
        return value;
    }

    private static boolean mojibake(String value) {
        boolean extended = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c > 0xFF) {
                return false;
            }
            if (c >= 0xC0) {
                extended = true;
            }
        }
        return extended;
    }

    private static int cjk(String value) {
        int count = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                count++;
            }
        }
        return count;
    }
}
