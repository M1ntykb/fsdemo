package com.fsdemo.perf;

public enum PerfAnnexSheet {
    PROFIT_FEE("利润费用调整明细"),
    RESEARCH("科研费用分配"),
    SELFFUND("自筹还原"),
    ASSET("固定资产还原"),
    OFFBOOK("账外应付"),
    AR("应收账款明细"),
    PREPAY("预付账款明细"),
    WAGE_ENT("企业编工资"),
    SOCIAL_ENT("企业统筹"),
    WAGE_INST("事业编工资"),
    SOCIAL_INST("事业统筹");

    private final String label;

    PerfAnnexSheet(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static PerfAnnexSheet parse(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("请选择附表");
        }
        try {
            return PerfAnnexSheet.valueOf(code);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("未知附表");
        }
    }
}
