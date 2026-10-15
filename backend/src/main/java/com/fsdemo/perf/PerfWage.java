package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.function.Function;

/**
 * 项目考核利润、单位扣减和分段绩效。
 * 未结成本率上限 75%，施工类 80%。利润率低于 11% 时按差额的 2 倍扣考核利润。
 * 国内、国外人均绩效按办法分段累进。
 * 可分配考核利润先乘现金流系数，人均考核利润用调整后的数作分子。
 * 全院调减系数仍乘在调整后利润上，缺省为 1。
 * 经理扣减只记正职额度的 5%，不从单位可发里自动扣。
 */
public final class PerfWage {

    private static final BigDecimal RATE_FLOOR = new BigDecimal("0.11");
    private static final BigDecimal COST_CAP = new BigDecimal("0.75");
    private static final BigDecimal COST_CAP_BUILD = new BigDecimal("0.80");
    private static final BigDecimal OPERATOR = new BigDecimal("3");
    private static final BigDecimal MANAGER_CUT = new BigDecimal("0.05");

    private PerfWage() {
    }

    public static void applyProfit(FsPerfLine line) {
        if (line.getBookProfit() != null && line.getSettledAmt() != null) {
            line.setCostTransferred(money(line.getSettledAmt().subtract(line.getBookProfit())));
        }
        BigDecimal incomeAdjust = nz(line.getPriorIncomeInc()).add(nz(line.getIncomeInc()));
        BigDecimal incomeCut = nz(line.getPriorIncomeDec()).add(nz(line.getIncomeDec()));
        BigDecimal income = nz(line.getCashIncome()).add(incomeAdjust).subtract(incomeCut);
        line.setAssessIncome(money(income));
        BigDecimal costAdjust = nz(line.getPriorCostInc()).add(nz(line.getCostInc()));
        BigDecimal costCut = nz(line.getPriorCostDec()).add(nz(line.getCostDec()));
        BigDecimal cost = nz(line.getCostTransferred())
                .add(nz(line.getCostUntransferred()))
                .add(costAdjust)
                .subtract(costCut);
        line.setAssessCost(money(cost));
        line.setCostExcess(costExcess(line));
        BigDecimal margin = lowerMargin(line.getGrossMargin(), line.getBudgetMargin());
        BigDecimal profitAdjust = nz(line.getPriorProfitInc()).add(nz(line.getProfitInc()));
        BigDecimal profitCut = nz(line.getPriorProfitDec()).add(nz(line.getProfitDec()));
        boolean adjusted = profitAdjust.signum() != 0 || profitCut.signum() != 0;
        if (margin == null && !adjusted) {
            line.setAssessProfit(null);
        } else {
            BigDecimal profit = margin == null ? BigDecimal.ZERO : income.multiply(margin);
            profit = profit.add(profitAdjust).subtract(profitCut);
            line.setAssessProfit(money(profit));
        }
        if ("DATA".equals(line.getRowKind())) {
            if (line.getAssessProfit() == null && line.getPriorAllocProfit() == null) {
                line.setAllocProfit(null);
            } else {
                line.setAllocProfit(money(nz(line.getAssessProfit()).add(nz(line.getPriorAllocProfit()))));
            }
        }
    }

    /**
     * 项目合计行的调增调减 = 往年分年继承 + 今年调整。
     * 第一次计算时，项目行上原有的合计数拆成「减去往年后的今年数」，避免和分年行加两次。
     */
    public static void inheritAdjustments(List<FsPerfLine> lines, int assessYear) {
        java.util.Map<Integer, List<FsPerfLine>> bySerial = new java.util.HashMap<>();
        for (FsPerfLine line : lines) {
            if (!"DETAIL".equals(line.getRowKind()) || line.getSerialNo() == null) {
                continue;
            }
            bySerial.computeIfAbsent(line.getSerialNo(), key -> new java.util.ArrayList<>()).add(line);
        }
        for (FsPerfLine line : lines) {
            if (!"DATA".equals(line.getRowKind())) {
                continue;
            }
            List<FsPerfLine> years = line.getSerialNo() == null
                    ? List.of()
                    : bySerial.getOrDefault(line.getSerialNo(), List.of());
            BigDecimal priorIncomeInc = priorSum(years, assessYear, FsPerfLine::getIncomeInc);
            BigDecimal priorIncomeDec = priorSum(years, assessYear, FsPerfLine::getIncomeDec);
            BigDecimal priorCostInc = priorSum(years, assessYear, FsPerfLine::getCostInc);
            BigDecimal priorCostDec = priorSum(years, assessYear, FsPerfLine::getCostDec);
            BigDecimal priorProfitInc = priorSum(years, assessYear, FsPerfLine::getProfitInc);
            BigDecimal priorProfitDec = priorSum(years, assessYear, FsPerfLine::getProfitDec);
            BigDecimal priorAlloc = priorSum(years, assessYear, FsPerfLine::getAllocProfit);
            if (line.getAdjustSplit() == null || line.getAdjustSplit() == 0) {
                if (line.getIncomeInc() != null || line.getIncomeDec() != null) {
                    line.setIncomeInc(money(nz(line.getIncomeInc()).subtract(priorIncomeInc)));
                    line.setIncomeDec(money(nz(line.getIncomeDec()).subtract(priorIncomeDec)));
                }
                if (line.getCostInc() != null || line.getCostDec() != null) {
                    line.setCostInc(money(nz(line.getCostInc()).subtract(priorCostInc)));
                    line.setCostDec(money(nz(line.getCostDec()).subtract(priorCostDec)));
                }
                if (line.getProfitInc() != null || line.getProfitDec() != null) {
                    line.setProfitInc(money(nz(line.getProfitInc()).subtract(priorProfitInc)));
                    line.setProfitDec(money(nz(line.getProfitDec()).subtract(priorProfitDec)));
                }
                line.setAdjustSplit(1);
            }
            line.setPriorIncomeInc(emptyToNull(priorIncomeInc));
            line.setPriorIncomeDec(emptyToNull(priorIncomeDec));
            line.setPriorCostInc(emptyToNull(priorCostInc));
            line.setPriorCostDec(emptyToNull(priorCostDec));
            line.setPriorProfitInc(emptyToNull(priorProfitInc));
            line.setPriorProfitDec(emptyToNull(priorProfitDec));
            line.setPriorAllocProfit(emptyToNull(priorAlloc));
        }
    }

    public static void settle(FsPerfOrg org, BigDecimal lineCash, BigDecimal lineProfit, BigDecimal lineExcess, String region) {
        settle(org, lineCash, lineProfit, lineExcess, region, PerfYearRule.DEFAULTS, false);
    }

    public static void settle(
            FsPerfOrg org,
            BigDecimal lineCash,
            BigDecimal lineProfit,
            BigDecimal lineExcess,
            String region,
            PerfYearRule rule,
            boolean cleanupBelowTen
    ) {
        PerfYearRule yearRule = rule == null ? PerfYearRule.DEFAULTS : rule;
        BigDecimal cash = referencedCash(org.getCashIncome(), lineCash);
        BigDecimal initial = nz(lineProfit);
        org.setInitialProfit(money(initial));
        BigDecimal profitRate = null;
        if (cash != null && cash.signum() != 0) {
            profitRate = initial.divide(cash, 4, RoundingMode.HALF_UP);
        }
        org.setProfitRate(profitRate);
        BigDecimal rateDeduct = BigDecimal.ZERO;
        if (profitRate != null && profitRate.compareTo(RATE_FLOOR) < 0) {
            rateDeduct = RATE_FLOOR.subtract(profitRate).multiply(new BigDecimal("2")).multiply(initial);
        }
        org.setRateDeduct(money(rateDeduct));
        BigDecimal increase = org.getArIncrease();
        if (increase == null && org.getArOpening() != null && org.getArEnding() != null) {
            increase = org.getArEnding().subtract(org.getArOpening());
            org.setArIncrease(money(increase));
        }
        BigDecimal arDeduct = BigDecimal.ZERO;
        if (increase != null && increase.signum() > 0 && profitRate != null) {
            arDeduct = increase.multiply(profitRate);
        }
        org.setArDeduct(money(arDeduct));
        BigDecimal excess = nz(lineExcess);
        org.setCostExcessDeduct(money(excess));
        BigDecimal distributable = initial.subtract(rateDeduct).subtract(arDeduct).subtract(excess);
        org.setDistributable(money(distributable));
        BigDecimal coverage = null;
        if (org.getNetCash() != null && distributable.signum() != 0) {
            coverage = org.getNetCash().divide(distributable, 8, RoundingMode.HALF_UP);
        }
        org.setCoverageRate(coverage == null ? null : coverage.setScale(4, RoundingMode.HALF_UP));
        org.setCashflowDeductRate(yearRule.deductRate(coverage));
        org.setCashflowFactor(yearRule.factor(coverage));
        BigDecimal adjusted = money(distributable.multiply(yearRule.factor(coverage)));
        org.setAdjustedDistributable(adjusted);
        org.setInstituteRatioApplied(yearRule.instituteRatio().setScale(4, RoundingMode.HALF_UP));
        BigDecimal scale = org.getScaleFactor() == null ? BigDecimal.ONE : org.getScaleFactor();
        org.setScaleFactor(scale);
        BigDecimal wageBase = adjusted.multiply(scale);
        BigDecimal head = assessHeadcount(org.getHeadcountOperator(), org.getHeadcountEmployee(), org.getHeadcount());
        if (head == null || head.signum() <= 0 || wageBase.signum() <= 0) {
            org.setPerCapitaProfit(null);
            org.setPerCapitaWage(BigDecimal.ZERO);
            org.setWagePool(BigDecimal.ZERO);
            org.setInstituteHold(BigDecimal.ZERO);
            org.setManagerDeduct(money(BigDecimal.ZERO));
        } else {
            BigDecimal perCapita = wageBase.divide(head, 4, RoundingMode.HALF_UP);
            org.setPerCapitaProfit(perCapita);
            BigDecimal wage = perCapitaWage(region, perCapita);
            org.setPerCapitaWage(wage);
            org.setWagePool(money(wage.multiply(head)));
            org.setInstituteHold(money(wage.multiply(OPERATOR).multiply(yearRule.instituteRatio())));
            BigDecimal chiefQuota = wage.multiply(OPERATOR);
            org.setManagerDeduct(cleanupBelowTen ? money(chiefQuota.multiply(MANAGER_CUT)) : money(BigDecimal.ZERO));
        }
        org.setAwardEligible(eligible(org.getArOpening(), org.getArEnding()) ? 1 : 0);
    }

    /** 单位收现空着时，用项目行收现合计。填了单位收现则保留，不再被合计覆盖。 */
    public static BigDecimal referencedCash(BigDecimal unitCash, BigDecimal lineCash) {
        return unitCash != null ? unitCash : nz(lineCash);
    }

    /** 上缴绩效 = 调整后可分配利润 − 绩效总额。 */
    public static BigDecimal turnedInWage(BigDecimal adjustedDistributable, BigDecimal wagePool) {
        return money(nz(adjustedDistributable).subtract(nz(wagePool)));
    }

    /** 两段都空时才用原来的单值考核人数。只填一段时，另一段按 0。 */
    public static BigDecimal assessHeadcount(BigDecimal operator, BigDecimal employee, BigDecimal legacy) {
        if (operator == null && employee == null) {
            return legacy;
        }
        return nz(operator).add(nz(employee));
    }

    public static BigDecimal payable(FsPerfOrg org, BigDecimal approvedAwards) {
        BigDecimal awards = nz(approvedAwards);
        org.setAwardApproved(money(awards));
        BigDecimal pay = nz(org.getWagePool()).subtract(nz(org.getInstituteHold())).add(awards);
        org.setPayableWage(money(pay));
        return org.getPayableWage();
    }

    public static boolean eligible(BigDecimal opening, BigDecimal ending) {
        if (opening == null || ending == null || opening.signum() <= 0) {
            return true;
        }
        BigDecimal decline = opening.subtract(ending).divide(opening, 4, RoundingMode.HALF_UP);
        return decline.compareTo(new BigDecimal("0.10")) >= 0;
    }

    public static BigDecimal perCapitaWage(String region, BigDecimal perCapita) {
        if (perCapita == null || perCapita.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        if (PerfFormulas.OVERSEAS.equals(region)) {
            return bands(perCapita,
                    new BigDecimal[] {new BigDecimal("30"), new BigDecimal("40"), new BigDecimal("50")},
                    new BigDecimal[] {new BigDecimal("0.56"), new BigDecimal("0.40"), new BigDecimal("0.20"), new BigDecimal("0.15")});
        }
        return bands(perCapita,
                new BigDecimal[] {new BigDecimal("15"), new BigDecimal("20"), new BigDecimal("25")},
                new BigDecimal[] {new BigDecimal("0.53"), new BigDecimal("0.40"), new BigDecimal("0.20"), new BigDecimal("0.15")});
    }

    /**
     * 小计和合计只加项目行。分年行是列示，不重复计入。
     * 毛利率、预算利润率不累加。
     */
    public static void fillSheetTotals(List<FsPerfLine> lines) {
        for (FsPerfLine line : lines) {
            if (!"SUBTOTAL".equals(line.getRowKind()) && !"TOTAL".equals(line.getRowKind())) {
                continue;
            }
            boolean any = false;
            BigDecimal output = BigDecimal.ZERO;
            BigDecimal settled = BigDecimal.ZERO;
            BigDecimal vat = BigDecimal.ZERO;
            BigDecimal ar = BigDecimal.ZERO;
            BigDecimal unsettled = BigDecimal.ZERO;
            BigDecimal cash = BigDecimal.ZERO;
            BigDecimal incomeInc = BigDecimal.ZERO;
            BigDecimal incomeDec = BigDecimal.ZERO;
            BigDecimal assessIncome = BigDecimal.ZERO;
            BigDecimal transferred = BigDecimal.ZERO;
            BigDecimal untransferred = BigDecimal.ZERO;
            BigDecimal costInc = BigDecimal.ZERO;
            BigDecimal costDec = BigDecimal.ZERO;
            BigDecimal assessCost = BigDecimal.ZERO;
            BigDecimal profitInc = BigDecimal.ZERO;
            BigDecimal profitDec = BigDecimal.ZERO;
            BigDecimal assessProfit = BigDecimal.ZERO;
            BigDecimal alloc = BigDecimal.ZERO;
            for (FsPerfLine data : lines) {
                if (!"DATA".equals(data.getRowKind())) {
                    continue;
                }
                if ("SUBTOTAL".equals(line.getRowKind())
                        && (line.getSectionCode() == null || !line.getSectionCode().equals(data.getSectionCode()))) {
                    continue;
                }
                if (data.getOutputAmt() != null) {
                    any = true;
                    output = output.add(data.getOutputAmt());
                }
                if (data.getSettledAmt() != null) {
                    any = true;
                    settled = settled.add(data.getSettledAmt());
                }
                if (data.getVatAmt() != null) {
                    any = true;
                    vat = vat.add(data.getVatAmt());
                }
                if (data.getArAmt() != null) {
                    any = true;
                    ar = ar.add(data.getArAmt());
                }
                if (data.getUnsettledAmt() != null) {
                    any = true;
                    unsettled = unsettled.add(data.getUnsettledAmt());
                }
                if (data.getCashIncome() != null) {
                    any = true;
                    cash = cash.add(data.getCashIncome());
                }
                if (data.getIncomeInc() != null) {
                    any = true;
                    incomeInc = incomeInc.add(data.getIncomeInc());
                }
                if (data.getIncomeDec() != null) {
                    any = true;
                    incomeDec = incomeDec.add(data.getIncomeDec());
                }
                if (data.getAssessIncome() != null) {
                    any = true;
                    assessIncome = assessIncome.add(data.getAssessIncome());
                }
                if (data.getCostTransferred() != null) {
                    any = true;
                    transferred = transferred.add(data.getCostTransferred());
                }
                if (data.getCostUntransferred() != null) {
                    any = true;
                    untransferred = untransferred.add(data.getCostUntransferred());
                }
                if (data.getCostInc() != null) {
                    any = true;
                    costInc = costInc.add(data.getCostInc());
                }
                if (data.getCostDec() != null) {
                    any = true;
                    costDec = costDec.add(data.getCostDec());
                }
                if (data.getAssessCost() != null) {
                    any = true;
                    assessCost = assessCost.add(data.getAssessCost());
                }
                if (data.getProfitInc() != null) {
                    any = true;
                    profitInc = profitInc.add(data.getProfitInc());
                }
                if (data.getProfitDec() != null) {
                    any = true;
                    profitDec = profitDec.add(data.getProfitDec());
                }
                if (data.getAssessProfit() != null) {
                    any = true;
                    assessProfit = assessProfit.add(data.getAssessProfit());
                }
                if (data.getAllocProfit() != null) {
                    any = true;
                    alloc = alloc.add(data.getAllocProfit());
                }
            }
            if (!any) {
                continue;
            }
            line.setOutputAmt(money(output));
            line.setSettledAmt(money(settled));
            line.setVatAmt(money(vat));
            line.setArAmt(money(ar));
            line.setUnsettledAmt(money(unsettled));
            line.setCashIncome(money(cash));
            line.setIncomeInc(money(incomeInc));
            line.setIncomeDec(money(incomeDec));
            line.setAssessIncome(money(assessIncome));
            line.setCostTransferred(money(transferred));
            line.setCostUntransferred(money(untransferred));
            line.setCostInc(money(costInc));
            line.setCostDec(money(costDec));
            line.setAssessCost(money(assessCost));
            line.setProfitInc(money(profitInc));
            line.setProfitDec(money(profitDec));
            line.setAssessProfit(money(assessProfit));
            line.setAllocProfit(money(alloc));
        }
    }

    static BigDecimal costExcess(FsPerfLine line) {
        BigDecimal unsettled = line.getUnsettledAmt();
        BigDecimal cost = line.getCostUntransferred();
        if (unsettled == null || cost == null || unsettled.signum() <= 0) {
            return null;
        }
        BigDecimal cap = line.getConstruction() != null && line.getConstruction() == 1 ? COST_CAP_BUILD : COST_CAP;
        BigDecimal excess = cost.subtract(unsettled.multiply(cap));
        if (excess.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return money(excess);
    }

    private static BigDecimal lowerMargin(BigDecimal gross, BigDecimal budget) {
        if (gross == null) {
            return budget;
        }
        if (budget == null) {
            return gross;
        }
        return gross.min(budget);
    }

    private static BigDecimal bands(BigDecimal amount, BigDecimal[] caps, BigDecimal[] rates) {
        BigDecimal left = amount;
        BigDecimal prev = BigDecimal.ZERO;
        BigDecimal wage = BigDecimal.ZERO;
        for (int i = 0; i < caps.length; i++) {
            BigDecimal width = caps[i].subtract(prev);
            BigDecimal take = left.min(width);
            if (take.signum() > 0) {
                wage = wage.add(take.multiply(rates[i]));
                left = left.subtract(take);
            }
            prev = caps[i];
        }
        if (left.signum() > 0) {
            wage = wage.add(left.multiply(rates[rates.length - 1]));
        }
        return money(wage);
    }

    private static BigDecimal priorSum(List<FsPerfLine> years, int assessYear, Function<FsPerfLine, BigDecimal> getter) {
        BigDecimal total = BigDecimal.ZERO;
        for (FsPerfLine year : years) {
            if (year.getBizYear() == null || year.getBizYear() >= assessYear) {
                continue;
            }
            total = total.add(nz(getter.apply(year)));
        }
        return total;
    }

    private static BigDecimal emptyToNull(BigDecimal value) {
        if (value == null || value.signum() == 0) {
            return null;
        }
        return money(value);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }
}
