package com.fsdemo.period;

import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalCoordinator;
import com.fsdemo.approval.ApprovalQueryService;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.approval.FlowService;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.perf.FsPerfYear;
import com.fsdemo.perf.FsPerfYearMapper;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PeriodStatusService {

    public static final String DRAFT = "DRAFT";
    public static final String SUBMITTED = "SUBMITTED";
    public static final String LOCKED = "LOCKED";

    private final FsPeriodStatusMapper statusMapper;
    private final SysDeptMapper deptMapper;
    private final FsPerfYearMapper yearMapper;
    private final OperLogService operLogService;
    private final FlowService flowService;
    private final ApprovalCoordinator approvals;
    private final ApprovalQueryService approvalQueries;
    private final SnapshotService snapshotService;
    private final PeriodBaselineService baselineService;

    public Map<String, Object> describe(int year, int month, long orgId) {
        return enrich(toView(find(year, month, orgId), year, month, orgId), year, month, orgId);
    }

    public boolean isEditable(int year, int month, long orgId) {
        FsPeriodStatus row = find(year, month, orgId);
        if (row == null) {
            return true;
        }
        String status = row.getStatus();
        return DRAFT.equals(status) || LOCKED.equals(status);
    }

    public void assertEditable(int year, int month, long orgId) {
        ensure(year, month, orgId);
        FsPeriodStatus row = statusMapper.lockPeriod(year, month, orgId);
        if (row == null || DRAFT.equals(row.getStatus()) || LOCKED.equals(row.getStatus())) {
            return;
        }
        throw new IllegalArgumentException("这一版正在初审，撤回或退回后才能修改");
    }

    public Map<Long, Map<String, Object>> describeMonth(int year, int month) {
        List<FsPeriodStatus> rows = statusMapper.selectList(new LambdaQueryWrapper<FsPeriodStatus>()
                .eq(FsPeriodStatus::getPeriodYear, year)
                .eq(FsPeriodStatus::getPeriodMonth, month));
        Map<Long, Map<String, Object>> byOrg = new LinkedHashMap<>();
        for (FsPeriodStatus row : rows) {
            byOrg.put(row.getOrgId(), toView(row, year, month, row.getOrgId()));
        }
        return byOrg;
    }

    @Transactional
    public Map<String, Object> submit(LoginUser user,int year,int month,long orgId) {
        approvals.compatibility(user,new ApprovalRef("MONTH",year,month,orgId),ApprovalAction.SUBMIT,null,null,null);
        return describe(year,month,orgId);
    }
    @Transactional
    public Map<String, Object> agree(LoginUser user,int year,int month,long orgId,String comment) {
        approvals.compatibility(user,new ApprovalRef("MONTH",year,month,orgId),ApprovalAction.AGREE,comment,null,null);
        return describe(year,month,orgId);
    }
    @Transactional
    public Map<String, Object> returnPeriod(LoginUser user,int year,int month,long orgId,String comment) {
        approvals.compatibility(user,new ApprovalRef("MONTH",year,month,orgId),ApprovalAction.RETURN,comment,null,null);
        return describe(year,month,orgId);
    }
    @Transactional
    public Map<String, Object> withdraw(LoginUser user,int year,int month,long orgId) {
        approvals.compatibilityWithdraw(user,new ApprovalRef("MONTH",year,month,orgId));
        return describe(year,month,orgId);
    }
    @Transactional
    public Map<String, Object> lock(LoginUser user,int year,int month,long orgId) {
        approvals.compatibility(user,new ApprovalRef("MONTH",year,month,orgId),ApprovalAction.COMPLETE,null,null,null);
        return describe(year,month,orgId);
    }

    public Map<String, Object> home(LoginUser user, int year, int month) {
        assertPeriod(year, month);
        Map<Long, Map<String, Object>> byOrg = describeMonth(year, month);
        List<Map<String, Object>> cards = new ArrayList<>();
        cards.add(todoCard(user));
        cards.add(mineCard(user, year, month, byOrg));
        cards.add(listCard("pendingLock", "待确认初稿", SUBMITTED, false, user, year, month, byOrg));
        cards.add(listCard("returned", "被退回的表", DRAFT, true, user, year, month, byOrg));
        cards.add(yearCard(year));
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("month", month);
        view.put("cards", cards);
        return view;
    }

    private Map<String, Object> mineCard(
            LoginUser user,
            int year,
            int month,
            Map<Long, Map<String, Object>> byOrg
    ) {
        long orgId = user.getOrgId() == null ? 0L : user.getOrgId();
        Map<String, Object> described = byOrg.get(orgId);
        if (described == null) {
            described = toView(null, year, month, orgId);
        } else {
            described = enrich(described, year, month, orgId);
        }
        SysDept dept = deptMapper.selectById(orgId);
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("code", "mine");
        card.put("title", "本月我单位");
        card.put("detail", described.get("hint"));
        card.put("status", described.get("status"));
        card.put("returned", described.get("returned"));
        card.put("orgId", orgId);
        card.put("orgName", dept == null ? "" : dept.getDeptName());
        card.put("items", List.of());
        return card;
    }

    private Map<String, Object> todoCard(LoginUser user) {
        List<Map<String, Object>> items = approvalQueries.todos(user);
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("code", "todo");
        card.put("title", "等我处理");
        card.put("detail", items.isEmpty() ? "暂无" : items.size() + " 件，含其他月份");
        card.put("items", items);
        return card;
    }

    private Map<String, Object> listCard(
            String code,
            String title,
            String status,
            boolean returnedOnly,
            LoginUser user,
            int year,
            int month,
            Map<Long, Map<String, Object>> byOrg
    ) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map.Entry<Long, Map<String, Object>> entry : byOrg.entrySet()) {
            Map<String, Object> described = entry.getValue();
            if (!status.equals(described.get("status"))) {
                continue;
            }
            if (returnedOnly && !Boolean.TRUE.equals(described.get("returned"))) {
                continue;
            }
            if ("pendingLock".equals(code)
                    && !FlowService.LOCK.equals(flowService.openNode(FlowService.MONTH_CLOSE, year, month, entry.getKey()))) {
                continue;
            }
            if (!user.isFullAccess() && (user.getOrgId() == null || !user.getOrgId().equals(entry.getKey()))) {
                continue;
            }
            SysDept dept = deptMapper.selectById(entry.getKey());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("orgId", entry.getKey());
            item.put("orgName", dept == null ? "" : dept.getDeptName());
            item.put("status", described.get("status"));
            item.put("comment", flowService.latestReturn(FlowService.MONTH_CLOSE, year, month, entry.getKey()));
            items.add(item);
        }
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("code", code);
        card.put("title", title);
        card.put("detail", items.isEmpty() ? "暂无" : items.size() + " 个单位");
        card.put("status", status);
        card.put("items", items);
        return card;
    }

    private Map<String, Object> yearCard(int year) {
        FsPerfYear campaign = yearMapper.selectOne(new LambdaQueryWrapper<FsPerfYear>()
                .eq(FsPerfYear::getPeriodYear, year));
        String status = campaign == null ? "OPEN" : campaign.getStatus();
        boolean locked = "LOCKED".equals(status);
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("code", "year");
        card.put("title", "年度考核");
        card.put("status", status);
        card.put("detail", locked ? "该考核年已锁定" : "该考核年未锁定");
        card.put("items", List.of());
        return card;
    }

    private static void assertMonthSubmitter(LoginUser user) {
        String role = user.getRoleCode();
        if ("CASHIER".equals(role) || "COMPREHENSIVE".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }
        throw new ForbiddenException("由经营单位综合员提交");
    }

    private void assertOrg(LoginUser user, long orgId) {
        SysDept dept = deptMapper.selectById(orgId);
        if (dept == null) {
            throw new IllegalArgumentException("单位不存在");
        }
        if (!user.isFullAccess() && (user.getOrgId() == null || !user.getOrgId().equals(orgId))) {
            throw new ForbiddenException("仅可办理本单位账期");
        }
    }

    private static void assertPeriod(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("账期不正确");
        }
    }

    private FsPeriodStatus ensure(int year, int month, long orgId) {
        FsPeriodStatus found = find(year, month, orgId);
        if (found != null) {
            return found;
        }
        FsPeriodStatus created = new FsPeriodStatus();
        created.setPeriodYear(year);
        created.setPeriodMonth(month);
        created.setOrgId(orgId);
        created.setStatus(DRAFT);
        created.setReturned(0);
        created.setUpdatedAt(LocalDateTime.now());
        try { statusMapper.insert(created); } catch (DuplicateKeyException ignored) { return find(year, month, orgId); }
        return created;
    }

    private FsPeriodStatus find(int year, int month, long orgId) {
        return statusMapper.selectOne(new LambdaQueryWrapper<FsPeriodStatus>()
                .eq(FsPeriodStatus::getPeriodYear, year)
                .eq(FsPeriodStatus::getPeriodMonth, month)
                .eq(FsPeriodStatus::getOrgId, orgId));
    }

    private static void touch(FsPeriodStatus row, LoginUser user) {
        row.setUpdatedBy(user.getUsername());
        row.setUpdatedAt(LocalDateTime.now());
    }

    private static Map<String, Object> toView(FsPeriodStatus row, int year, int month, long orgId) {
        String status = row == null || row.getStatus() == null ? DRAFT : row.getStatus();
        boolean returned = row != null && row.getReturned() != null && row.getReturned() == 1 && DRAFT.equals(status);
        boolean editable = DRAFT.equals(status) || LOCKED.equals(status);
        String hint;
        if (SUBMITTED.equals(status)) {
            hint = "这一版正在初审，撤回或退回后才能修改";
        } else if (LOCKED.equals(status)) {
            hint = "初稿已通过，可以继续修改。再提交后上级只审改动";
        } else if (returned) {
            hint = "本月已被退回，可以修改后再次提交";
        } else {
            hint = "草稿，可以修改";
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("month", month);
        view.put("orgId", orgId);
        view.put("status", status);
        view.put("returned", returned);
        view.put("editable", editable);
        view.put("applies", true);
        view.put("hint", hint);
        return view;
    }

    private Map<String, Object> enrich(Map<String, Object> view, int year, int month, long orgId) {
        String node = flowService.openNode(FlowService.MONTH_CLOSE, year, month, orgId);
        String comment = flowService.latestReturn(FlowService.MONTH_CLOSE, year, month, orgId);
        view.put("node", node);
        view.put("returnComment", comment);
        String status = String.valueOf(view.get("status"));
        if (LOCKED.equals(status)) {
            baselineService.rememberIfAbsent(year, month, orgId);
        }
        if (SUBMITTED.equals(status) || LOCKED.equals(status)) {
            view.put("changes", baselineService.changes(year, month, orgId));
        } else {
            view.put("changes", List.of());
        }
        if (SUBMITTED.equals(status) && node != null) {
            view.put("hint", "待" + flowService.openNodeLabel(FlowService.MONTH_CLOSE, year, month, orgId));
        } else if (comment != null && !comment.isBlank() && Boolean.TRUE.equals(view.get("returned"))) {
            view.put("hint", view.get("hint") + "。意见：" + comment);
        }
        return view;
    }
}
