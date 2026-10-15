package com.fsdemo.sheet;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 项目编号在每个经营单位的台账内、按年度分别流水。形式 {@code 2026-001}。
 * 已有编号保留。年度取签订时间、完工时间、该项目最早明细账期年，都没有再用调用方给的年度。
 */
public final class ProjectNumbers {

    public static final String KEY = "projectNo";

    private static final Pattern LEADING_YEAR = Pattern.compile("(?:19|20)\\d{2}");
    private static final Pattern NUMBERED = Pattern.compile("^(\\d{4})-(\\d{1,6})$");
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private ProjectNumbers() {
    }

    public static int clockYear() {
        return LocalDate.now(SHANGHAI).getYear();
    }

    public static boolean missing(List<Map<String, Object>> rows) {
        if (rows == null) {
            return false;
        }
        for (Map<String, Object> row : rows) {
            if (!skip(row) && blank(row.get(KEY))) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param firstDetailYear 项目 id → 最早明细账期年
     * @return 是否写了新编号
     */
    public static boolean fill(List<Map<String, Object>> rows, Map<String, Integer> firstDetailYear, int fallbackYear) {
        if (rows == null || rows.isEmpty()) {
            return false;
        }
        Map<String, Integer> used = new HashMap<>();
        for (Map<String, Object> row : rows) {
            int[] parsed = parse(text(row.get(KEY)));
            if (parsed != null) {
                used.merge(String.valueOf(parsed[0]), parsed[1], Math::max);
            }
        }
        boolean changed = false;
        for (Map<String, Object> row : rows) {
            if (skip(row) || !blank(row.get(KEY))) {
                continue;
            }
            String year = yearOf(row, firstDetailYear, fallbackYear);
            int serial = used.getOrDefault(year, 0) + 1;
            used.put(year, serial);
            row.put(KEY, year + "-" + String.format("%03d", serial));
            changed = true;
        }
        return changed;
    }

    static String yearOf(Map<String, Object> row, Map<String, Integer> firstDetailYear, int fallbackYear) {
        String signed = leadingYear(text(row.get("signDate")));
        if (signed != null) {
            return signed;
        }
        String completed = leadingYear(text(row.get("completeDate")));
        if (completed != null) {
            return completed;
        }
        String id = text(row.get("id"));
        if (!id.isEmpty() && firstDetailYear != null) {
            Integer linked = firstDetailYear.get(id);
            if (linked != null && linked >= 1900 && linked <= 2100) {
                return String.valueOf(linked);
            }
        }
        if (fallbackYear >= 1900 && fallbackYear <= 2100) {
            return String.valueOf(fallbackYear);
        }
        return String.valueOf(clockYear());
    }

    private static boolean skip(Map<String, Object> row) {
        if (row == null) {
            return true;
        }
        String kind = text(row.get("kind"));
        if ("TOTAL".equals(kind) || "SUBTOTAL".equals(kind) || "UNIT".equals(kind)) {
            return true;
        }
        if (ProjectContracts.isSampleRow(row)) {
            return true;
        }
        return text(row.get("projectName")).isEmpty() && text(row.get("partyA")).isEmpty();
    }

    private static int[] parse(String raw) {
        if (raw.isEmpty()) {
            return null;
        }
        Matcher matcher = NUMBERED.matcher(raw.trim());
        if (!matcher.matches()) {
            return null;
        }
        return new int[]{Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))};
    }

    static String leadingYear(String raw) {
        if (raw.isEmpty()) {
            return null;
        }
        Matcher matcher = LEADING_YEAR.matcher(raw);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group();
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static boolean blank(Object value) {
        return text(value).isEmpty();
    }
}
