package com.fsdemo.approval;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.fsdemo.auth.AuthService;
import com.fsdemo.common.ApiResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/approvals")
@RequiredArgsConstructor
public class ApprovalController {
    private final AuthService auth;
    private final ApprovalCoordinator approvals;
    private final ApprovalQueryService queries;
    @GetMapping
    @SaCheckPermission(value={"approval:list","workbench:home:list"},mode=SaMode.OR)
    public ApiResult<ApprovalView.Page> list(@RequestParam(defaultValue="todo") String tab,@RequestParam(required=false) String flow,
            @RequestParam(required=false) Long orgId,@RequestParam(required=false) Integer year,@RequestParam(required=false) Integer month,
            @RequestParam(required=false) String status,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int pageSize) {
        return ApiResult.ok(queries.list(auth.requireUser(),new ApprovalView.Filter(tab,flow,orgId,year,month,status,page,pageSize)));
    }
    @GetMapping("/context")
    @SaCheckPermission(value={"approval:query","workbench:home:list"},mode=SaMode.OR)
    public ApiResult<ApprovalView.Summary> context(@RequestParam String flow,@RequestParam int year,@RequestParam(defaultValue="0") int month,@RequestParam(defaultValue="0") long orgId) {
        return ApiResult.ok(approvals.context(auth.requireUser(),new ApprovalRef(flow,year,month,orgId)));
    }
    @GetMapping("/{id}")
    @SaCheckPermission(value={"approval:query","workbench:home:list"},mode=SaMode.OR)
    public ApiResult<ApprovalView.Detail> detail(@PathVariable long id) { return ApiResult.ok(approvals.detail(auth.requireUser(),id)); }
    @GetMapping("/{id}/targets")
    public ApiResult<List<ApprovalView.Target>> targets(@PathVariable long id) { return ApiResult.ok(approvals.targets(auth.requireUser(),id)); }
    @GetMapping("/{id}/candidates")
    public ApiResult<List<ApprovalView.Person>> candidates(@PathVariable long id) { return ApiResult.ok(approvals.candidates(auth.requireUser(),id)); }
    @PostMapping("/submit")
    public ApiResult<ApprovalView.Summary> submit(@RequestBody Submit body) {
        return ApiResult.ok(approvals.submit(auth.requireUser(),new ApprovalRef(body.flow(),body.year(),body.month(),body.orgId()),body.comment()));
    }
    @PostMapping("/{id}/actions")
    public ApiResult<ApprovalView.Summary> action(@PathVariable long id,@RequestBody Action body) {
        return ApiResult.ok(approvals.act(auth.requireUser(),id,body.taskId(),body.version(),body.action(),body.comment(),body.targetNode(),body.toUsername()));
    }
    public record Submit(String flow,int year,int month,long orgId,String comment) {}
    public record Action(ApprovalAction action,Long taskId,Integer version,String comment,String targetNode,String toUsername) {}
}
