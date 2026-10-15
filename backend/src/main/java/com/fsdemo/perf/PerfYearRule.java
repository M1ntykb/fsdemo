package com.fsdemo.perf;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 某考核年的现金流斜率、封顶、区间外定档，以及院级兑现比例。
 * 库里没有该年参数时用 2025 缺省：k=0.10，区间内封顶 15%，区间外 20%，院级 5%。
 */
public final class PerfYearRule {

    public static final PerfYearRule DEFAULTS = new PerfYearRule(
            new BigDecimal("0.1000"),
            new BigDecimal("0.1500"),
            new BigDecimal("0.2000"),
            new BigDecimal("0.0500"));

    private static final int RATE_SCALE = 8;

    private final BigDecimal slope;
    private final BigDecimal cap;
    private final BigDecimal overDeduct;
    private final BigDecimal instituteRatio;

    public PerfYearRule(BigDecimal slope, BigDecimal cap, BigDecimal overDeduct, BigDecimal instituteRatio) {
        if (slope == null || cap == null || overDeduct == null || instituteRatio == null) {
            throw new IllegalArgumentException("年度参数不完整");
        }
        this.slope = slope;
        this.cap = cap;
        this.overDeduct = overDeduct;
        this.instituteRatio = instituteRatio;
    }

    public BigDecimal slope() {
        return slope;
    }

    public BigDecimal cap() {
        return cap;
    }

    public BigDecimal overDeduct() {
        return overDeduct;
    }

    public BigDecimal instituteRatio() {
        return instituteRatio;
    }

    /**
     * 覆盖率大于 100% 不扣；小于 -100% 用区间外定档；闭区间内为 min(k×(1−覆盖率), 封顶)。
     * 覆盖率未知时不扣。
     */
    public BigDecimal deductRate(BigDecimal coverage) {
        if (coverage == null || coverage.compareTo(BigDecimal.ONE) > 0) {
            return scaled(BigDecimal.ZERO);
        }
        if (coverage.compareTo(BigDecimal.ONE.negate()) < 0) {
            return scaled(overDeduct);
        }
        BigDecimal raw = slope.multiply(BigDecimal.ONE.subtract(coverage));
        if (raw.compareTo(cap) > 0) {
            raw = cap;
        }
        if (raw.signum() < 0) {
            raw = BigDecimal.ZERO;
        }
        return scaled(raw);
    }

    public BigDecimal factor(BigDecimal coverage) {
        return scaled(BigDecimal.ONE.subtract(deductRate(coverage)));
    }

    private static BigDecimal scaled(BigDecimal value) {
        return value.setScale(RATE_SCALE, RoundingMode.HALF_UP);
    }
}
