package com.fsdemo.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 测算表口诀：8=9+10，14=15+16=4-5-6-8-11，17=SUM(18:22)，25=17/14，26=27+28=13+16。
 */
public final class MeasureFormulas {

    private MeasureFormulas() {
    }

    public static Map<String, Object> applyRow(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(row);
        BigDecimal settlePrior = num(out.get("settlePrior"));
        BigDecimal settleCurrent = num(out.get("settleCurrent"));
        BigDecimal settleSubtotal = settlePrior.add(settleCurrent);
        out.put("settleSubtotal", settleSubtotal);

        BigDecimal completed = num(out.get("completedOutput"));
        BigDecimal priorSettled = num(out.get("priorSettled"));
        BigDecimal outputVat = num(out.get("outputVat"));
        BigDecimal currentVat = num(out.get("currentVat"));
        BigDecimal unsettledIncome = completed
                .subtract(priorSettled)
                .subtract(outputVat)
                .subtract(settleSubtotal)
                .subtract(currentVat);
        out.put("unsettledIncome", unsettledIncome);

        BigDecimal prepay = num(out.get("prepay"));
        out.put("unsettledAr", unsettledIncome.subtract(prepay));

        BigDecimal costSum = num(out.get("constSite"))
                .add(num(out.get("prepaid")))
                .add(num(out.get("revolving")))
                .add(num(out.get("offBookPay")))
                .add(num(out.get("estCost")));
        out.put("costUntransferred", costSum);

        if (unsettledIncome.compareTo(BigDecimal.ZERO) == 0) {
            out.put("costRate", null);
        } else {
            out.put("costRate", costSum.divide(unsettledIncome, 4, RoundingMode.HALF_UP));
        }

        BigDecimal arDue = num(out.get("arDue"));
        BigDecimal arUndue = num(out.get("arUndue"));
        out.put("arSubtotal", arDue.add(arUndue));
        return out;
    }

    /**
     * 项目信息卡片：测算口诀之外，已结算金额=往年已结算+往年销项税+当年结算小计+当年销项税；
     * 期初存量金额=期初应收账款+期初未结算收入。
     */
    public static Map<String, Object> applyProjectRow(Map<String, Object> row) {
        Map<String, Object> out = applyRow(row);
        out.put(
                "settledAmt",
                num(out.get("priorSettled"))
                        .add(num(out.get("outputVat")))
                        .add(num(out.get("settleSubtotal")))
                        .add(num(out.get("currentVat"))));
        out.put("openingStockAmt", num(out.get("openingAr")).add(num(out.get("openingUnsettled"))));
        return out;
    }

    public static Map<String, Object> sumRows(List<Map<String, Object>> rows) {
        String[] keys = {
                "contractAmt", "completedOutput", "priorSettled", "outputVat",
                "settleSubtotal", "settlePrior", "settleCurrent", "currentVat", "profit", "arPart",
                "unsettledIncome", "prepay", "unsettledAr", "costUntransferred",
                "constSite", "prepaid", "revolving", "offBookPay", "estCost",
                "yearOutput", "arSubtotal", "arDue", "arUndue", "planCollect"
        };
        Map<String, Object> total = new LinkedHashMap<>();
        for (String key : keys) {
            BigDecimal s = BigDecimal.ZERO;
            for (Map<String, Object> row : rows) {
                if (!isSummableRow(row)) {
                    continue;
                }
                s = s.add(num(row.get(key)));
            }
            total.put(key, s);
        }
        return applyRow(total);
    }

    public static void addExtraSums(Map<String, Object> total, List<Map<String, Object>> rows, List<String> extraKeys) {
        for (String key : extraKeys) {
            BigDecimal s = BigDecimal.ZERO;
            for (Map<String, Object> row : rows) {
                if (!isSummableRow(row)) {
                    continue;
                }
                s = s.add(num(row.get(key)));
            }
            total.put(key, s);
        }
    }

    public static boolean isDataRow(Map<String, Object> row) {
        Object kind = row.get("kind");
        return kind == null || "DATA".equals(String.valueOf(kind));
    }

    public static boolean isSummableRow(Map<String, Object> row) {
        Object kind = row.get("kind");
        if (kind == null) {
            return true;
        }
        String value = String.valueOf(kind);
        return "DATA".equals(value) || "UNIT".equals(value);
    }

    static BigDecimal num(Object v) {
        if (v == null || "".equals(v)) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal bd) {
            return money(bd);
        }
        if (v instanceof Number n) {
            return money(new BigDecimal(n.toString()));
        }
        try {
            return money(new BigDecimal(String.valueOf(v).trim().replace(",", "")));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO.setScale(2);
        }
    }

    static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
