package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfCleanupMathTest {

    @Test
    void threeYearCleanupUsesAmountColumnsNotMethodOrEndingBalance() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("col_12", 10);
        row.put("col_13", 10);
        row.put("col_19", 99);
        row.put("col_20", "实际收款");
        row.put("col_21", 1);
        row.put("col_23", 1);
        row.put("col_33", 80);
        PerfCleanupMath.Totals totals = PerfCleanupMath.accumulate(List.of(row));
        assertEquals(0, new BigDecimal("20").compareTo(totals.base()));
        assertEquals(0, new BigDecimal("2").compareTo(totals.cleaned()));
        assertEquals(0, new BigDecimal("0.1000").compareTo(PerfCleanupMath.ratio(totals)));
        assertFalse(PerfCleanupMath.belowTen(PerfCleanupMath.ratio(totals)));
    }

    @Test
    void shortfallIsBelowTenAndTotalsAreSkipped() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kind", "DATA");
        data.put("col_12", 10);
        data.put("col_21", 0);
        Map<String, Object> total = new LinkedHashMap<>();
        total.put("kind", "TOTAL");
        total.put("col_12", 1000);
        total.put("col_21", 1000);
        PerfCleanupMath.Totals totals = PerfCleanupMath.accumulate(List.of(data, total));
        assertEquals(0, new BigDecimal("0.0000").compareTo(PerfCleanupMath.ratio(totals)));
        assertTrue(PerfCleanupMath.belowTen(PerfCleanupMath.ratio(totals)));
        assertNull(PerfCleanupMath.ratio(PerfCleanupMath.Totals.empty()));
        assertFalse(PerfCleanupMath.belowTen(null));
    }
}
