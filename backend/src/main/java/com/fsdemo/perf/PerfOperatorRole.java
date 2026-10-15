package com.fsdemo.perf;

import java.math.BigDecimal;

/** 经营者角色。比例是相对正职额度的份额，正职固定为 1，其余可改，不写死档位。 */
public enum PerfOperatorRole {
    CHIEF("正职"),
    ENGINEER("主任工程师"),
    DEPUTY("副职"),
    ASSISTANT("经理助理");

    private final String label;

    PerfOperatorRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public BigDecimal defaultShare() {
        return switch (this) {
            case CHIEF -> BigDecimal.ONE;
            case ENGINEER -> new BigDecimal("0.8500");
            case DEPUTY -> new BigDecimal("0.7500");
            case ASSISTANT -> new BigDecimal("0.6500");
        };
    }

    public static PerfOperatorRole parse(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("请选择经营者角色");
        }
        try {
            return PerfOperatorRole.valueOf(code);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("未知经营者角色");
        }
    }
}
