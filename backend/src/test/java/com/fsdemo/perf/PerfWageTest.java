package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfWageTest {

    @Test
    void domesticBandIsCumulative() {
        assertEquals(0, new BigDecimal("5.3000").compareTo(PerfWage.perCapitaWage(PerfFormulas.DOMESTIC, new BigDecimal("10"))));
        assertEquals(0, new BigDecimal("11.7000").compareTo(PerfWage.perCapitaWage(PerfFormulas.DOMESTIC, new BigDecimal("30"))));
    }

    @Test
    void overseasBandMatchesFiftyWanStep() {
        assertEquals(0, new BigDecimal("22.8000").compareTo(PerfWage.perCapitaWage(PerfFormulas.OVERSEAS, new BigDecimal("50"))));
    }

    @Test
    void profitBelowElevenPercentDeductsTwiceTheGap() {
        FsPerfOrg org = new FsPerfOrg();
        org.setCashIncome(new BigDecimal("100"));
        org.setHeadcount(new BigDecimal("1"));
        org.setScaleFactor(BigDecimal.ONE);
        PerfWage.settle(org, BigDecimal.ZERO, new BigDecimal("10"), BigDecimal.ZERO, PerfFormulas.DOMESTIC);
        assertEquals(0, new BigDecimal("0.1000").compareTo(org.getProfitRate()));
        assertEquals(0, new BigDecimal("0.2000").compareTo(org.getRateDeduct()));
        assertEquals(0, new BigDecimal("9.8000").compareTo(org.getDistributable()));
    }

    @Test
    void sheetTotalIgnoresYearRows() {
        FsPerfLine project = new FsPerfLine();
        project.setRowKind("DATA");
        project.setSectionCode("SELF");
        project.setOutputAmt(new BigDecimal("30"));
        project.setAssessProfit(new BigDecimal("10"));
        FsPerfLine yearRow = new FsPerfLine();
        yearRow.setRowKind("DETAIL");
        yearRow.setSectionCode("SELF");
        yearRow.setOutputAmt(new BigDecimal("30"));
        yearRow.setAssessProfit(new BigDecimal("10"));
        FsPerfLine other = new FsPerfLine();
        other.setRowKind("DATA");
        other.setSectionCode("COOP");
        other.setOutputAmt(new BigDecimal("20"));
        other.setAssessProfit(new BigDecimal("5"));
        FsPerfLine subtotal = new FsPerfLine();
        subtotal.setRowKind("SUBTOTAL");
        subtotal.setSectionCode("SELF");
        FsPerfLine total = new FsPerfLine();
        total.setRowKind("TOTAL");
        PerfWage.fillSheetTotals(List.of(project, yearRow, other, subtotal, total));
        assertEquals(0, new BigDecimal("30.0000").compareTo(subtotal.getOutputAmt()));
        assertEquals(0, new BigDecimal("10.0000").compareTo(subtotal.getAssessProfit()));
        assertEquals(0, new BigDecimal("50.0000").compareTo(total.getOutputAmt()));
        assertEquals(0, new BigDecimal("15.0000").compareTo(total.getAssessProfit()));
    }

    @Test
    void profitAdjustmentsFollowTheLowerMargin() {
        FsPerfLine line = line("0", "0", 0);
        line.setCashIncome(new BigDecimal("100"));
        line.setGrossMargin(new BigDecimal("0.20"));
        line.setBudgetMargin(new BigDecimal("0.10"));
        line.setProfitInc(new BigDecimal("5"));
        line.setProfitDec(new BigDecimal("1"));
        PerfWage.applyProfit(line);
        assertEquals(0, new BigDecimal("14.0000").compareTo(line.getAssessProfit()));
    }

    @Test
    void priorAdjustmentsAreKeptAndAddedOnce() {
        FsPerfLine project = new FsPerfLine();
        project.setRowKind("DATA");
        project.setSerialNo(1);
        project.setIncomeInc(new BigDecimal("30"));
        project.setCostInc(new BigDecimal("10"));
        project.setAllocProfit(new BigDecimal("99"));
        project.setCashIncome(new BigDecimal("100"));
        project.setGrossMargin(new BigDecimal("0.20"));
        FsPerfLine older = new FsPerfLine();
        older.setRowKind("DETAIL");
        older.setSerialNo(1);
        older.setBizYear(2024);
        older.setIncomeInc(new BigDecimal("20"));
        older.setCostInc(new BigDecimal("4"));
        older.setAllocProfit(new BigDecimal("7"));
        FsPerfLine current = new FsPerfLine();
        current.setRowKind("DETAIL");
        current.setSerialNo(1);
        current.setBizYear(2025);
        current.setIncomeInc(new BigDecimal("3"));
        List<FsPerfLine> lines = List.of(project, older, current);
        PerfWage.inheritAdjustments(lines, 2025);
        PerfWage.inheritAdjustments(lines, 2025);
        PerfWage.applyProfit(project);
        assertEquals(0, new BigDecimal("20.0000").compareTo(project.getPriorIncomeInc()));
        assertEquals(0, new BigDecimal("10.0000").compareTo(project.getIncomeInc()));
        assertEquals(0, new BigDecimal("4.0000").compareTo(project.getPriorCostInc()));
        assertEquals(0, new BigDecimal("130.0000").compareTo(project.getAssessIncome()));
        assertEquals(0, new BigDecimal("7.0000").compareTo(project.getPriorAllocProfit()));
        assertEquals(0, new BigDecimal("33.0000").compareTo(project.getAllocProfit()));
    }

    @Test
    void constructionCapIsHigher() {
        FsPerfLine ordinary = line("100", "80", 0);
        FsPerfLine build = line("100", "80", 1);
        PerfWage.applyProfit(ordinary);
        PerfWage.applyProfit(build);
        assertEquals(0, new BigDecimal("5.0000").compareTo(ordinary.getCostExcess()));
        assertEquals(0, BigDecimal.ZERO.compareTo(build.getCostExcess()));
    }

    @Test
    void cashflowFactorUsesAdjustedProfitAsPerCapitaNumerator() {
        FsPerfOrg org = baseOrg("0", "1");
        PerfWage.settle(org, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC);
        assertEquals(0, new BigDecimal("0.0000").compareTo(org.getCoverageRate()));
        assertEquals(0, new BigDecimal("0.10000000").compareTo(org.getCashflowDeductRate()));
        assertEquals(0, new BigDecimal("0.90000000").compareTo(org.getCashflowFactor()));
        assertEquals(0, new BigDecimal("20.0000").compareTo(org.getDistributable()));
        assertEquals(0, new BigDecimal("18.0000").compareTo(org.getAdjustedDistributable()));
        assertEquals(0, new BigDecimal("18.0000").compareTo(org.getPerCapitaProfit()));
    }

    @Test
    void coverageBandsMatchConfirmedSlope() {
        assertRate("0.6499", "0.03501000", "0.96499000");
        assertRate("0.3899", "0.06101000", "0.93899000");
        assertRate("0", "0.10000000", "0.90000000");
        assertRate("1", "0.00000000", "1.00000000");
        assertRate("1.0039", "0.00000000", "1.00000000");
        assertRate("1.6397", "0.00000000", "1.00000000");
        assertRate("-1", "0.15000000", "0.85000000");
        assertRate("-0.60", "0.15000000", "0.85000000");
        assertRate("-1.51", "0.20000000", "0.80000000");
        assertRate("-11.14", "0.20000000", "0.80000000");
        PerfYearRule defaults = PerfYearRule.DEFAULTS;
        assertEquals(0, new BigDecimal("0.96498569").compareTo(defaults.factor(new BigDecimal("0.64985689636415"))));
        assertEquals(0, new BigDecimal("0.93898900").compareTo(defaults.factor(new BigDecimal("0.38988997711012"))));
    }

    @Test
    void missingCoverageDoesNotDeduct() {
        FsPerfOrg org = baseOrg(null, "1");
        PerfWage.settle(org, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC);
        assertEquals(0, new BigDecimal("1.00000000").compareTo(org.getCashflowFactor()));
        assertEquals(0, new BigDecimal("20.0000").compareTo(org.getAdjustedDistributable()));
    }

    @Test
    void blankUnitCashFollowsProjectTotal() {
        FsPerfOrg org = baseOrg("0", "1");
        org.setCashIncome(null);
        PerfWage.settle(org, new BigDecimal("80"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC);
        assertEquals(null, org.getCashIncome());
        assertEquals(0, new BigDecimal("0.2500").compareTo(org.getProfitRate()));
        assertEquals(0, new BigDecimal("20.0000").compareTo(org.getInitialProfit()));
    }

    @Test
    void turnedInWageIsAdjustedProfitMinusPool() {
        assertEquals(0, new BigDecimal("8.0000").compareTo(
                PerfWage.turnedInWage(new BigDecimal("18"), new BigDecimal("10"))));
    }

    @Test
    void headcountSegmentsOverrideLegacyWhenEitherSideIsPresent() {
        assertEquals(0, new BigDecimal("8.84").compareTo(
                PerfWage.assessHeadcount(new BigDecimal("3"), new BigDecimal("5.84"), new BigDecimal("99"))));
        assertEquals(0, new BigDecimal("3").compareTo(
                PerfWage.assessHeadcount(new BigDecimal("3"), null, new BigDecimal("99"))));
        assertEquals(0, new BigDecimal("99").compareTo(PerfWage.assessHeadcount(null, null, new BigDecimal("99"))));
        FsPerfOrg org = baseOrg("0", "99");
        org.setHeadcountOperator(new BigDecimal("3"));
        org.setHeadcountEmployee(new BigDecimal("5"));
        PerfWage.settle(org, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC);
        assertEquals(0, new BigDecimal("2.2500").compareTo(org.getPerCapitaProfit()));
    }

    @Test
    void managerCutIsFivePercentOfChiefQuotaOnlyWhenCleanupIsShort() {
        FsPerfOrg shortfall = baseOrg("0", "1");
        PerfWage.settle(shortfall, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC, PerfYearRule.DEFAULTS, true);
        FsPerfOrg met = baseOrg("0", "1");
        PerfWage.settle(met, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC, PerfYearRule.DEFAULTS, false);
        BigDecimal chief = shortfall.getPerCapitaWage().multiply(new BigDecimal("3"));
        assertEquals(0, chief.multiply(new BigDecimal("0.05")).setScale(4, java.math.RoundingMode.HALF_UP).compareTo(shortfall.getManagerDeduct()));
        assertEquals(0, BigDecimal.ZERO.compareTo(met.getManagerDeduct()));
    }

    @Test
    void instituteHoldFollowsYearRatio() {
        PerfYearRule doubled = new PerfYearRule(
                new BigDecimal("0.10"), new BigDecimal("0.15"), new BigDecimal("0.20"), new BigDecimal("0.10"));
        FsPerfOrg org = baseOrg("0", "1");
        PerfWage.settle(org, new BigDecimal("100"), new BigDecimal("20"), BigDecimal.ZERO, PerfFormulas.DOMESTIC, doubled, false);
        BigDecimal expected = org.getPerCapitaWage().multiply(new BigDecimal("3")).multiply(new BigDecimal("0.10"));
        assertEquals(0, expected.setScale(4, java.math.RoundingMode.HALF_UP).compareTo(org.getInstituteHold()));
        assertEquals(0, new BigDecimal("0.1000").compareTo(org.getInstituteRatioApplied()));
    }

    @Test
    void awardNeedsTenPercentArDecline() {
        assertFalse(PerfWage.eligible(new BigDecimal("100"), new BigDecimal("95")));
        assertTrue(PerfWage.eligible(new BigDecimal("100"), new BigDecimal("90")));
        assertTrue(PerfWage.eligible(null, new BigDecimal("90")));
    }

    private static void assertRate(String coverage, String deduct, String factor) {
        PerfYearRule rule = PerfYearRule.DEFAULTS;
        BigDecimal cov = new BigDecimal(coverage);
        assertEquals(0, new BigDecimal(deduct).compareTo(rule.deductRate(cov)));
        assertEquals(0, new BigDecimal(factor).compareTo(rule.factor(cov)));
    }

    private static FsPerfOrg baseOrg(String netCash, String headcount) {
        FsPerfOrg org = new FsPerfOrg();
        org.setCashIncome(new BigDecimal("100"));
        org.setHeadcount(new BigDecimal(headcount));
        org.setScaleFactor(BigDecimal.ONE);
        if (netCash != null) {
            org.setNetCash(new BigDecimal(netCash));
        }
        return org;
    }

    private static FsPerfLine line(String unsettled, String cost, int construction) {
        FsPerfLine line = new FsPerfLine();
        line.setUnsettledAmt(new BigDecimal(unsettled));
        line.setCostUntransferred(new BigDecimal(cost));
        line.setConstruction(construction);
        line.setCashIncome(new BigDecimal("10"));
        line.setGrossMargin(new BigDecimal("0.2"));
        return line;
    }
}
