package com.fsdemo.period;

import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalCoordinator;
import com.fsdemo.approval.ApprovalQueryService;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.approval.FlowService;
import com.fsdemo.approval.ApprovalView;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ApiResult;
import lombok.RequiredArgsConstructor;
import lombok.Data;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HomeController {

    private final AuthService authService;
    private final PeriodStatusService periodStatusService;
    private final OperLogService operLogService;
    private final ApprovalQueryService approvalQueries;
    private final ApprovalCoordinator approvals;
    private final SnapshotService snapshotService;

    @GetMapping("/api/home/cards")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<Map<String, Object>> cards(@RequestParam int year, @RequestParam int month) {
        LoginUser user = authService.requireUser();
        Map<String, Object> view = periodStatusService.home(user, year, month);
        view.put("logs", operLogService.list(user, null));
        return ApiResult.ok(view);
    }

    @GetMapping("/api/audit/logs")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<java.util.List<Map<String, Object>>> logs(@RequestParam(required = false) String username) {
        return ApiResult.ok(operLogService.list(authService.requireUser(), username));
    }

    @GetMapping("/api/flows/view")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<Map<String, Object>> view(
            @RequestParam(defaultValue = "MONTH") String flow,
            @RequestParam int year,
            @RequestParam(defaultValue = "0") int month,
            @RequestParam(defaultValue = "0") long orgId
    ) {
        return ApiResult.ok(approvalQueries.board(authService.requireUser(), flowCode(flow), year, month, orgId));
    }

    @GetMapping("/api/flows/candidates")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<List<ApprovalView.Person>> candidates(
            @RequestParam(defaultValue = "MONTH") String flow,
            @RequestParam int year,
            @RequestParam(defaultValue = "0") int month,
            @RequestParam(defaultValue = "0") long orgId
    ) {
        LoginUser user = authService.requireUser();
        Long instanceId = approvals.context(user, ApprovalRef.fromCode(flowCode(flow), year, month, orgId)).instanceId();
        if (instanceId == null) throw new IllegalArgumentException("当前没有待办申请");
        return ApiResult.ok(approvals.candidates(user, instanceId));
    }

    @PostMapping("/api/flows/transfer")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<Map<String, Object>> transfer(@RequestBody FlowBody body) {
        LoginUser user = authService.requireUser();
        String code = flowCode(body.getFlow());
        approvals.compatibilityExpected(user, ApprovalRef.fromCode(code, body.getYear(), body.getMonth(), body.getOrgId()), body.getInstanceId(), body.getTaskId(), body.getVersion(), ApprovalAction.TRANSFER, body.getComment(), null, body.getToUsername());
        return ApiResult.ok(approvalQueries.board(user, code, body.getYear(), body.getMonth(), body.getOrgId()));
    }

    @GetMapping("/api/flows/trail")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<java.util.List<Map<String, Object>>> trail(
            @RequestParam String flow,
            @RequestParam int year,
            @RequestParam(defaultValue = "0") int month,
            @RequestParam(defaultValue = "0") long orgId
    ) {
        String code = flowCode(flow);
        return ApiResult.ok(approvalQueries.trail(authService.requireUser(), code, year, month, orgId));
    }

    @GetMapping("/api/snapshots/list")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<List<Map<String, Object>>> snapshots() {
        return ApiResult.ok(snapshotService.list(authService.requireUser()));
    }

    @GetMapping("/api/snapshots")
    @SaCheckPermission("workbench:home:list")
    public ApiResult<Map<String, Object>> snapshot(
            @RequestParam int year,
            @RequestParam(required = false) Integer month,
            @RequestParam(defaultValue = "SUMMARY") String kind
    ) {
        return ApiResult.ok(snapshotService.read(authService.requireUser(), year, month, kind));
    }

    private static String flowCode(String flow) {
        return switch (flow) {
            case "YEAR", FlowService.YEAR_LOCK -> FlowService.YEAR_LOCK;
            case "MONTH", FlowService.MONTH_CLOSE -> FlowService.MONTH_CLOSE;
            default -> throw new IllegalArgumentException("审批业务类型不正确");
        };
    }

    @Data
    public static class FlowBody {
        private Long instanceId;
        private Long taskId;
        private Integer version;
        private String flow;
        private int year;
        private int month;
        private long orgId;
        private String toUsername;
        private String comment;
    }
}
