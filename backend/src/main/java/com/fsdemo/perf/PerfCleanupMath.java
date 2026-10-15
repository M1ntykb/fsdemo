package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 三年以上清理率。分母是年初 3-5 年与 5 年以上，分子是本年清理金额里的同两档。
 * 清理表金额列之间夹着「清理方式」，所以分子键是 col_21、col_23，不是连续的 col_19、col_20。
 */
public final class PerfCleanupMath {

    public static final BigDecimal TEN = new BigDecimal("0.10");
    static final String BASE_MID = "col_12";
    static final String BASE_LONG = "col_13";
    static final String CLEANED_MID = "col_21";
    static final String CLEANED_LONG = "col_23";

    private PerfCleanupMath() {
    }

    public record Totals(BigDecimal base, BigDecimal cleaned) {
        public static Totals empty() {
            return new Totals(BigDecimal.ZERO, BigDecimal.ZERO);
        }

        public Totals add(Totals other) {
            return new Totals(base.add(other.base), cleaned.add(other.cleaned));
        }
    }

    public static Totals accumulate(Iterable<Map<String, Object>> rows) {
        BigDecimal base = BigDecimal.ZERO;
        BigDecimal cleaned = BigDecimal.ZERO;
        if (rows == null) {
            return new Totals(base, cleaned);
        }
        for (Map<String, Object> row : rows) {
            if (row == null || PerfJsonRows.isTotal(row)) {
                continue;
            }
            base = base.add(nz(PerfJsonRows.money(row.get(BASE_MID)))).add(nz(PerfJsonRows.money(row.get(BASE_LONG))));
            cleaned = cleaned.add(nz(PerfJsonRows.money(row.get(CLEANED_MID)))).add(nz(PerfJsonRows.money(row.get(CLEANED_LONG))));
        }
        return new Totals(base, cleaned);
    }

    public static BigDecimal ratio(Totals totals) {
        if (totals == null || totals.base().signum() == 0) {
            return null;
        }
        return totals.cleaned().divide(totals.base(), 4, RoundingMode.HALF_UP);
    }

    public static boolean belowTen(BigDecimal ratio) {
        return ratio != null && ratio.compareTo(TEN) < 0;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
