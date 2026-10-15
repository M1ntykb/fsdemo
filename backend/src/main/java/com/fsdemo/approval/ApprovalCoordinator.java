package com.fsdemo.approval;

import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ConflictException;
import com.fsdemo.common.ForbiddenException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/** 唯一写入口：业务锁、流程版本、业务状态、操作记录和快照共享一个事务。 */
@Service
@RequiredArgsConstructor
public class ApprovalCoordinator {
    private final FlowService flow;
    private final ApprovalQueryService queries;
    private final List<ApprovalBusinessHandler> handlers;
    private ApprovalBusinessHandler handler(ApprovalRef ref) { return handlers.stream().filter(h->h.flow().equals(ref.flow())).findFirst().orElseThrow(()->new IllegalArgumentException("审批业务未接入")); }
    @Transactional(readOnly=true)
    public ApprovalView.Summary context(LoginUser user,ApprovalRef ref) {
        flow.assertReadable(user,ref); ApprovalBusinessHandler business=handler(ref);FsFlowInstance instance=flow.latest(ref);String status=business.status(ref);
        boolean canSubmit=business.canSubmit(user,ref) && !"SUBMITTED".equals(status) && !("YEAR".equals(ref.flow()) && "LOCKED".equals(status));
        return queries.summary(user,ref,instance,status,canSubmit,business.changes(ref));
    }
    @Transactional(readOnly=true)
    public ApprovalView.Detail detail(LoginUser user,long id) {
        FsFlowInstance instance=flow.requireInstance(id);flow.assertReadable(user,instance.ref());ApprovalBusinessHandler business=handler(instance.ref());
        FsFlowInstance latest=flow.latest(instance.ref());
        return queries.detail(user,instance,business.status(instance.ref()),latest!=null && Objects.equals(latest.getId(),id) ? business.changes(instance.ref()) : List.of());
    }
    @Transactional
    public ApprovalView.Summary submit(LoginUser user,ApprovalRef ref,String comment) {
        flow.assertReadable(user,ref);flow.assertActorActive(user);ApprovalPermissions.assertAction(user,ref,ApprovalAction.SUBMIT);
        ApprovalBusinessHandler business=handler(ref);if(!business.canSubmit(user,ref)) throw new ForbiddenException("不能提交此业务的审批申请");
        String note=FlowService.comment(ApprovalAction.SUBMIT,comment);business.lock(ref);
        if(flow.active(ref)!=null) throw new ConflictException("该业务已有进行中的审批，不能重复提交");
        note=business.prepareSubmit(user,ref,note);
        try { flow.start(user,ref,note); } catch(DataIntegrityViolationException ex) { throw new ConflictException("该业务已有审批申请，请刷新确认"); }
        business.apply(user,ref,ApprovalAction.SUBMIT,null,note);return context(user,ref);
    }
    @Transactional
    public ApprovalView.Summary act(LoginUser user,long id,Long taskId,Integer version,ApprovalAction action,String comment,String targetNode,String toUsername) {
        if (action == null || action == ApprovalAction.SUBMIT) throw new IllegalArgumentException("审批动作不正确");
        FsFlowInstance row=flow.requireInstance(id);flow.assertReadable(user,row.ref());flow.assertActorActive(user);
        String note=FlowService.comment(action,comment);ApprovalBusinessHandler business=handler(row.ref());business.lock(row.ref());
        row=flow.requireInstance(id);
        String target=flow.transition(user,row,taskId,version,action,note,targetNode,toUsername);
        business.apply(user,row.ref(),action,target,note);return context(user,row.ref());
    }
    /** 旧接口只做参数与响应适配，不能重新实现流转。 */
    @Transactional
    public ApprovalView.Summary compatibility(LoginUser user,ApprovalRef ref,ApprovalAction action,String comment,String target,String person) {
        if(action==ApprovalAction.SUBMIT) return submit(user,ref,comment);
        flow.assertReadable(user,ref);ApprovalBusinessHandler business=handler(ref);business.lock(ref);
        FsFlowInstance row=flow.active(ref);if(row==null) throw new IllegalArgumentException(action==ApprovalAction.COMPLETE ? ("YEAR".equals(ref.flow()) ? "未到财务主任节点，不能锁定" : "未到财务主任节点，不能确认初稿") : "当前没有待办申请");
        FsFlowTask task=flow.openTask(row.getId());if(task==null) throw new IllegalArgumentException("当前没有待办申请");
        return act(user,row.getId(),task.getId(),row.getRevision(),action,comment,target,person);
    }
    @Transactional
    public ApprovalView.Summary compatibilityWithdraw(LoginUser user,ApprovalRef ref) {
        flow.assertReadable(user,ref);handler(ref).lock(ref);FsFlowInstance row=flow.active(ref);
        if(row==null) throw new IllegalArgumentException("当前不能撤回");
        List<FsFlowTrail> rows=flow.trails(row.getId());
        ApprovalAction action=flow.canWithdraw(user,row,rows) ? ApprovalAction.WITHDRAW : ApprovalAction.UNDO;
        return compatibility(user,ref,action,null,null,null);
    }
    /** 兼容HTTP入口也必须携带客户端预期值，禁止把旧请求绑定到新轮次。 */
    @Transactional
    public ApprovalView.Summary compatibilityExpected(LoginUser user, ApprovalRef ref, Long instanceId, Long taskId, Integer version,
            ApprovalAction action, String comment, String target, String person) {
        flow.assertReadable(user,ref);
        if (action == ApprovalAction.SUBMIT) return submit(user,ref,comment);
        if (instanceId == null || taskId == null || version == null) {
            if (action == ApprovalAction.COMPLETE && flow.active(ref) == null)
                throw new IllegalArgumentException("YEAR".equals(ref.flow()) ? "未到财务主任节点，不能锁定" : "未到财务主任节点，不能确认初稿");
            throw new ConflictException("兼容办理请求缺少预期实例、任务或版本，请刷新后重试");
        }
        FsFlowInstance expected=flow.requireInstance(instanceId);
        if (!expected.ref().equals(ref)) throw new ConflictException("审批申请与业务范围不一致，请刷新后重试");
        return act(user,instanceId,taskId,version,action,comment,target,person);
    }
    @Transactional
    public ApprovalView.Summary compatibilityWithdrawExpected(LoginUser user,ApprovalRef ref,Long instanceId,Long taskId,Integer version,String comment) {
        flow.assertReadable(user,ref);
        if(instanceId==null || taskId==null || version==null) throw new ConflictException("兼容撤回请求缺少预期实例、任务或版本，请刷新后重试");
        FsFlowInstance row=flow.requireInstance(instanceId);
        if(!row.ref().equals(ref)) throw new ConflictException("审批申请与业务范围不一致，请刷新后重试");
        FsFlowTask task=flow.openTask(row.getId());
        if (!"RUNNING".equals(row.getStatus()) || !Objects.equals(row.getRevision(), version)
                || task == null || !Objects.equals(task.getId(), taskId))
            throw new ConflictException("审批任务已变化，请刷新后重试");
        List<FsFlowTrail> rows=flow.trails(row.getId());
        ApprovalAction action=flow.canWithdraw(user,row,rows) ? ApprovalAction.WITHDRAW : ApprovalAction.UNDO;
        if (action == ApprovalAction.UNDO && !flow.canUndo(user,row,rows))
            throw new ForbiddenException("只能撤销自己最近且下游尚未办理的审批");
        return compatibilityExpected(user,ref,instanceId,taskId,version,action,comment,null,null);
    }

    public List<ApprovalView.Target> targets(LoginUser user,long id) { return flow.targets(user,flow.requireInstance(id)); }
    public List<ApprovalView.Person> candidates(LoginUser user,long id) { return flow.candidates(user,flow.requireInstance(id)); }
}
