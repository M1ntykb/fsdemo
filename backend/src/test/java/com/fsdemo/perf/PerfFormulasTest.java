package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PerfFormulasTest {

    @Test
    void domesticRatesFollowPolicyYears() {
        assertEquals(0, new BigDecimal("0.1").compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 1)));
        assertEquals(0, new BigDecimal("0.3").compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 2)));
        assertEquals(0, new BigDecimal("0.5").compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 3)));
        assertEquals(0, new BigDecimal("0.7").compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 4)));
        assertEquals(0, BigDecimal.ONE.compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 5)));
        assertEquals(0, BigDecimal.ZERO.compareTo(PerfFormulas.outputRate(PerfFormulas.DOMESTIC, 0)));
    }

    @Test
    void overseasRatesFollowPolicyYears() {
        assertEquals(0, new BigDecimal("0.3").compareTo(PerfFormulas.outputRate(PerfFormulas.OVERSEAS, 1)));
        assertEquals(0, new BigDecimal("0.6").compareTo(PerfFormulas.outputRate(PerfFormulas.OVERSEAS, 2)));
        assertEquals(0, BigDecimal.ONE.compareTo(PerfFormulas.outputRate(PerfFormulas.OVERSEAS, 3)));
    }

    @Test
    void collectionDeductFollowsRealizationBands() {
        assertEquals(0, BigDecimal.ZERO.compareTo(PerfFormulas.collectionDeductRate(2)));
        assertEquals(0, new BigDecimal("0.5").compareTo(PerfFormulas.collectionDeductRate(3)));
        assertEquals(0, new BigDecimal("0.5").compareTo(PerfFormulas.collectionDeductRate(4)));
        assertEquals(0, new BigDecimal("0.7").compareTo(PerfFormulas.collectionDeductRate(5)));
        assertEquals(0, new BigDecimal("0.7").compareTo(PerfFormulas.collectionDeductRate(9)));
        assertEquals(0, BigDecimal.ONE.compareTo(PerfFormulas.collectionDeductRate(10)));
    }

    @Test
    void blankAgeSkipsCalculation() {
        FsPerfLine line = new FsPerfLine();
        line.setBaseAmt(new BigDecimal("10"));
        line.setCollectionAmt(new BigDecimal("20"));
        line.setRegionCode(PerfFormulas.DOMESTIC);
        PerfFormulas.apply(line);
        assertNull(line.getOutputDeduct());
        assertNull(line.getCollectionDeduct());
    }

    @Test
    void domesticAgeFiveDeductsFullBase() {
        FsPerfLine line = sample(PerfFormulas.DOMESTIC, 5, "10", "20", "0.5");
        PerfFormulas.apply(line);
        assertEquals(0, new BigDecimal("10").compareTo(line.getOutputDeduct()));
        assertEquals(0, new BigDecimal("14").compareTo(line.getCollectionDeduct()));
        assertEquals(0, new BigDecimal("7").compareTo(line.getProfitDeduct()));
        assertEquals(0, line.getQualityOnly());
    }

    @Test
    void ageTenMarksQualityOnly() {
        FsPerfLine line = sample(PerfFormulas.OVERSEAS, 10, "10", "10", null);
        PerfFormulas.apply(line);
        assertEquals(1, line.getQualityOnly());
        assertEquals(0, new BigDecimal("10").compareTo(line.getCollectionDeduct()));
        assertNull(line.getProfitDeduct());
    }

    @Test
    void manualOverrideKeepsEnteredAmounts() {
        FsPerfLine line = sample(PerfFormulas.DOMESTIC, 1, "10", "10", null);
        line.setManualOverride(1);
        line.setOutputDeduct(new BigDecimal("20"));
        PerfFormulas.apply(line);
        assertEquals(0, new BigDecimal("20").compareTo(line.getOutputDeduct()));
    }

    @Test
    void suggestAgeUsesCompletionYear() {
        assertEquals(2, PerfFormulas.suggestAge(2026, "2024-06-01"));
        assertNull(PerfFormulas.suggestAge(2026, ""));
    }

    private static FsPerfLine sample(String region, int age, String base, String collection, String profitRate) {
        FsPerfLine line = new FsPerfLine();
        line.setRegionCode(region);
        line.setAgeYears(age);
        line.setBaseAmt(new BigDecimal(base));
        line.setCollectionAmt(new BigDecimal(collection));
        line.setManualOverride(0);
        if (profitRate != null) {
            line.setProfitRate(new BigDecimal(profitRate));
        }
        return line;
    }
}
