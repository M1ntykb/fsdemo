package com.fsdemo.approval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 查询投影不依赖业务服务；权限过滤发生在LIMIT前，显示信息及轨迹按页批量读取。 */
@Service
@RequiredArgsConstructor
public class ApprovalQueryService {
    private final FlowService flow;
    private final FsFlowTrailMapper history;
    private final JdbcTemplate jdbc;

    public ApprovalView.Summary summary(LoginUser user, ApprovalRef ref, FsFlowInstance instance, String businessStatus,
                                         boolean canSubmit, List<Map<String,Object>> changes) {
        flow.assertReadable(user,ref);
        FsFlowTask task=instance==null ? null : flow.openTask(instance.getId());
        List<FsFlowDef> defs=flow.definitions(ref.flowCode(),instance==null ? flow.currentVersion(ref.flowCode()) : instance.getDefVersion());
        List<FsFlowTrail> rows=instance==null ? List.of() : flow.trails(instance.getId());
        String orgName="YEAR".equals(ref.flow()) ? "考核年" : jdbc.queryForObject("SELECT dept_name FROM sys_dept WHERE dept_id=?",String.class,ref.orgId());
        String handler=null;
        if(task!=null) handler=task.getAssigneeUsername()==null ? defs.stream().filter(d->d.getNodeCode().equals(task.getNodeCode())).map(d->FlowService.roleTitle(d.getAssigneeRole())).findFirst().orElse(null) : flow.displayName(task.getAssigneeUsername());
        return build(user,ref,instance,task,defs,rows,businessStatus,orgName,handler,canSubmit,changes);
    }
    private ApprovalView.Summary build(LoginUser user, ApprovalRef ref, FsFlowInstance instance, FsFlowTask task,
            List<FsFlowDef> defs,List<FsFlowTrail> rows,String businessStatus,String orgName,String handler,boolean canSubmit,List<Map<String,Object>> changes) {
        List<ApprovalAction> actions=new ArrayList<>(flow.available(user,instance,task,rows,defs));
        if(canSubmit && (instance==null || !FlowService.RUNNING.equals(instance.getStatus())) && ApprovalPermissions.allows(user,ref,ApprovalAction.SUBMIT)) actions.add(0,ApprovalAction.SUBMIT);
        if("YEAR".equals(ref.flow()) && "LOCKED".equals(businessStatus)) actions.clear();
        int version=instance==null ? (defs.isEmpty()?0:defs.getFirst().getVersion()) : instance.getDefVersion();
        return new ApprovalView.Summary(ref.flow(),ref.year(),ref.month(),ref.orgId(),orgName,instance==null ? null : instance.getId(),
                instance==null ? 0 : instance.getRoundNo(),version,instance==null ? "DRAFT" : instance.getStatus(),businessStatus,
                task==null ? null : task.getNodeCode(),task==null ? null : FlowService.nodeLabel(ref,task.getNodeCode(),version),handler,
                instance==null ? null : instance.getInitiatedBy(),instance==null ? null : instance.getInitiatorName(),
                instance==null ? null : instance.getStartedAt(),instance==null ? null : instance.getFinishedAt(),task==null ? null : task.getId(),
                instance==null ? null : instance.getRevision(),List.copyOf(actions),changes);
    }
    public ApprovalView.Detail detail(LoginUser user, FsFlowInstance instance, String businessStatus, List<Map<String,Object>> changes) {
        flow.assertReadable(user,instance.ref());
        FsFlowTask task=flow.openTask(instance.getId()); List<FsFlowTrail> rows=flow.trails(instance.getId());
        List<FsFlowDef> defs=flow.definitions(instance.getFlowCode(),instance.getDefVersion());
        return new ApprovalView.Detail(summary(user,instance.ref(),instance,businessStatus,false,changes),flow.nodes(instance,task,rows,defs),flow.timeline(instance,rows));
    }
    public ApprovalView.Page list(LoginUser user, ApprovalView.Filter filter) {
        flow.assertActorActive(user);
        if(!ApprovalPermissions.has(user,"approval:list","workbench:home:list")) throw new ForbiddenException("没有查看审批中心的权限");
        StringBuilder where=new StringBuilder(" WHERE 1=1"); List<Object> args=new ArrayList<>();
        boolean yearVisible=user.isFullAccess() && ApprovalPermissions.has(user,"perf:line:list","perf:line:edit","perf:year:lock");
        if(!user.isFullAccess()) { where.append(" AND i.flow_code='MONTH_CLOSE' AND i.org_id=?"); args.add(user.getOrgId()); }
        else if(!yearVisible) where.append(" AND i.flow_code='MONTH_CLOSE'");
        switch(filter.tab()) {
            case "todo" -> {
                where.append(" AND i.status='RUNNING' AND t.status='OPEN'");
                ApprovalRef monthRef=new ApprovalRef("MONTH",2000,1,1),yearRef=new ApprovalRef("YEAR",2000,0,0);
                boolean anyNode=ApprovalPermissions.allows(user,monthRef,ApprovalAction.RETURN)
                        || ApprovalPermissions.allows(user,monthRef,ApprovalAction.TRANSFER);
                boolean agree=ApprovalPermissions.allows(user,monthRef,ApprovalAction.AGREE);
                where.append(" AND (?=1 OR (t.node_code<>'LOCK' AND ?=1) OR (t.node_code='LOCK' AND ((i.flow_code='MONTH_CLOSE' AND ?=1) OR (i.flow_code='YEAR_LOCK' AND ?=1))))");
                args.add(anyNode?1:0);args.add(agree?1:0);
                args.add(ApprovalPermissions.allows(user,monthRef,ApprovalAction.COMPLETE)?1:0);
                args.add(ApprovalPermissions.allows(user,yearRef,ApprovalAction.COMPLETE)?1:0);
                if(!"SUPER_ADMIN".equals(user.getRoleCode())) {
                    where.append(" AND ((t.assignee_username IS NULL AND d.assignee_role=?) OR (t.assignee_username=? AND (d.assignee_role=? OR (d.assignee_role='DEPUTY_DIRECTOR' AND ?='DIRECTOR_ASSISTANT'))))");
                    args.add(user.getRoleCode()); args.add(user.getUsername()); args.add(user.getRoleCode()); args.add(user.getRoleCode());
                }
            }
            case "done" -> { where.append(" AND EXISTS(SELECT 1 FROM fs_flow_trail h WHERE h.instance_id=i.id AND h.username=? AND h.action IN ('AGREE','RETURN','RETURN_TO','TRANSFER','UNDO','LOCK'))"); args.add(user.getUsername()); }
            case "mine" -> { where.append(" AND i.initiated_by=?"); args.add(user.getUsername()); }
            default -> throw new IllegalArgumentException("审批页签不正确");
        }
        if(filter.flow()!=null && !filter.flow().isBlank()) { where.append(" AND i.flow_code=?"); args.add("YEAR".equals(filter.flow()) ? FlowService.YEAR_LOCK : FlowService.MONTH_CLOSE); }
        if(filter.orgId()!=null) { where.append(" AND i.org_id=?"); args.add(filter.orgId()); }
        if(filter.year()!=null) { where.append(" AND i.biz_year=?"); args.add(filter.year()); }
        if(filter.month()!=null) { where.append(" AND i.biz_month=?"); args.add(filter.month()); }
        if(filter.status()!=null && !filter.status().isBlank()) { where.append(" AND i.status=?"); args.add(filter.status()); }
        String from=" FROM fs_flow_instance i LEFT JOIN fs_flow_task t ON t.instance_id=i.id AND t.status='OPEN' "
                + "LEFT JOIN fs_flow_def d ON d.flow_code=i.flow_code AND d.version=i.def_version AND d.node_code=t.node_code ";
        Long count=jdbc.queryForObject("SELECT COUNT(DISTINCT i.id)"+from+where,Long.class,args.toArray()); long total=count==null ? 0 : count;
        long offset=(long)(filter.page()-1)*filter.pageSize();
        if(offset>=total) return new ApprovalView.Page(List.of(),total,filter.page(),filter.pageSize());
        String sql="SELECT i.*,t.id AS task_id,t.node_code AS current_node,t.assignee_username,d.assignee_role,"+
                "unit.dept_name AS org_name,person.nick_name AS handler_name,"+
                "CASE WHEN i.flow_code='YEAR_LOCK' THEN COALESCE(y.status,'OPEN') ELSE COALESCE(p.status,'DRAFT') END AS business_status"+
                from+" LEFT JOIN sys_dept unit ON unit.dept_id=i.org_id LEFT JOIN sys_user person ON person.user_name=t.assignee_username AND person.del_flag=0 "+
                "LEFT JOIN fs_period_status p ON p.period_year=i.biz_year AND p.period_month=i.biz_month AND p.org_id=i.org_id AND i.flow_code='MONTH_CLOSE' "+
                "LEFT JOIN fs_perf_year y ON y.period_year=i.biz_year AND i.flow_code='YEAR_LOCK' "+where+" ORDER BY i.started_at DESC,i.id DESC LIMIT ? OFFSET ?";
        List<Object> pageArgs=new ArrayList<>(args);pageArgs.add(filter.pageSize());pageArgs.add(offset);
        List<Map<String,Object>> records=jdbc.queryForList(sql,pageArgs.toArray());
        List<Long> ids=records.stream().map(r->number(r,"id").longValue()).toList();
        Map<Long,List<FsFlowTrail>> trails=new HashMap<>();
        for(FsFlowTrail trail:flow.trailsFor(ids)) trails.computeIfAbsent(trail.getInstanceId(),k->new ArrayList<>()).add(trail);
        Map<String,List<FsFlowDef>> definitions=new HashMap<>();
        for(FsFlowDef def:flow.allDefinitions()) definitions.computeIfAbsent(def.getFlowCode()+":"+def.getVersion(),k->new ArrayList<>()).add(def);
        List<ApprovalView.Summary> views=new ArrayList<>();
        for(Map<String,Object> record:records) {
            FsFlowInstance instance=instance(record); FsFlowTask task=null;
            if(record.get("task_id")!=null) {
                task=new FsFlowTask();task.setId(number(record,"task_id").longValue());task.setInstanceId(instance.getId());task.setFlowCode(instance.getFlowCode());
                task.setDefVersion(instance.getDefVersion());task.setBizYear(instance.getBizYear());task.setBizMonth(instance.getBizMonth());task.setOrgId(instance.getOrgId());
                task.setNodeCode(text(record,"current_node"));task.setAssigneeUsername(text(record,"assignee_username"));task.setStatus(FlowService.OPEN);
            }
            String handler=text(record,"handler_name");if(handler==null) handler=task!=null && task.getAssigneeUsername()!=null ? task.getAssigneeUsername() : FlowService.roleTitle(text(record,"assignee_role"));
            String orgName=FlowService.YEAR_LOCK.equals(instance.getFlowCode()) ? "考核年" : text(record,"org_name");
            views.add(build(user,instance.ref(),instance,task,definitions.getOrDefault(instance.getFlowCode()+":"+instance.getDefVersion(),List.of()),
                    trails.getOrDefault(instance.getId(),List.of()),text(record,"business_status"),orgName,handler,false,List.of()));
        }
        return new ApprovalView.Page(views,total,filter.page(),filter.pageSize());
    }
    private static FsFlowInstance instance(Map<String,Object> r) {
        FsFlowInstance i=new FsFlowInstance(); i.setId(number(r,"id").longValue());i.setFlowCode(text(r,"flow_code"));i.setDefVersion(number(r,"def_version").intValue());
        i.setBizYear(number(r,"biz_year").intValue());i.setBizMonth(number(r,"biz_month").intValue());i.setOrgId(number(r,"org_id").longValue());i.setRoundNo(number(r,"round_no").intValue());
        i.setStatus(text(r,"status"));i.setInitiatedBy(text(r,"initiated_by"));i.setInitiatorName(text(r,"initiator_name"));i.setStartedAt(date(r.get("started_at")));i.setFinishedAt(date(r.get("finished_at")));i.setRevision(number(r,"revision").intValue());return i;
    }
    private static Number number(Map<String,Object> r,String key) { return (Number)r.get(key); }
    private static String text(Map<String,Object> r,String key) { Object value=r.get(key);return value==null ? null : value.toString(); }
    private static LocalDateTime date(Object value) { return value instanceof Timestamp t ? t.toLocalDateTime() : value instanceof LocalDateTime l ? l : null; }
    public List<Map<String,Object>> todos(LoginUser user) {
        ApprovalView.Page page=list(user,new ApprovalView.Filter("todo",null,null,null,null,null,1,50));
        return page.rows().stream().map(row->{ Map<String,Object> item=new LinkedHashMap<>();item.put("orgId",row.orgId());item.put("orgName",row.orgName());item.put("year",row.year());item.put("month",row.month());
            item.put("node",row.currentNode());item.put("nodeLabel",row.currentNodeLabel());item.put("status",row.currentNode());item.put("instanceId",row.instanceId());return item; }).toList();
    }
    public Map<String,Object> board(LoginUser user,String code,int year,int month,long orgId) {
        ApprovalRef ref=ApprovalRef.fromCode(code,year,month,orgId);flow.assertReadable(user,ref);FsFlowInstance instance=flow.latest(ref);
        if(instance==null) {
            Map<String,Object> blank=new LinkedHashMap<>();blank.put("node",null);blank.put("canAct",false);blank.put("canWithdraw",false);blank.put("nodes",List.of());blank.put("opinions",List.of());return blank;
        }
        FsFlowTask task=flow.openTask(instance.getId());List<FsFlowTrail> rows=flow.trails(instance.getId());List<FsFlowDef> defs=flow.definitions(code,instance.getDefVersion());
        Map<String,Object> view=new LinkedHashMap<>();view.put("node",task==null ? null : task.getNodeCode());view.put("canAct",flow.canAct(user,task,defs));view.put("instanceId",instance.getId());view.put("taskId",task==null?null:task.getId());view.put("version",instance.getRevision());
        view.put("canWithdraw",flow.canWithdraw(user,instance,rows)||flow.canUndo(user,instance,rows));view.put("nodes",flow.nodes(instance,task,rows,defs));
        List<Map<String,Object>> opinions=new ArrayList<>();
        for(FsFlowDef def:defs) {
            FsFlowTrail last=null; for(FsFlowTrail t:rows) if(def.getNodeCode().equals(t.getNodeCode())) last=t;
            Map<String,Object> opinion=new LinkedHashMap<>();opinion.put("code",def.getNodeCode());opinion.put("label",FlowService.nodeLabel(ref,def.getNodeCode(),instance.getDefVersion()).replace("审核","意见"));
            opinion.put("action",last==null ? null : last.getAction());opinion.put("displayName",last==null ? null : last.getDisplayName()==null ? last.getUsername() : last.getDisplayName());
            opinion.put("comment",last==null ? null : legacyComment(last));opinion.put("at",last==null ? null : last.getCreatedAt());opinions.add(opinion);
        }
        view.put("opinions",opinions); return view;
    }
    private static String legacyComment(FsFlowTrail row) {
        if(!"TRANSFER".equals(row.getAction()) || row.getTargetUsername()==null) return row.getCommentText();
        String name=row.getTargetDisplayName()==null ? row.getTargetUsername() : row.getTargetDisplayName();
        return "转交给"+name+(row.getCommentText()==null ? "" : "："+row.getCommentText());
    }
    public List<Map<String,Object>> trail(LoginUser user,String code,int year,int month,long orgId) {
        ApprovalRef ref=ApprovalRef.fromCode(code,year,month,orgId);flow.assertReadable(user,ref);
        List<FsFlowTrail> rows=history.selectList(new LambdaQueryWrapper<FsFlowTrail>().eq(FsFlowTrail::getFlowCode,code).eq(FsFlowTrail::getBizYear,year)
                .eq(FsFlowTrail::getBizMonth,month).eq(FsFlowTrail::getOrgId,orgId).orderByAsc(FsFlowTrail::getId));
        return rows.stream().map(row->{Map<String,Object> item=new LinkedHashMap<>();item.put("id",row.getId());item.put("instanceId",row.getInstanceId());item.put("node",row.getNodeCode());item.put("action",row.getAction());
            item.put("username",row.getUsername());item.put("roleCode",row.getRoleCode());item.put("comment",legacyComment(row));item.put("createdAt",row.getCreatedAt());return item;}).toList();
    }
}
