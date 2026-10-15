package com.fsdemo.perf;

/**
 * 成本费用调整的固定分类。防暑行保留但不计入合计。
 */
public enum PerfAdjustCategory {
    WAGE_BENEFIT("事业编工资和津补贴", "INC", 10),
    SOCIAL("事业编统筹", "INC", 20),
    HEAT("防暑降温、取暖费", "INC", 30),
    PERF_PAID("事业编已发绩效", "INC", 40),
    COST_SAVE("单项目成本节约奖", "INC", 50),
    PERF_BOOKED_INST("已入账绩效（事业）", "DEC", 60),
    PERF_BOOKED_ENT("已入账绩效（企业）", "DEC", 70),
    ALLOWANCE("注册津贴", "DEC", 80),
    FREE("自由行", "INC", 90);

    private final String label;
    private final String direction;
    private final int sortNo;

    PerfAdjustCategory(String label, String direction, int sortNo) {
        this.label = label;
        this.direction = direction;
        this.sortNo = sortNo;
    }

    public String label() {
        return label;
    }

    public String direction() {
        return direction;
    }

    public int sortNo() {
        return sortNo;
    }

    public boolean countsInTotal() {
        return this != HEAT;
    }

    public static PerfAdjustCategory parse(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("请选择调整类别");
        }
        try {
            return PerfAdjustCategory.valueOf(code);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("未知调整类别");
        }
    }
}
