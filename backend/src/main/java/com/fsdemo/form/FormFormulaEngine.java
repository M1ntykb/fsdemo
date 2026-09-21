package com.fsdemo.form;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 动态表单同行公式：只支持 + - * /、括号与 sum(col_a, col_b, ...)。
 */
public final class FormFormulaEngine {

    private static final int SCALE = 8;

    private FormFormulaEngine() {
    }

    public static List<Map<String, Object>> applySheet(List<Map<String, Object>> rows, List<FormColumn> columns) {
        List<Map<String, Object>> data = new ArrayList<>();
        int seq = 1;
        for (Map<String, Object> row : rows == null ? List.<Map<String, Object>>of() : rows) {
            if ("TOTAL".equals(String.valueOf(row.get("kind")))) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>(row);
            if (copy.get("id") == null) {
                copy.put("id", UUID.randomUUID().toString());
            }
            copy.put("kind", "DATA");
            copy.put("seq", seq++);
            applyRow(copy, columns);
            data.add(copy);
        }
        data.add(totalRow(data, columns));
        return data;
    }

    public static void applyRow(Map<String, Object> row, List<FormColumn> columns) {
        for (int pass = 0; pass < 8; pass++) {
            for (FormColumn col : columns) {
                if (col.getFormula() == null || col.getFormula().isBlank()) {
                    continue;
                }
                try {
                    row.put(col.getKey(), eval(col.getFormula(), row));
                } catch (RuntimeException ex) {
                    row.put(col.getKey(), null);
                }
            }
        }
    }

    public static BigDecimal eval(String formula, Map<String, Object> row) {
        return new Parser(formula, row).parse();
    }

    public static void validate(String formula) {
        Map<String, Object> dummy = new LinkedHashMap<>();
        eval(formula, dummy);
    }

    private static Map<String, Object> totalRow(List<Map<String, Object>> data, List<FormColumn> columns) {
        Map<String, Object> total = new LinkedHashMap<>();
        total.put("id", "total");
        total.put("kind", "TOTAL");
        total.put("seq", data.size() + 1);
        boolean named = false;
        for (FormColumn col : columns) {
            if (!named && "text".equals(col.getInput())) {
                total.put(col.getKey(), "合计");
                named = true;
                continue;
            }
            if (!"number".equals(col.getInput()) && col.getFormula() == null) {
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            boolean any = false;
            for (Map<String, Object> row : data) {
                BigDecimal n = num(row.get(col.getKey()));
                if (n != null) {
                    sum = sum.add(n);
                    any = true;
                }
            }
            total.put(col.getKey(), any ? sum : null);
        }
        return total;
    }

    static BigDecimal num(Object raw) {
        if (raw == null || "".equals(raw)) {
            return null;
        }
        if (raw instanceof BigDecimal bd) {
            return bd;
        }
        if (raw instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static final class Parser {
        private final String src;
        private final Map<String, Object> row;
        private int pos;

        Parser(String formula, Map<String, Object> row) {
            this.src = formula.replace(" ", "").toLowerCase(Locale.ROOT);
            this.row = row;
        }

        BigDecimal parse() {
            BigDecimal v = expr();
            skip();
            if (pos < src.length()) {
                throw new IllegalArgumentException("公式无法解析");
            }
            return v;
        }

        private BigDecimal expr() {
            BigDecimal v = term();
            while (true) {
                skip();
                if (match('+')) {
                    v = nz(v).add(nz(term()));
                } else if (match('-')) {
                    v = nz(v).subtract(nz(term()));
                } else {
                    return v;
                }
            }
        }

        private BigDecimal term() {
            BigDecimal v = factor();
            while (true) {
                skip();
                if (match('*')) {
                    v = nz(v).multiply(nz(factor()));
                } else if (match('/')) {
                    BigDecimal d = factor();
                    if (d == null || d.compareTo(BigDecimal.ZERO) == 0) {
                        return null;
                    }
                    v = nz(v).divide(d, SCALE, RoundingMode.HALF_UP);
                } else {
                    return v;
                }
            }
        }

        private BigDecimal factor() {
            skip();
            if (match('(')) {
                BigDecimal v = expr();
                if (!match(')')) {
                    throw new IllegalArgumentException("缺少右括号");
                }
                return v;
            }
            if (match('-')) {
                BigDecimal v = factor();
                return v == null ? null : v.negate();
            }
            if (src.startsWith("sum(", pos)) {
                pos += 4;
                BigDecimal acc = BigDecimal.ZERO;
                boolean any = false;
                while (true) {
                    skip();
                    BigDecimal n = factor();
                    if (n != null) {
                        acc = acc.add(n);
                        any = true;
                    }
                    skip();
                    if (match(',')) {
                        continue;
                    }
                    if (!match(')')) {
                        throw new IllegalArgumentException("sum 缺少右括号");
                    }
                    return any ? acc : BigDecimal.ZERO;
                }
            }
            if (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                int start = pos;
                while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
                    pos++;
                }
                return new BigDecimal(src.substring(start, pos));
            }
            if (src.startsWith("col_", pos)) {
                int start = pos;
                pos += 4;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
                return num(row.get(src.substring(start, pos)));
            }
            throw new IllegalArgumentException("公式无法解析");
        }

        private void skip() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        private boolean match(char c) {
            skip();
            if (pos < src.length() && src.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        private static BigDecimal nz(BigDecimal v) {
            return v == null ? BigDecimal.ZERO : v;
        }
    }
}
