package com.fsdemo.perf;

public enum PerfAwardCode {
    CASHFLOW("经营性现金流"),
    CLEANUP("清欠奖励"),
    COST_BUDGET("单项工程成本预算"),
    ASSET("资产盘活"),
    RESULT("经营成果"),
    MARKET("市场开拓"),
    INNOVATION("管理创新"),
    TRANSFORM("转型升级"),
    REGION("地区调整"),
    HQ("总部经济");

    private final String label;

    PerfAwardCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static PerfAwardCode parse(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("请选择专项奖类型");
        }
        try {
            return PerfAwardCode.valueOf(code);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("未知专项奖类型");
        }
    }
}
