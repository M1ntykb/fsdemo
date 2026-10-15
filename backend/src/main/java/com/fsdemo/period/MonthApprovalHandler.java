package com.fsdemo.period;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalBusinessHandler;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ConflictException;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class MonthApprovalHandler implements ApprovalBusinessHandler {
    private final FsPeriodStatusMapper periods;
    private final SysDeptMapper departments;
    private final PeriodBaselineService baseline;
    private final SnapshotService snapshots;
    private final OperLogService logs;
    public String flow() { return "MONTH"; }
    public void lock(ApprovalRef ref) {
        SysDept unit = departments.selectById(ref.orgId());
        if(unit==null || !Objects.equals(unit.getFillable(), 1)) throw new IllegalArgumentException("请选择有效填报单位");
        if (find(ref)==null) {
            FsPeriodStatus row=new FsPeriodStatus(); row.setPeriodYear(ref.year()); row.setPeriodMonth(ref.month()); row.setOrgId(ref.orgId());
            row.setStatus("DRAFT"); row.setReturned(0); row.setUpdatedAt(LocalDateTime.now());
            try { periods.insert(row); } catch (DuplicateKeyException ignored) { /* 同时建立账期时，由唯一键和随后行锁串行化。 */ }
        }
        periods.lockPeriod(ref.year(),ref.month(),ref.orgId());
    }
    private FsPeriodStatus find(ApprovalRef ref) {
        return periods.selectOne(new LambdaQueryWrapper<FsPeriodStatus>().eq(FsPeriodStatus::getPeriodYear,ref.year())
                .eq(FsPeriodStatus::getPeriodMonth,ref.month()).eq(FsPeriodStatus::getOrgId,ref.orgId()));
    }
    public String status(ApprovalRef ref) { FsPeriodStatus row=find(ref); return row==null ? "DRAFT" : row.getStatus(); }
    public boolean canSubmit(LoginUser user, ApprovalRef ref) {
        return List.of("CASHIER","COMPREHENSIVE","SUPER_ADMIN").contains(user.getRoleCode())
                && (user.isFullAccess() || Objects.equals(user.getOrgId(),ref.orgId()));
    }
    public String prepareSubmit(LoginUser user, ApprovalRef ref, String comment) {
        if(!canSubmit(user,ref)) throw new ForbiddenException("由经营单位综合员提交");
        String current=status(ref);
        if("SUBMITTED".equals(current)) throw new ConflictException("该账期已有进行中的审批");
        boolean changed="LOCKED".equals(current) && baseline.hasBaseline(ref.year(),ref.month(),ref.orgId());
        if(changed && baseline.changes(ref.year(),ref.month(),ref.orgId()).isEmpty()) throw new IllegalArgumentException("相对已通过的初稿没有修改");
        return comment==null ? (changed ? "变更初审" : "初审") : comment;
    }
    public void apply(LoginUser user, ApprovalRef ref, ApprovalAction action, String target, String comment) {
        FsPeriodStatus row=find(ref);
        if(row==null) throw new IllegalArgumentException("账期不存在");
        switch(action) {
            case SUBMIT, UNDO -> { row.setStatus("SUBMITTED"); row.setReturned(0); }
            case WITHDRAW -> { row.setStatus("DRAFT"); row.setReturned(0); }
            case RETURN, RETURN_TO -> { row.setStatus("SUBMIT".equals(target) ? "DRAFT" : "SUBMITTED"); row.setReturned("SUBMIT".equals(target) ? 1 : 0); }
            case COMPLETE -> { row.setStatus("LOCKED"); row.setReturned(0); }
            case AGREE, TRANSFER -> { row.setStatus("SUBMITTED"); }
        }
        row.setUpdatedBy(user.getUsername()); row.setUpdatedAt(LocalDateTime.now()); periods.updateById(row);
        logs.record(user, action==ApprovalAction.COMPLETE ? "LOCK" : action.name(), "月度账期",ref.year(),ref.month(),ref.orgId(),
                action==ApprovalAction.COMPLETE ? "初稿通过" : "审批办理");
        if(action==ApprovalAction.COMPLETE) {
            baseline.rememberPassed(ref.year(),ref.month(),ref.orgId());
            snapshots.captureMonth(user,ref.year(),ref.month());
        }
    }
    public List<Map<String,Object>> changes(ApprovalRef ref) {
        return baseline.changes(ref.year(),ref.month(),ref.orgId());
    }
}
