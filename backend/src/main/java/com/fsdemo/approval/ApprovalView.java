package com.fsdemo.approval;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class ApprovalView {
    private ApprovalView() {}
    public record Summary(String flow, int year, int month, long orgId, String orgName,
            Long instanceId, int round, int defVersion, String status, String businessStatus,
            String currentNode, String currentNodeLabel, String handlerName, String initiatedBy,
            String initiatorName, LocalDateTime startedAt, LocalDateTime finishedAt,
            Long taskId, Integer version, List<ApprovalAction> availableActions,
            List<Map<String, Object>> changes) {}
    public record Timeline(long id, String action, String nodeCode, String nodeLabel,
            String targetNodeCode, String targetNodeLabel, String displayName, String roleName,
            String targetDisplayName, String comment, LocalDateTime createdAt, Long taskId, boolean undone) {}
    public record Detail(Summary context, List<Map<String, Object>> nodes, List<Timeline> timeline) {}
    public record Page(List<Summary> rows, long total, int page, int pageSize) {}
    public record Target(String code, String label) {}
    public record Person(String username, String displayName) {}
    public record Filter(String tab, String flow, Long orgId, Integer year, Integer month,
                         String status, int page, int pageSize) {
        public Filter {
            if (!List.of("todo", "done", "mine").contains(tab)) throw new IllegalArgumentException("审批列表页签不正确");
            if (flow != null && !flow.isBlank() && !List.of("MONTH", "YEAR").contains(flow)) throw new IllegalArgumentException("审批业务类型不正确");
            if (year != null && (year < 2000 || year > 2100)) throw new IllegalArgumentException("审批年度不正确");
            if (month != null && (month < 0 || month > 12)) throw new IllegalArgumentException("审批月份不正确");
            if (orgId != null && orgId < 0) throw new IllegalArgumentException("审批单位不正确");
            if (status != null && !status.isBlank() && !List.of("DRAFT", "RUNNING", "RETURNED", "WITHDRAWN", "APPROVED", "ARCHIVED").contains(status)) throw new IllegalArgumentException("审批状态不正确");
            if (page < 1 || pageSize < 1 || pageSize > 100) throw new IllegalArgumentException("审批分页参数不正确");
        }
    }
}
