package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** 内置附表的权威口径。已有列号不要改。新建附表走 {@link PerfAnnexTemplate}。 */
public final class PerfAnnexMath {

    private PerfAnnexMath() {
    }

    public static void apply(PerfAnnexSheet sheet, Map<String, Object> row) {
        switch (sheet) {
            case RESEARCH -> put(row, "c09", sub(num(row.get("c06")), num(row.get("c08"))));
            case ASSET -> put(row, "c12", sub(num(row.get("c10")), num(row.get("c11"))));
            case WAGE_ENT, WAGE_INST -> put(row, "c26", sumRange(row, 4, 25));
            case SOCIAL_ENT, SOCIAL_INST -> put(row, "c31", add(num(row.get("c29")), num(row.get("c30"))));
            case PROFIT_FEE -> {
                put(row, "c09", sumKeys(row, "c06", "c07", "c08"));
                put(row, "c13", sumKeys(row, "c10", "c11", "c12"));
            }
            case SELFFUND, OFFBOOK, AR, PREPAY -> {
            }
            default -> {
                PerfAnnexSheet unexpected = sheet;
                throw new IllegalStateException("未知附表 " + unexpected);
            }
        }
    }

    public static String totalKey(PerfAnnexSheet sheet) {
        return switch (sheet) {
            case PROFIT_FEE -> "c04";
            case RESEARCH -> "c09";
            case SELFFUND -> "c04";
            case ASSET -> "c27";
            case OFFBOOK -> "c04";
            case AR -> "c14";
            case PREPAY -> "c15";
            case WAGE_ENT, WAGE_INST -> "c26";
            case SOCIAL_ENT, SOCIAL_INST -> "c31";
        };
    }

    private static BigDecimal sumKeys(Map<String, Object> row, String... keys) {
        BigDecimal sum = BigDecimal.ZERO;
        boolean any = false;
        for (String key : keys) {
            BigDecimal value = num(row.get(key));
            if (value != null) {
                sum = sum.add(value);
                any = true;
            }
        }
        return any ? money(sum) : null;
    }

    private static BigDecimal sumRange(Map<String, Object> row, int from, int to) {
        BigDecimal sum = BigDecimal.ZERO;
        boolean any = false;
        for (int i = from; i <= to; i++) {
            BigDecimal value = num(row.get(String.format("c%02d", i)));
            if (value != null) {
                sum = sum.add(value);
                any = true;
            }
        }
        return any ? money(sum) : null;
    }

    private static BigDecimal sub(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return null;
        }
        return money(nz(left).subtract(nz(right)));
    }

    private static BigDecimal add(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return null;
        }
        return money(nz(left).add(nz(right)));
    }

    private static void put(Map<String, Object> row, String key, BigDecimal value) {
        if (value == null) {
            row.remove(key);
        } else {
            row.put(key, value);
        }
    }

    private static BigDecimal num(Object value) {
        return PerfJsonRows.money(value);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }
}
