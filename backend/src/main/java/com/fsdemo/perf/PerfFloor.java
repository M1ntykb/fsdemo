package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 国外最低年收入只做对照。正职 40，其他经营者按份额乘 40，员工 20。
 * 额度单位与人均绩效一致，都是万元。不生成补差。
 */
public final class PerfFloor {

    public static final BigDecimal CHIEF_FLOOR = new BigDecimal("40");
    public static final BigDecimal STAFF_FLOOR = new BigDecimal("20");

    private PerfFloor() {
    }

    public static BigDecimal staffPool(BigDecimal wagePool, List<FsPerfOperator> people) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FsPerfOperator person : people) {
            sum = sum.add(nz(person.getQuota()));
        }
        return money(nz(wagePool).subtract(sum));
    }

    public static Map<String, Object> view(String region, FsPerfOrg org, List<FsPerfOperator> people) {
        boolean overseas = PerfFormulas.OVERSEAS.equalsIgnoreCase(region);
        List<Map<String, Object>> lines = new ArrayList<>();
        int shortCount = 0;
        if (overseas) {
            for (FsPerfOperator person : people) {
                PerfOperatorRole role = PerfOperatorRole.parse(person.getRoleCode());
                BigDecimal share = role == PerfOperatorRole.CHIEF ? BigDecimal.ONE : nz(person.getShareRatio());
                BigDecimal floor = role == PerfOperatorRole.CHIEF
                        ? CHIEF_FLOOR
                        : money(CHIEF_FLOOR.multiply(share));
                shortCount += addLine(lines, "OPERATOR", person.getPersonName(), role.name(), role.label(), person.getQuota(), floor);
            }
            BigDecimal employees = org.getHeadcountEmployee();
            if (employees != null && employees.signum() > 0) {
                BigDecimal pool = staffPool(org.getWagePool(), people);
                BigDecimal per = pool.divide(employees, 4, RoundingMode.HALF_UP);
                shortCount += addLine(lines, "STAFF", "员工", "STAFF", "员工", per, STAFF_FLOOR);
            }
        }
        BigDecimal pool = staffPool(org.getWagePool(), people);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("overseas", overseas);
        view.put("lines", lines);
        view.put("shortCount", shortCount);
        view.put("staffPool", pool);
        view.put("poolOverflow", pool.signum() < 0);
        if (!overseas) {
            view.put("message", "国内单位不核国外最低收入");
        } else if (people.isEmpty()) {
            view.put("message", "尚未登记经营者，无法对照保底");
        } else if (org.getHeadcountEmployee() == null) {
            view.put("message", "员工考核人数未填，未核对外员工保底");
        } else if (shortCount == 0) {
            view.put("message", "国外保底均不低于下限");
        } else {
            view.put("message", "有人低于国外最低年收入，系统不自动补差");
        }
        return view;
    }

    private static int addLine(
            List<Map<String, Object>> lines,
            String kind,
            String name,
            String roleCode,
            String roleLabel,
            BigDecimal quota,
            BigDecimal floor
    ) {
        BigDecimal amount = nz(quota);
        BigDecimal gap = amount.compareTo(floor) < 0 ? money(floor.subtract(amount)) : money(BigDecimal.ZERO);
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("kind", kind);
        line.put("name", name);
        line.put("roleCode", roleCode);
        line.put("roleLabel", roleLabel);
        line.put("quota", money(amount));
        line.put("floor", floor);
        line.put("shortfall", gap);
        lines.add(line);
        return gap.signum() > 0 ? 1 : 0;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }
}
