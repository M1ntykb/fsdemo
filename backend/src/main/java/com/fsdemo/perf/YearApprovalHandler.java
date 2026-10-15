package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalBusinessHandler;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ConflictException;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.period.SnapshotService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class YearApprovalHandler implements ApprovalBusinessHandler {
    private final FsPerfYearMapper years;
    private final FsPerfLineMapper lines;
    private final FsPerfAnnexMapper annexes;
    private final ObjectMapper json;
    private final SnapshotService snapshots;
    private final OperLogService logs;
    public String flow() { return "YEAR"; }
    public void lock(ApprovalRef ref) {
        if(find(ref.year())==null) {
            FsPerfYear row=new FsPerfYear(); row.setPeriodYear(ref.year()); row.setStatus("OPEN");
            try { years.insert(row); } catch (DuplicateKeyException ignored) { /* 并发建立年度由唯一键和行锁串行化。 */ }
        }
        years.lockYear(ref.year());
    }
    private FsPerfYear find(int year) { return years.selectOne(new LambdaQueryWrapper<FsPerfYear>().eq(FsPerfYear::getPeriodYear,year)); }
    public String status(ApprovalRef ref) { FsPerfYear row=find(ref.year()); return row==null ? "OPEN" : row.getStatus(); }
    public boolean canSubmit(LoginUser user, ApprovalRef ref) { return user.isFullAccess(); }
    public String prepareSubmit(LoginUser user, ApprovalRef ref, String comment) {
        if(!canSubmit(user,ref)) throw new ForbiddenException("仅机关财务可提交考核年度");
        if("LOCKED".equals(status(ref))) throw new IllegalArgumentException("考核年度已锁定");
        return comment==null ? "提交考核年" : comment;
    }
    public void apply(LoginUser user, ApprovalRef ref, ApprovalAction action, String target, String comment) {
        FsPerfYear row=find(ref.year());
        if(row==null || "LOCKED".equals(row.getStatus())) throw new IllegalArgumentException("考核年度已锁定");
        if(action==ApprovalAction.COMPLETE) {
            assertReady(ref.year());
            row.setStatus("LOCKED"); row.setLockedBy(user.getUsername()); row.setLockedAt(LocalDateTime.now()); years.updateById(row);
            snapshots.captureYear(user,ref.year());
        }
        logs.record(user, action==ApprovalAction.COMPLETE ? "LOCK" : action.name(),"考核年",ref.year(),null,null,
                action==ApprovalAction.COMPLETE ? "锁定考核年" : "审批办理");
    }
    /** 沿用原年度锁定校验：不修改附表列号、公式或考核计算。 */
    private void assertReady(int year) {
        List<FsPerfLine> rows=lines.selectList(new LambdaQueryWrapper<FsPerfLine>().eq(FsPerfLine::getPeriodYear,year).eq(FsPerfLine::getRowKind,"DATA"));
        Set<String> seen=new HashSet<>();
        for(FsPerfLine line:rows) {
            if(line.getProjectId()==null || line.getProjectId().isBlank() || line.getBizYear()==null) throw new IllegalArgumentException("考核行缺少项目或业务年度，不能锁定");
            if(line.getProjectName()==null || line.getProjectName().isBlank()) throw new IllegalArgumentException("考核行缺少项目名称，不能锁定");
            String key=line.getOrgId()+":"+line.getProjectId().trim()+":"+line.getBizYear();
            if(!seen.add(key)) throw new ConflictException("同一单位同一考核年下，同一项目的同一业务年度只能有一行");
        }
        for(FsPerfAnnex stored:annexes.selectList(new LambdaQueryWrapper<FsPerfAnnex>().eq(FsPerfAnnex::getPeriodYear,year))) {
            if(retiredAnnex(stored.getSheetCode())) continue;
            PerfAnnexSheet sheet=PerfAnnexSheet.parse(stored.getSheetCode());
            String key=switch(sheet) {
                case COST_FEE -> "c05";
                case RESEARCH -> "c09"; case ASSET -> "c12";
                case SELFFUND,OFFBOOK,AR,PREPAY,PROFIT_FEE -> null;
            };
            if(key==null) continue;
            Map<String,Object> original=readAnnex(stored.getDataJson()); Map<String,Object> copy=new LinkedHashMap<>(original); PerfAnnexMath.apply(sheet,copy);
            var left=PerfJsonRows.money(original.get(key)); var right=PerfJsonRows.money(copy.get(key));
            if((left==null)!=(right==null) || (left!=null && left.compareTo(right)!=0)) throw new IllegalArgumentException("附表公式未算完，请先保存附表后再锁定");
        }
    }
    /** 企业编、事业编的工资和统筹已从考核附表拿掉。旧行留在库里，锁定时不再核对。 */
    private static boolean retiredAnnex(String code) {
        return "WAGE_ENT".equals(code) || "WAGE_INST".equals(code)
                || "SOCIAL_ENT".equals(code) || "SOCIAL_INST".equals(code);
    }
    private Map<String,Object> readAnnex(String value) {
        try { return json.readValue(value,new TypeReference<>(){}); }
        catch(Exception ex) { throw new IllegalArgumentException("附表数据无法读取，不能锁定"); }
    }
}
