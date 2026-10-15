package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * 新建附表的声明式公式。库里已有的 10 张内置附表仍只走 {@link PerfAnnexMath}。
 */
public final class PerfAnnexTemplate {

    private PerfAnnexTemplate() {
    }

    public enum Op {
        ADD,
        SUB,
        SUM_RANGE
    }

    public record Formula(String target, Op op, String left, String right, Integer from, Integer to) {
    }

    public static boolean isBuiltin(String sheetCode) {
        if (sheetCode == null || sheetCode.isBlank()) {
            return false;
        }
        try {
            PerfAnnexSheet.parse(sheetCode);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static void apply(String sheetCode, List<Formula> formulas, Map<String, Object> row) {
        if (isBuiltin(sheetCode)) {
            throw new IllegalArgumentException("内置附表仍按原公式计算");
        }
        if (row == null || formulas == null) {
            return;
        }
        for (Formula formula : formulas) {
            if (formula == null || formula.target() == null || formula.target().isBlank() || formula.op() == null) {
                throw new IllegalArgumentException("附表公式不完整");
            }
            BigDecimal value = eval(formula, row);
            if (value == null) {
                row.remove(formula.target());
            } else {
                row.put(formula.target(), value);
            }
        }
    }

    private static BigDecimal eval(Formula formula, Map<String, Object> row) {
        return switch (formula.op()) {
            case ADD -> add(num(row.get(formula.left())), num(row.get(formula.right())));
            case SUB -> sub(num(row.get(formula.left())), num(row.get(formula.right())));
            case SUM_RANGE -> sumRange(row, formula.from(), formula.to());
        };
    }

    private static BigDecimal sumRange(Map<String, Object> row, Integer from, Integer to) {
        if (from == null || to == null || from > to) {
            throw new IllegalArgumentException("附表合计区间不正确");
        }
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
