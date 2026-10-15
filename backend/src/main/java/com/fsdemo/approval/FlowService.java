package com.fsdemo.approval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ConflictException;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.system.SysDeptMapper;
import com.fsdemo.system.SysUser;
import com.fsdemo.system.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 审批核心只管理实例、任务与轨迹，不保存业务表、不计算业务数据。 */
@Service
@RequiredArgsConstructor
public class FlowService {
    public static final String MONTH_CLOSE = "MONTH_CLOSE", YEAR_LOCK = "YEAR_LOCK";
    public static final String SUBMIT = "SUBMIT", OPS = "OPS", MANAGER = "MANAGER", REVIEW = "REVIEW", DEPUTY = "DEPUTY", LOCK = "LOCK";
    public static final String OPEN = "OPEN", DONE = "DONE", RUNNING = "RUNNING";
    private static final Set<String> DECISIONS = Set.of("AGREE", "RETURN", "RETURN_TO", "LOCK");
    private final FsFlowDefMapper defsMapper;
    private final FsFlowTaskMapper tasks;
    private final FsFlowTrailMapper history;
    private final FsFlowInstanceMapper instances;
    private final SysDeptMapper departments;
    private final SysUserMapper users;
    private final JdbcTemplate jdbc;

    public void assertReadable(LoginUser user, ApprovalRef ref) {
        assertActorActive(user);
        if (!ApprovalPermissions.canRead(user)) throw new ForbiddenException("没有查看审批的权限");
        if (!inScope(user, ref)) throw new ForbiddenException("仅可查看权限范围内的审批");
        if ("YEAR".equals(ref.flow()) && !ApprovalPermissions.has(user, "perf:line:list", "perf:line:edit", "perf:year:lock"))
            throw new ForbiddenException("没有查看年度审批的权限");
        if ("MONTH".equals(ref.flow()) && departments.selectById(ref.orgId()) == null)
            throw new IllegalArgumentException("审批单位不存在");
    }
    static boolean inScope(LoginUser user, ApprovalRef ref) {
        return "YEAR".equals(ref.flow()) ? user.isFullAccess()
                : user.isFullAccess() || Objects.equals(user.getOrgId(), ref.orgId());
    }
    void assertActorActive(LoginUser user) {
        SysUser stored = users.selectById(user.getUserId());
        if (stored == null || !"0".equals(stored.getStatus()) || !Objects.equals(stored.getUserName(), user.getUsername()))
            throw new ForbiddenException("当前账号不能办理审批");
        List<String> role = jdbc.queryForList("SELECT r.role_key FROM sys_user_role ur JOIN sys_role r ON r.role_id=ur.role_id WHERE ur.user_id=? AND r.status='0' AND r.del_flag=0 ORDER BY r.role_id", String.class, user.getUserId());
        if (role.isEmpty() || !role.getFirst().equals(user.getRoleCode()) || !Objects.equals(stored.getDeptId(), user.getOrgId()))
            throw new ForbiddenException("账号权限已变化，请重新登录");
    }
    public FsFlowInstance requireInstance(long id) {
        FsFlowInstance found = instances.selectById(id);
        if (found == null) throw new IllegalArgumentException("审批申请不存在");
        return found;
    }
    public FsFlowInstance latest(ApprovalRef ref) {
        return instances.selectOne(biz(ref).orderByDesc(FsFlowInstance::getRoundNo).last("LIMIT 1"));
    }
    FsFlowInstance active(ApprovalRef ref) {
        return instances.selectOne(biz(ref).eq(FsFlowInstance::getStatus, RUNNING));
    }
    public FsFlowInstance activeForUpdate(ApprovalRef ref) {
        return instances.selectOne(biz(ref).eq(FsFlowInstance::getStatus, RUNNING).last("FOR UPDATE"));
    }
    private LambdaQueryWrapper<FsFlowInstance> biz(ApprovalRef ref) {
        return new LambdaQueryWrapper<FsFlowInstance>().eq(FsFlowInstance::getFlowCode, ref.flowCode())
                .eq(FsFlowInstance::getBizYear, ref.year()).eq(FsFlowInstance::getBizMonth, ref.month()).eq(FsFlowInstance::getOrgId, ref.orgId());
    }
    public List<FsFlowDef> definitions(String code, int version) {
        return defsMapper.selectList(new LambdaQueryWrapper<FsFlowDef>().eq(FsFlowDef::getFlowCode, code)
                .eq(FsFlowDef::getVersion, version).orderByAsc(FsFlowDef::getNodeOrder));
    }
    public List<FsFlowDef> allDefinitions() {
        return defsMapper.selectList(new LambdaQueryWrapper<FsFlowDef>().orderByAsc(FsFlowDef::getFlowCode, FsFlowDef::getVersion, FsFlowDef::getNodeOrder));
    }
    public int currentVersion(String code) {
        FsFlowDef row = defsMapper.selectOne(new LambdaQueryWrapper<FsFlowDef>().eq(FsFlowDef::getFlowCode, code)
                .orderByDesc(FsFlowDef::getVersion).last("LIMIT 1"));
        if (row == null) throw new IllegalArgumentException("尚未配置审批流程");
        return row.getVersion();
    }
    public FsFlowTask openTask(long instanceId) {
        List<FsFlowTask> found = tasks.selectList(new LambdaQueryWrapper<FsFlowTask>().eq(FsFlowTask::getInstanceId, instanceId).eq(FsFlowTask::getStatus, OPEN));
        if (found.size() > 1) throw new IllegalArgumentException("审批待办状态异常，请联系管理员");
        return found.isEmpty() ? null : found.getFirst();
    }
    public List<FsFlowTrail> trails(long id) {
        return history.selectList(new LambdaQueryWrapper<FsFlowTrail>().eq(FsFlowTrail::getInstanceId, id).orderByAsc(FsFlowTrail::getId));
    }
    public List<FsFlowTrail> trailsFor(List<Long> ids) {
        return ids.isEmpty() ? List.of() : history.selectList(new LambdaQueryWrapper<FsFlowTrail>().in(FsFlowTrail::getInstanceId, ids).orderByAsc(FsFlowTrail::getId));
    }
    public String openNode(String code, int year, int month, long orgId) {
        if (MONTH_CLOSE.equals(code) && orgId <= 0) return null;
        FsFlowInstance instance = active(ApprovalRef.fromCode(code, year, month, orgId));
        FsFlowTask task = instance == null ? null : openTask(instance.getId());
        return task == null ? null : task.getNodeCode();
    }
    public String openNodeLabel(String code, int year, int month, long orgId) {
        if (MONTH_CLOSE.equals(code) && orgId <= 0) return "";
        ApprovalRef ref = ApprovalRef.fromCode(code, year, month, orgId);
        FsFlowInstance instance = active(ref);
        FsFlowTask task = instance == null ? null : openTask(instance.getId());
        return task == null ? "" : nodeLabel(ref, task.getNodeCode(), instance.getDefVersion());
    }
    public boolean canAct(LoginUser user, String code, int year, int month, long orgId) {
        if (MONTH_CLOSE.equals(code) && orgId <= 0) return false;
        ApprovalRef ref = ApprovalRef.fromCode(code, year, month, orgId);
        FsFlowInstance instance = active(ref);
        return instance != null && canAct(user, openTask(instance.getId()), definitions(code, instance.getDefVersion()));
    }
    boolean canAct(LoginUser user, FsFlowTask task, List<FsFlowDef> defs) {
        if (task == null || !OPEN.equals(task.getStatus()) || !inScope(user, ApprovalRef.fromCode(task.getFlowCode(), task.getBizYear(), task.getBizMonth(), task.getOrgId()))) return false;
        if ("SUPER_ADMIN".equals(user.getRoleCode())) return true;
        FsFlowDef def = findDef(defs, task.getNodeCode());
        if (def == null) return false;
        if (task.getAssigneeUsername() != null && !task.getAssigneeUsername().isBlank())
            return task.getAssigneeUsername().equals(user.getUsername()) && transferRoles(def).contains(user.getRoleCode());
        return Objects.equals(def.getAssigneeRole(), user.getRoleCode());
    }
    public boolean canWithdraw(LoginUser user, String code, int year, int month, long orgId) {
        if (MONTH_CLOSE.equals(code) && orgId <= 0) return false;
        ApprovalRef ref = ApprovalRef.fromCode(code, year, month, orgId);
        FsFlowInstance instance = active(ref);
        if (instance == null || !inScope(user, ref)) return false;
        List<FsFlowTrail> rows = trails(instance.getId());
        return canWithdraw(user, instance, rows) || canUndo(user, instance, rows);
    }
    boolean canWithdraw(LoginUser user, FsFlowInstance instance, List<FsFlowTrail> rows) {
        return RUNNING.equals(instance.getStatus()) && Objects.equals(instance.getInitiatedBy(), user.getUsername())
                && ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.WITHDRAW)
                && rows.stream().noneMatch(t -> DECISIONS.contains(t.getAction()));
    }
    boolean canUndo(LoginUser user, FsFlowInstance instance, List<FsFlowTrail> rows) {
        FsFlowTrail last = undoTarget(rows);
        return RUNNING.equals(instance.getStatus()) && last != null && Objects.equals(last.getUsername(), user.getUsername())
                && ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.UNDO);
    }
    static FsFlowTrail undoTarget(List<FsFlowTrail> rows) {
        for (int i = rows.size()-1; i >= 0; i--) {
            FsFlowTrail row = rows.get(i);
            if ("TRANSFER".equals(row.getAction())) continue;
            return Set.of("AGREE", "RETURN", "RETURN_TO").contains(row.getAction()) ? row : null;
        }
        return null;
    }
    public List<ApprovalAction> available(LoginUser user, FsFlowInstance instance, FsFlowTask task, List<FsFlowTrail> rows, List<FsFlowDef> defs) {
        List<ApprovalAction> out = new ArrayList<>();
        if (instance == null || !RUNNING.equals(instance.getStatus())) return out;
        if (canAct(user, task, defs)) {
            ApprovalAction primary = LOCK.equals(task.getNodeCode()) ? ApprovalAction.COMPLETE : ApprovalAction.AGREE;
            if (ApprovalPermissions.allows(user, instance.ref(), primary)) out.add(primary);
            if (ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.RETURN)) out.add(ApprovalAction.RETURN);
            if (ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.RETURN_TO) && !targets(instance, task, rows, defs).isEmpty()) out.add(ApprovalAction.RETURN_TO);
            if (ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.TRANSFER)) out.add(ApprovalAction.TRANSFER);
        }
        if (canWithdraw(user, instance, rows)) out.add(ApprovalAction.WITHDRAW);
        if (canUndo(user, instance, rows)) out.add(ApprovalAction.UNDO);
        return out;
    }
    public List<ApprovalView.Target> targets(LoginUser user, FsFlowInstance instance) {
        assertReadable(user, instance.ref());
        FsFlowTask task = openTask(instance.getId());
        List<FsFlowDef> defs = definitions(instance.getFlowCode(), instance.getDefVersion());
        if (!canAct(user, task, defs) || !ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.RETURN_TO)) throw new ForbiddenException("不能选择回文节点");
        return targets(instance, task, trails(instance.getId()), defs);
    }
    private List<ApprovalView.Target> targets(FsFlowInstance instance, FsFlowTask task, List<FsFlowTrail> rows, List<FsFlowDef> defs) {
        if (task == null) return List.of();
        int current = indexOf(defs, task.getNodeCode());
        Set<String> visited = new HashSet<>();
        for (FsFlowTrail row : rows) if (!"UNDO".equals(row.getAction())) visited.add(row.getNodeCode());
        List<ApprovalView.Target> out = new ArrayList<>();
        for (int i=0; i<current; i++) {
            FsFlowDef def = defs.get(i);
            if (visited.contains(def.getNodeCode())) out.add(new ApprovalView.Target(def.getNodeCode(), nodeLabel(instance.ref(), def.getNodeCode(), instance.getDefVersion())));
        }
        return out;
    }
    public List<ApprovalView.Person> candidates(LoginUser user, FsFlowInstance instance) {
        assertReadable(user, instance.ref());
        FsFlowTask task = openTask(instance.getId());
        List<FsFlowDef> defs = definitions(instance.getFlowCode(), instance.getDefVersion());
        if (!canAct(user, task, defs) || !ApprovalPermissions.allows(user, instance.ref(), ApprovalAction.TRANSFER)) throw new ForbiddenException("不能转交当前节点");
        return people(transferRoles(findDef(defs, task.getNodeCode())), instance.getOrgId()).stream()
                .filter(p -> !p.username().equals(user.getUsername())).toList();
    }
    private List<ApprovalView.Person> people(List<String> roles, long orgId) {
        if (roles.isEmpty()) return List.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(roles.size(), "?"));
        String sql = "SELECT u.user_name,u.nick_name FROM sys_user u JOIN sys_user_role ur ON ur.user_id=u.user_id JOIN sys_role r ON r.role_id=ur.role_id "
                + "WHERE u.status='0' AND u.del_flag=0 AND r.status='0' AND r.del_flag=0 "
                + "AND ur.role_id=(SELECT MIN(x.role_id) FROM sys_user_role x JOIN sys_role y ON y.role_id=x.role_id WHERE x.user_id=u.user_id AND y.status='0' AND y.del_flag=0) "
                + "AND r.role_key IN (" + placeholders + ") AND (r.role_key NOT IN ('CASHIER','COMPREHENSIVE','DEPT_MANAGER') OR u.dept_id=?) ORDER BY u.user_name";
        List<Object> args = new ArrayList<>(roles); args.add(orgId);
        return jdbc.query(sql, (rs,n) -> new ApprovalView.Person(rs.getString("user_name"), rs.getString("nick_name") == null ? rs.getString("user_name") : rs.getString("nick_name")), args.toArray());
    }
    private void assertStaffed(FsFlowDef def, long orgId) {
        if (def == null || people(List.of(def.getAssigneeRole()), orgId).isEmpty())
            throw new IllegalArgumentException("目标节点尚未配置合格办理人，请联系管理员");
    }
    private static List<String> transferRoles(FsFlowDef def) {
        if (def == null) return List.of();
        return "DEPUTY_DIRECTOR".equals(def.getAssigneeRole()) ? List.of("DEPUTY_DIRECTOR", "DIRECTOR_ASSISTANT") : List.of(def.getAssigneeRole());
    }

    FsFlowInstance start(LoginUser user, ApprovalRef ref, String comment) {
        if (active(ref) != null) throw new ConflictException("该业务已有进行中的审批，不能重复提交");
        int version = currentVersion(ref.flowCode());
        List<FsFlowDef> defs = definitions(ref.flowCode(), version);
        if (defs.size()<2 || !SUBMIT.equals(defs.getFirst().getNodeCode()) || !LOCK.equals(defs.getLast().getNodeCode()))
            throw new IllegalArgumentException("审批节点配置不完整");
        for (int i=1; i<defs.size(); i++) assertStaffed(defs.get(i), ref.orgId());
        FsFlowInstance previous = latest(ref);
        FsFlowInstance row = new FsFlowInstance();
        row.setFlowCode(ref.flowCode()); row.setDefVersion(version); row.setBizYear(ref.year()); row.setBizMonth(ref.month()); row.setOrgId(ref.orgId());
        row.setRoundNo(previous == null ? 1 : previous.getRoundNo()+1); row.setStatus(RUNNING); row.setActiveSlot(1); row.setRevision(0);
        row.setInitiatedBy(user.getUsername()); row.setInitiatorName(user.getDisplayName()); row.setStartedAt(LocalDateTime.now());
        instances.insert(row);
        writeTrail(user, row, null, SUBMIT, "SUBMIT", comment, defs.get(1).getNodeCode(), null, null, null);
        open(row, defs.get(1).getNodeCode(), null);
        return row;
    }
    /** 所有调用者必须经过协调器的业务行锁；版本CAS防止旧页面/并发重复办理。 */
    String transition(LoginUser user, FsFlowInstance row, Long expectedTask, Integer expectedVersion, ApprovalAction action,
                      String comment, String requestedTarget, String toUsername) {
        if (action == null || action == ApprovalAction.SUBMIT) throw new IllegalArgumentException("审批动作不正确");
        if (expectedTask == null || expectedVersion == null) throw new IllegalArgumentException("办理必须携带当前任务与版本");
        FsFlowTask task = openTask(row.getId());
        if (!RUNNING.equals(row.getStatus()) || task == null || !Objects.equals(task.getId(), expectedTask) || !Objects.equals(row.getRevision(), expectedVersion))
            throw new ConflictException("审批任务已变化，请刷新后重新办理");
        List<FsFlowDef> defs = definitions(row.getFlowCode(), row.getDefVersion());
        List<FsFlowTrail> rows = trails(row.getId());
        ApprovalPermissions.assertAction(user, row.ref(), action);
        String target = null, assignee = null; FsFlowTrail undo = null; ApprovalView.Person person = null;
        if (action == ApprovalAction.WITHDRAW) {
            if (!canWithdraw(user, row, rows)) throw new ForbiddenException("只能在首位审批人作出决定前撤回自己发起的申请");
            target = SUBMIT;
        } else if (action == ApprovalAction.UNDO) {
            if (!canUndo(user, row, rows)) throw new ForbiddenException("只能撤销自己最近且下游尚未办理的审批");
            undo = undoTarget(rows); target = undo.getNodeCode(); assignee = user.getUsername();
            if (!"SUPER_ADMIN".equals(user.getRoleCode()) && !transferRoles(findDef(defs, target)).contains(user.getRoleCode()))
                throw new ForbiddenException("已不具备原节点的办理资格");
        } else {
            if (action == ApprovalAction.COMPLETE && !LOCK.equals(task.getNodeCode())) throw new IllegalArgumentException("YEAR".equals(row.ref().flow()) ? "未到财务主任节点，不能锁定" : "未到财务主任节点，不能确认初稿");
            if (!canAct(user, task, defs)) throw new ForbiddenException("当前节点不是你办理");
            int index = indexOf(defs, task.getNodeCode());
            switch (action) {
                case AGREE -> {
                    if (LOCK.equals(task.getNodeCode()) || index+1 >= defs.size()) throw new IllegalArgumentException("请使用终审完成本节点");
                    target = defs.get(index+1).getNodeCode(); assertStaffed(defs.get(index+1), row.getOrgId());
                }
                case RETURN -> {
                    if (index <= 0) throw new IllegalArgumentException("没有可退回的节点");
                    target = defs.get(index-1).getNodeCode();
                    if (!SUBMIT.equals(target)) assertStaffed(defs.get(index-1), row.getOrgId());
                }
                case RETURN_TO -> {
                    if (requestedTarget == null || targets(row, task, rows, defs).stream().noneMatch(t -> t.code().equals(requestedTarget)))
                        throw new IllegalArgumentException("只能回文至本轮已走过且早于当前的节点");
                    target = requestedTarget;
                    if (!SUBMIT.equals(target)) assertStaffed(findDef(defs, target), row.getOrgId());
                }
                case TRANSFER -> {
                    if (toUsername == null || toUsername.isBlank() || toUsername.equals(user.getUsername())) throw new IllegalArgumentException("请选择其他合格办理人");
                    person = people(transferRoles(findDef(defs, task.getNodeCode())), row.getOrgId()).stream()
                            .filter(p -> p.username().equals(toUsername)).findFirst().orElseThrow(() -> new IllegalArgumentException("转交对象不具备本节点或本单位办理资格"));
                    target = task.getNodeCode(); assignee = person.username();
                }
                case COMPLETE -> { if (!LOCK.equals(task.getNodeCode())) throw new IllegalArgumentException("未到终审节点，不能完成审批"); }
                case SUBMIT, WITHDRAW, UNDO -> throw new IllegalArgumentException("审批动作不正确");
            }
        }
        int changed = instances.update(null, new LambdaUpdateWrapper<FsFlowInstance>().eq(FsFlowInstance::getId, row.getId())
                .eq(FsFlowInstance::getRevision, expectedVersion).eq(FsFlowInstance::getStatus, RUNNING).set(FsFlowInstance::getRevision, expectedVersion+1));
        if (changed != 1) throw new ConflictException("审批任务已变化，请刷新后重新办理");
        row.setRevision(expectedVersion+1);
        if (action == ApprovalAction.TRANSFER) {
            task.setAssigneeUsername(assignee); tasks.updateById(task);
        } else {
            close(task);
            if (action == ApprovalAction.COMPLETE) finish(row, "APPROVED");
            else if (SUBMIT.equals(target)) finish(row, action == ApprovalAction.WITHDRAW ? "WITHDRAWN" : "RETURNED");
            else open(row, target, assignee);
        }
        writeTrail(user, row, task, task.getNodeCode(), action == ApprovalAction.COMPLETE ? "LOCK" : action.name(), comment,
                target, assignee, person == null ? (assignee == null ? null : user.getDisplayName()) : person.displayName(), undo == null ? null : undo.getId());
        return target;
    }
    static String comment(ApprovalAction action, String value) {
        String text = value == null ? null : value.trim();
        if (text != null && text.length()>1000) throw new IllegalArgumentException("审批意见不能超过1000字");
        if ((action == ApprovalAction.RETURN || action == ApprovalAction.RETURN_TO || action == ApprovalAction.UNDO) && (text == null || text.isBlank()))
            throw new IllegalArgumentException("请填写办理原因");
        if (text == null || text.isBlank()) return action == ApprovalAction.AGREE || action == ApprovalAction.COMPLETE ? "同意" : null;
        return text;
    }
    private void open(FsFlowInstance row, String node, String assignee) {
        FsFlowTask task = new FsFlowTask(); task.setInstanceId(row.getId()); task.setFlowCode(row.getFlowCode()); task.setDefVersion(row.getDefVersion());
        task.setBizYear(row.getBizYear()); task.setBizMonth(row.getBizMonth()); task.setOrgId(row.getOrgId()); task.setNodeCode(node);
        task.setAssigneeUsername(assignee); task.setStatus(OPEN); task.setOpenedAt(LocalDateTime.now()); tasks.insert(task);
    }
    private void close(FsFlowTask task) {
        int changed = tasks.update(null, new LambdaUpdateWrapper<FsFlowTask>().eq(FsFlowTask::getId, task.getId()).eq(FsFlowTask::getStatus, OPEN)
                .set(FsFlowTask::getStatus, DONE).set(FsFlowTask::getClosedAt, LocalDateTime.now()));
        if (changed != 1) throw new ConflictException("审批任务已被办理");
    }
    private void finish(FsFlowInstance row, String status) {
        row.setStatus(status); row.setActiveSlot(null); row.setFinishedAt(LocalDateTime.now());
        // MP默认忽略NULL，终态必须显式清掉唯一活动槽位。
        instances.update(null, new LambdaUpdateWrapper<FsFlowInstance>().eq(FsFlowInstance::getId, row.getId())
                .set(FsFlowInstance::getStatus, status).set(FsFlowInstance::getActiveSlot, null).set(FsFlowInstance::getFinishedAt, row.getFinishedAt()));
    }
    private void writeTrail(LoginUser user, FsFlowInstance row, FsFlowTask task, String node, String action,
                            String comment, String target, String targetUser, String targetName, Long related) {
        FsFlowTrail trail = new FsFlowTrail(); trail.setInstanceId(row.getId()); trail.setTaskId(task == null ? null : task.getId());
        trail.setFlowCode(row.getFlowCode()); trail.setDefVersion(row.getDefVersion()); trail.setBizYear(row.getBizYear()); trail.setBizMonth(row.getBizMonth()); trail.setOrgId(row.getOrgId());
        trail.setNodeCode(node); trail.setAction(action); trail.setUsername(user.getUsername()); trail.setRoleCode(user.getRoleCode()); trail.setDisplayName(user.getDisplayName());
        trail.setCommentText(comment); trail.setTargetNode(target); trail.setTargetUsername(targetUser); trail.setTargetDisplayName(targetName); trail.setRelatedTrailId(related); trail.setCreatedAt(LocalDateTime.now()); history.insert(trail);
    }
    public String latestReturn(String code, int year, int month, long orgId) {
        if (MONTH_CLOSE.equals(code) && orgId <= 0) return null;
        FsFlowInstance instance = latest(ApprovalRef.fromCode(code, year, month, orgId));
        if (instance == null) return null;
        List<FsFlowTrail> rows = history.selectList(new LambdaQueryWrapper<FsFlowTrail>().eq(FsFlowTrail::getInstanceId, instance.getId())
                .in(FsFlowTrail::getAction, "RETURN", "RETURN_TO").orderByDesc(FsFlowTrail::getId).last("LIMIT 1"));
        return rows.isEmpty() ? null : rows.getFirst().getCommentText();
    }
    public List<Map<String, Object>> nodes(FsFlowInstance row, FsFlowTask task, List<FsFlowTrail> trails, List<FsFlowDef> defs) {
        int current = task == null ? -1 : indexOf(defs, task.getNodeCode());
        Set<Long> undone = new HashSet<>(); for (FsFlowTrail t : trails) if (t.getRelatedTrailId()!=null) undone.add(t.getRelatedTrailId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i=0; i<defs.size(); i++) {
            FsFlowDef def = defs.get(i);
            String state = "APPROVED".equals(row.getStatus()) ? "done" : task == null ? (i==0 ? "current" : "wait") : i<current ? "done" : i==current ? "current" : "wait";
            FsFlowTrail decision = null;
            for (FsFlowTrail t : trails) if (def.getNodeCode().equals(t.getNodeCode()) && !undone.contains(t.getId()) && Set.of("SUBMIT","AGREE","LOCK").contains(t.getAction())) decision=t;
            Map<String,Object> item = new LinkedHashMap<>(); item.put("code", def.getNodeCode()); item.put("label", nodeLabel(row.ref(), def.getNodeCode(), row.getDefVersion())); item.put("state", state);
            String name = null, action = null; LocalDateTime at = null;
            if ("done".equals(state) && decision != null) { name = decision.getDisplayName()==null ? decision.getUsername() : decision.getDisplayName(); action=decision.getAction(); at=decision.getCreatedAt(); }
            else if ("current".equals(state) && task != null) { name=task.getAssigneeUsername()==null ? roleTitle(def.getAssigneeRole()) : displayName(task.getAssigneeUsername()); }
            item.put("displayName", name); item.put("action", action); item.put("at", at); out.add(item);
        }
        return out;
    }
    public String displayName(String username) {
        if (username == null) return null;
        SysUser user=users.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName,username));
        return user==null || user.getNickName()==null ? username : user.getNickName();
    }
    public List<ApprovalView.Timeline> timeline(FsFlowInstance row, List<FsFlowTrail> trails) {
        Set<Long> undone = new HashSet<>(); for (FsFlowTrail t:trails) if(t.getRelatedTrailId()!=null) undone.add(t.getRelatedTrailId());
        return trails.stream().map(t -> new ApprovalView.Timeline(t.getId(),t.getAction(),t.getNodeCode(),nodeLabel(row.ref(),t.getNodeCode(),row.getDefVersion()),
                t.getTargetNode(),t.getTargetNode()==null ? null : nodeLabel(row.ref(),t.getTargetNode(),row.getDefVersion()),
                t.getDisplayName()==null ? t.getUsername() : t.getDisplayName(), roleTitle(t.getRoleCode()), t.getTargetDisplayName(), t.getCommentText(),t.getCreatedAt(),t.getTaskId(),undone.contains(t.getId()))).toList();
    }
    private static FsFlowDef findDef(List<FsFlowDef> defs, String code) { return defs.stream().filter(d->Objects.equals(d.getNodeCode(),code)).findFirst().orElse(null); }
    private static int indexOf(List<FsFlowDef> defs, String code) { for(int i=0;i<defs.size();i++) if(Objects.equals(defs.get(i).getNodeCode(),code)) return i; return -1; }
    public static String nodeLabel(ApprovalRef ref, String code, int version) {
        if (code == null) return "";
        return switch(code) {
            case SUBMIT -> "YEAR".equals(ref.flow()) ? "年度申请提交" : version>=3 ? "综合员提交" : "出纳提交";
            case OPS -> "项目运营中心专员";
            case MANAGER -> "部门经理审核";
            case REVIEW -> "会计审核";
            case DEPUTY -> "副主任审核";
            case LOCK -> version>=3 ? "财务主任确认初稿" : "主任锁定";
            default -> code;
        };
    }
    public static String roleTitle(String role) {
        if(role==null) return null;
        return switch(role) {
            case "CASHIER" -> "出纳"; case "COMPREHENSIVE" -> "综合员"; case "OPS_SPECIALIST" -> "项目运营中心专员";
            case "DEPT_MANAGER" -> "部门经理"; case "ACCOUNTANT" -> "会计"; case "DEPUTY_DIRECTOR" -> "副主任";
            case "DIRECTOR" -> "财务主任"; case "DIRECTOR_ASSISTANT" -> "主任助理"; case "SUPER_ADMIN" -> "系统管理员";
            default -> role;
        };
    }
}
