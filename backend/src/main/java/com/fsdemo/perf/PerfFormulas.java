package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 账龄折减与回款兑现。空账龄不计算。手工覆盖的行保持原数。
 * 国内满 1/2/3/4/5 年：10%、30%、50%、70%、100%。
 * 国外满 1/2/3 年：30%、60%、100%。
 * 回款折减：满 3 年不足 5 年扣 50%，满 5 年不足 10 年扣 70%，满 10 年全额扣。
 */
public final class PerfFormulas {

    public static final String DOMESTIC = "DOMESTIC";
    public static final String OVERSEAS = "OVERSEAS";

    private static final Pattern YEAR = Pattern.compile("(19|20)\\d{2}");

    private PerfFormulas() {
    }

    public static void apply(FsPerfLine line) {
        if (line.getManualOverride() != null && line.getManualOverride() == 1) {
            return;
        }
        Integer age = line.getAgeYears();
        if (age == null) {
            line.setOutputRate(null);
            line.setOutputDeduct(null);
            line.setRealizeRate(null);
            line.setCollectionDeduct(null);
            line.setProfitDeduct(null);
            line.setQualityOnly(0);
            return;
        }
        BigDecimal outputRate = outputRate(line.getRegionCode(), age);
        line.setOutputRate(outputRate);
        line.setOutputDeduct(money(mul(line.getBaseAmt(), outputRate)));
        BigDecimal deductRate = collectionDeductRate(age);
        line.setRealizeRate(BigDecimal.ONE.subtract(deductRate));
        line.setCollectionDeduct(money(mul(line.getCollectionAmt(), deductRate)));
        line.setQualityOnly(age >= 10 ? 1 : 0);
        if (line.getProfitRate() == null || line.getCollectionDeduct() == null) {
            line.setProfitDeduct(null);
        } else {
            line.setProfitDeduct(money(line.getCollectionDeduct().multiply(line.getProfitRate())));
        }
    }

    public static void fillSubtotals(List<FsPerfLine> lines) {
        for (FsPerfLine line : lines) {
            if (!"SUBTOTAL".equals(line.getRowKind()) && !"TOTAL".equals(line.getRowKind())) {
                continue;
            }
            BigDecimal output = BigDecimal.ZERO;
            BigDecimal back = BigDecimal.ZERO;
            BigDecimal collection = BigDecimal.ZERO;
            BigDecimal deduct = BigDecimal.ZERO;
            BigDecimal profit = BigDecimal.ZERO;
            for (FsPerfLine data : lines) {
                if (!"DATA".equals(data.getRowKind())) {
                    continue;
                }
                if ("SUBTOTAL".equals(line.getRowKind())
                        && (line.getSectionCode() == null || !line.getSectionCode().equals(data.getSectionCode()))) {
                    continue;
                }
                output = output.add(nz(data.getOutputDeduct()));
                back = back.add(nz(data.getOutputAddback()));
                collection = collection.add(nz(data.getCollectionAmt()));
                deduct = deduct.add(nz(data.getCollectionDeduct()));
                profit = profit.add(nz(data.getProfitDeduct()));
            }
            line.setOutputDeduct(output);
            line.setOutputAddback(back);
            line.setCollectionAmt(collection);
            line.setCollectionDeduct(deduct);
            line.setProfitDeduct(profit);
        }
    }

    public static BigDecimal outputRate(String regionCode, int age) {
        String region = OVERSEAS.equals(regionCode) ? OVERSEAS : DOMESTIC;
        return switch (region) {
            case DOMESTIC -> domesticOutput(age);
            case OVERSEAS -> overseasOutput(age);
            default -> {
                String unexpected = region;
                throw new IllegalStateException("未知区域口径 " + unexpected);
            }
        };
    }

    public static BigDecimal collectionDeductRate(int age) {
        if (age >= 10) {
            return BigDecimal.ONE;
        }
        if (age >= 5) {
            return new BigDecimal("0.7");
        }
        if (age >= 3) {
            return new BigDecimal("0.5");
        }
        return BigDecimal.ZERO;
    }

    public static Integer suggestAge(int assessYear, String completeDate) {
        if (completeDate == null || completeDate.isBlank()) {
            return null;
        }
        Matcher matcher = YEAR.matcher(completeDate);
        if (!matcher.find()) {
            return null;
        }
        int age = assessYear - Integer.parseInt(matcher.group());
        return age < 0 ? null : age;
    }

    public static String sectionOfNature(Object projectNature) {
        String nature = projectNature == null ? "" : String.valueOf(projectNature);
        return nature.contains("合作") ? "COOP" : "SELF";
    }

    public static String suggestRegion(String projectRegion, String deptRegion) {
        if (projectRegion != null && (projectRegion.contains("国外") || OVERSEAS.equalsIgnoreCase(projectRegion))) {
            return OVERSEAS;
        }
        if (OVERSEAS.equalsIgnoreCase(deptRegion)) {
            return OVERSEAS;
        }
        return DOMESTIC;
    }

    private static BigDecimal domesticOutput(int age) {
        if (age >= 5) {
            return BigDecimal.ONE;
        }
        if (age >= 4) {
            return new BigDecimal("0.7");
        }
        if (age >= 3) {
            return new BigDecimal("0.5");
        }
        if (age >= 2) {
            return new BigDecimal("0.3");
        }
        if (age >= 1) {
            return new BigDecimal("0.1");
        }
        return BigDecimal.ZERO;
    }

    private static BigDecimal overseasOutput(int age) {
        if (age >= 3) {
            return BigDecimal.ONE;
        }
        if (age >= 2) {
            return new BigDecimal("0.6");
        }
        if (age >= 1) {
            return new BigDecimal("0.3");
        }
        return BigDecimal.ZERO;
    }

    private static BigDecimal mul(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return null;
        }
        return left.multiply(right);
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
