package com.fsdemo.form;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FormFormulaEngineTest {

    @Test
    void sumAndSubtractFollowCleanupKoujue() {
        Map<String, Object> row = new HashMap<>();
        row.put("col_10", 10);
        row.put("col_11", 20);
        row.put("col_12", 0);
        row.put("col_13", 0);
        row.put("col_17", 5);
        row.put("col_19", 0);
        row.put("col_21", 0);
        row.put("col_23", 0);
        assertEquals(0, new BigDecimal("30").compareTo(
                FormFormulaEngine.eval("sum(col_10,col_11,col_12,col_13)", row)));
        assertEquals(0, new BigDecimal("5").compareTo(
                FormFormulaEngine.eval("col_17+col_19+col_21+col_23", row)));
        assertEquals(0, new BigDecimal("5").compareTo(
                FormFormulaEngine.eval("col_10-col_17", row)));
        row.put("col_09", 30);
        row.put("col_16", 5);
        row.put("col_33", 25);
        assertEquals(0, new BigDecimal("0").compareTo(
                FormFormulaEngine.eval("col_09-col_16-col_33", row)));
    }

    @Test
    void divideByZeroIsNull() {
        Map<String, Object> row = Map.of("col_01", 1, "col_02", 0);
        assertNull(FormFormulaEngine.eval("col_01/col_02", row));
    }

    @Test
    void applySheetAppendsTotal() {
        FormColumn n = new FormColumn();
        n.setKey("col_01");
        n.setLabel("金额");
        n.setInput("number");
        FormColumn t = new FormColumn();
        t.setKey("col_02");
        t.setLabel("名称");
        t.setInput("text");
        Map<String, Object> a = new HashMap<>();
        a.put("col_01", 10);
        a.put("col_02", "甲");
        Map<String, Object> b = new HashMap<>();
        b.put("col_01", 15);
        b.put("col_02", "乙");
        List<Map<String, Object>> out = FormFormulaEngine.applySheet(List.of(a, b), List.of(t, n));
        assertEquals(3, out.size());
        assertEquals("TOTAL", out.get(2).get("kind"));
        assertEquals(0, new BigDecimal("25").compareTo((BigDecimal) out.get(2).get("col_01")));
    }

    @Test
    void invalidFormulaThrows() {
        assertThrows(IllegalArgumentException.class, () -> FormFormulaEngine.validate("foo(1)"));
    }
}
