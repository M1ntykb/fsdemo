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
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.PROFIT_FEE));
        assertEquals("c09", PerfAnnexMath.totalKey(PerfAnnexSheet.RESEARCH));
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.SELFFUND));
        assertEquals("c27", PerfAnnexMath.totalKey(PerfAnnexSheet.ASSET));
        assertEquals("c04", PerfAnnexMath.totalKey(PerfAnnexSheet.OFFBOOK));
        assertEquals("c14", PerfAnnexMath.totalKey(PerfAnnexSheet.AR));
        assertEquals("c15", PerfAnnexMath.totalKey(PerfAnnexSheet.PREPAY));
        assertEquals("c26", PerfAnnexMath.totalKey(PerfAnnexSheet.WAGE_ENT));
        assertEquals("c26", PerfAnnexMath.totalKey(PerfAnnexSheet.WAGE_INST));
        assertEquals("c31", PerfAnnexMath.totalKey(PerfAnnexSheet.SOCIAL_ENT));
        assertEquals("c31", PerfAnnexMath.totalKey(PerfAnnexSheet.SOCIAL_INST));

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

        Map<String, Object> wage = row("c04", 1, "c25", 2);
        PerfAnnexMath.apply(PerfAnnexSheet.WAGE_ENT, wage);
        assertMoney(wage, "c26", "3.0000");
        Map<String, Object> wageInst = row("c04", 1, "c25", 2);
        PerfAnnexMath.apply(PerfAnnexSheet.WAGE_INST, wageInst);
        assertMoney(wageInst, "c26", "3.0000");

        Map<String, Object> social = row("c29", 4, "c30", 1);
        PerfAnnexMath.apply(PerfAnnexSheet.SOCIAL_ENT, social);
        assertMoney(social, "c31", "5.0000");
        Map<String, Object> socialInst = row("c29", 4, "c30", 1);
        PerfAnnexMath.apply(PerfAnnexSheet.SOCIAL_INST, socialInst);
        assertMoney(socialInst, "c31", "5.0000");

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
