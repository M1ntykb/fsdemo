package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PerfAnnexMathTest {

    @Test
    void builtinSheetsKeepTheirTotalKeysAndFormulaColumns() {
        assertEquals("c05", PerfAnnexMath.totalKey(PerfAnnexSheet.COST_FEE));
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.PROFIT_FEE));
        assertEquals("c09", PerfAnnexMath.totalKey(PerfAnnexSheet.RESEARCH));
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.SELFFUND));
        assertEquals("c27", PerfAnnexMath.totalKey(PerfAnnexSheet.ASSET));
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.OFFBOOK));
        assertEquals("c14", PerfAnnexMath.totalKey(PerfAnnexSheet.AR));
        assertEquals("c15", PerfAnnexMath.totalKey(PerfAnnexSheet.PREPAY));

        Map<String, Object> costInc = row("c03", "调增", "c04", 10);
        PerfAnnexMath.apply(PerfAnnexSheet.COST_FEE, costInc);
        assertMoney(costInc, "c05", "10.0000");
        Map<String, Object> costDec = row("c03", "调减", "c04", 4);
        PerfAnnexMath.apply(PerfAnnexSheet.COST_FEE, costDec);
        assertMoney(costDec, "c05", "-4.0000");
        Map<String, Object> costBlank = row("c04", 6);
        PerfAnnexMath.apply(PerfAnnexSheet.COST_FEE, costBlank);
        assertMoney(costBlank, "c05", "6.0000");

        Map<String, Object> profitFee = row("c04", 6, "c06", 1, "c08", 2, "c10", 4);
        PerfAnnexMath.apply(PerfAnnexSheet.PROFIT_FEE, profitFee);
        assertMoney(profitFee, "c09", "3.0000");
        assertMoney(profitFee, "c13", "4.0000");
        assertMoney(profitFee, "c04", "6.0000");

        Map<String, Object> research = row("c06", 10, "c08", 2);
        PerfAnnexMath.apply(PerfAnnexSheet.RESEARCH, research);
        assertMoney(research, "c09", "8.0000");

        Map<String, Object> asset = row("c10", 10, "c11", 3);
        PerfAnnexMath.apply(PerfAnnexSheet.ASSET, asset);
        assertMoney(asset, "c12", "7.0000");

        Map<String, Object> untouched = row("c04", 6);
        PerfAnnexMath.apply(PerfAnnexSheet.SELFFUND, untouched);
        PerfAnnexMath.apply(PerfAnnexSheet.OFFBOOK, untouched);
        PerfAnnexMath.apply(PerfAnnexSheet.AR, untouched);
        PerfAnnexMath.apply(PerfAnnexSheet.PREPAY, untouched);
        assertFalse(untouched.containsKey("c09"));
        assertEquals(6, ((Number) untouched.get("c04")).intValue());
    }

    private static Map<String, Object> row(Object... pairs) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            row.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return row;
    }

    private static void assertMoney(Map<String, Object> row, String key, String expected) {
        assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(row.get(key)))));
    }
}
