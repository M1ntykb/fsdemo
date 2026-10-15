package com.fsdemo.sheet;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 项目台账按《项目信息》卡片存完整字段；明细只引用合同情况 10 项。
 */
public final class ProjectContracts {

    public static final List<String> FIELD_KEYS = List.of(
            "partyA", "projectName", "signDate", "duration", "progress",
            "contractAmt", "completedOutput", "priorSettled", "outputVat", "settleStatus"
    );

    private ProjectContracts() {
    }

    public static Map<String, Object> copyFields(Map<String, Object> source) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (source == null) {
            return out;
        }
        for (String key : FIELD_KEYS) {
            if (source.containsKey(key)) {
                out.put(key, source.get(key));
            }
        }
        return out;
    }

    public static void overlay(Map<String, Object> target, Map<String, Object> project) {
        if (target == null || project == null) {
            return;
        }
        target.putAll(copyFields(project));
        Object id = project.get("id");
        if (id != null) {
            target.put("projectId", String.valueOf(id));
        }
        Object projectNo = project.get(ProjectNumbers.KEY);
        if (projectNo != null && !String.valueOf(projectNo).isBlank()) {
            target.put(ProjectNumbers.KEY, String.valueOf(projectNo).trim());
        }
    }

    public static Map<String, Object> sample(int seq, String partyA, String projectName, String signDate,
                                             String duration, String progress, Object contractAmt,
                                             Object completedOutput, Object priorSettled, Object outputVat,
                                             String settleStatus) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", UUID.randomUUID().toString());
        row.put("kind", "DATA");
        row.put("seq", seq);
        row.put("partyA", partyA);
        row.put("projectName", projectName);
        row.put("signDate", signDate);
        row.put("duration", duration);
        row.put("progress", progress);
        row.put("contractAmt", contractAmt);
        row.put("completedOutput", completedOutput);
        row.put("priorSettled", priorSettled);
        row.put("outputVat", outputVat);
        row.put("settleStatus", settleStatus);
        return row;
    }

    /** 启动时塞进各单位台账的样例行。真实项目不要用这些名称。 */
    public static boolean isSampleRow(Map<String, Object> row) {
        if (row == null) {
            return false;
        }
        String name = text(row.get("projectName"));
        String party = text(row.get("partyA"));
        String contractNo = text(row.get("contractNo"));
        return name.contains("虚构")
                || contractNo.startsWith("YF-DEMO")
                || "示例委托单位甲".equals(party)
                || "示例市政委托乙".equals(party);
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    public static List<Map<String, Object>> fictionalCatalog() {
        Map<String, Object> first = sample(1, "示例委托单位甲", "示例勘察项目（虚构）", "2026-01-15",
                "2026-02-01 至 2026-12-31", "在施", 120, 80, 20, 4, "在施，待结算-按合同额");
        first.put("contractNo", "YF-DEMO-001");
        first.put("orgNature", "国企");
        first.put("projectNature", "自营项目");
        first.put("projectRegion", "华北示例区");
        first.put("completeDate", "2026-12-31");
        first.put("industry", "工程勘察（示例）");
        first.put("invoicedAmt", 28);
        first.put("collectedAmt", 12);
        first.put("yearOutput", 50);
        first.put("settlePrior", 0);
        first.put("settleCurrent", 10);
        first.put("currentVat", 0.6);
        first.put("arAge", "一年以内");
        Map<String, Object> second = sample(2, "示例市政委托乙", "示例岩土监测（虚构）", "2025-11-08",
                "2025-12-01 至 2026-06-30", "在施", 86, 40, 10, 2.2, "在施，待结算-按合同额");
        second.put("contractNo", "YF-DEMO-002");
        second.put("orgNature", "事业单位");
        second.put("projectNature", "合作项目");
        second.put("projectRegion", "华东示例区");
        second.put("completeDate", "");
        second.put("industry", "岩土监测（示例）");
        second.put("invoicedAmt", 16);
        second.put("collectedAmt", 6);
        second.put("arAge", "一到三年");
        return List.of(MeasureFormulas.applyProjectRow(first), MeasureFormulas.applyProjectRow(second));
    }
}
