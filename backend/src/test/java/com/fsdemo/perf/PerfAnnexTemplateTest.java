package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfAnnexTemplateTest {

    @Test
    void builtinSheetsStayOnTheHardCodedMath() {
        assertTrue(PerfAnnexTemplate.isBuiltin("RESEARCH"));
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("c06", 10);
        assertThrows(IllegalArgumentException.class, () -> PerfAnnexTemplate.apply(
                "RESEARCH",
                List.of(new PerfAnnexTemplate.Formula("c09", PerfAnnexTemplate.Op.SUB, "c06", "c08", null, null)),
                row));
    }

    @Test
    void newSheetCanDeclareSubtractAndRange() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("c06", 10);
        row.put("c08", 2);
        row.put("c04", 1);
        row.put("c05", 2);
        PerfAnnexTemplate.apply("CUSTOM_DEMO", List.of(
                new PerfAnnexTemplate.Formula("c09", PerfAnnexTemplate.Op.SUB, "c06", "c08", null, null),
                new PerfAnnexTemplate.Formula("c10", PerfAnnexTemplate.Op.SUM_RANGE, null, null, 4, 5)
        ), row);
        assertEquals(0, new BigDecimal("8.0000").compareTo(new BigDecimal(String.valueOf(row.get("c09")))));
        assertEquals(0, new BigDecimal("3.0000").compareTo(new BigDecimal(String.valueOf(row.get("c10")))));
    }
}
