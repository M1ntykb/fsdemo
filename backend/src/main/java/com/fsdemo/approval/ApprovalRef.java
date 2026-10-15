package com.fsdemo.approval;

public record ApprovalRef(String flow, int year, int month, long orgId) {
    public ApprovalRef {
        if (!"MONTH".equals(flow) && !"YEAR".equals(flow)) throw new IllegalArgumentException("审批业务类型不正确");
        if (year < 2000 || year > 2100) throw new IllegalArgumentException("审批年度不正确");
        if ("YEAR".equals(flow)) {
            if (month != 0 || orgId != 0) throw new IllegalArgumentException("年度审批的月份和单位必须为零");
        } else if (month < 1 || month > 12 || orgId <= 0) {
            throw new IllegalArgumentException("月度审批需要有效单位和月份");
        }
    }
    public String flowCode() { return "YEAR".equals(flow) ? "YEAR_LOCK" : "MONTH_CLOSE"; }
    public static ApprovalRef fromCode(String code, int year, int month, long orgId) {
        String flow = switch (code) {
            case "MONTH", "MONTH_CLOSE" -> "MONTH";
            case "YEAR", "YEAR_LOCK" -> "YEAR";
            default -> throw new IllegalArgumentException("审批业务类型不正确");
        };
        return new ApprovalRef(flow, year, month, orgId);
    }
}
