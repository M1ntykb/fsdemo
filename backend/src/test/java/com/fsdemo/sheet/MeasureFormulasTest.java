package com.fsdemo.sheet;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MeasureFormulasTest {

    @Test
    void settleSubtotalIsPriorPlusCurrent() {
        Map<String, Object> row = new HashMap<>();
        row.put("settlePrior", 9);
        row.put("settleCurrent", 10);
        Map<String, Object> out = MeasureFormulas.applyRow(row);
        assertEquals(0, new BigDecimal("19").compareTo((BigDecimal) out.get("settleSubtotal")));
    }

    @Test
    void unsettledIncomeUsesWorkbookIdentity() {
        Map<String, Object> row = new HashMap<>();
        row.put("completedOutput", 100);
        row.put("priorSettled", 20);
        row.put("outputVat", 5);
        row.put("settlePrior", 3);
        row.put("settleCurrent", 7);
        row.put("currentVat", 1);
        Map<String, Object> out = MeasureFormulas.applyRow(row);
        assertEquals(0, new BigDecimal("64").compareTo((BigDecimal) out.get("unsettledIncome")));
    }

    @Test
    void costRateEmptyWhenUnsettledIsZero() {
        Map<String, Object> row = new HashMap<>();
        Map<String, Object> out = MeasureFormulas.applyRow(row);
        assertNull(out.get("costRate"));
    }

    @Test
    void applyRowKeepsUserExtraColumn() {
        Map<String, Object> row = new HashMap<>();
        row.put("extra_note", "自行小计");
        row.put("settlePrior", 1);
        row.put("settleCurrent", 2);
        Map<String, Object> out = MeasureFormulas.applyRow(row);
        assertEquals("自行小计", out.get("extra_note"));
        assertEquals(0, new BigDecimal("3").compareTo((BigDecimal) out.get("settleSubtotal")));
    }

    @Test
    void sumRowsIncludesUnitRows() {
        Map<String, Object> a = new HashMap<>();
        a.put("kind", "UNIT");
        a.put("contractAmt", 120);
        Map<String, Object> b = new HashMap<>();
        b.put("kind", "UNIT");
        b.put("contractAmt", 30);
        Map<String, Object> total = MeasureFormulas.sumRows(List.of(a, b));
        assertEquals(0, new BigDecimal("150").compareTo((BigDecimal) total.get("contractAmt")));
    }

    @Test
    void projectSettledAmtFollowsAttachmentIdentity() {
        Map<String, Object> row = new HashMap<>();
        row.put("priorSettled", 20);
        row.put("outputVat", 5);
        row.put("settlePrior", 3);
        row.put("settleCurrent", 7);
        row.put("currentVat", 1);
        row.put("openingAr", 8);
        row.put("openingUnsettled", 5);
        Map<String, Object> out = MeasureFormulas.applyProjectRow(row);
        assertEquals(0, new BigDecimal("36").compareTo((BigDecimal) out.get("settledAmt")));
        assertEquals(0, new BigDecimal("13").compareTo((BigDecimal) out.get("openingStockAmt")));
    }
}
