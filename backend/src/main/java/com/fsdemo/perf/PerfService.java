package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.approval.FlowService;
import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalCoordinator;
import com.fsdemo.approval.ApprovalQueryService;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.period.SnapshotService;
import com.fsdemo.common.ConflictException;
import com.fsdemo.form.FsFormSheet;
import com.fsdemo.form.FsFormSheetMapper;
import com.fsdemo.form.FsFormTemplate;
import com.fsdemo.form.FsFormTemplateMapper;
import com.fsdemo.sheet.FsSheet;
import com.fsdemo.sheet.FsSheetMapper;
import com.fsdemo.sheet.SheetService;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PerfService {

    static final String OPEN = "OPEN";
    static final String LOCKED = "LOCKED";
    static final String DATA = "DATA";
    static final String DETAIL = "DETAIL";
    static final String SUBTOTAL = "SUBTOTAL";
    static final String TOTAL = "TOTAL";
    static final String FEE = "FEE";

    private final FsPerfYearMapper yearMapper;
    private final FsPerfOrgMapper orgMapper;
    private final FsPerfLineMapper lineMapper;
    private final FsPerfAdjustMapper adjustMapper;
    private final FsSheetMapper sheetMapper;
    private final FsFormTemplateMapper templateMapper;
    private final FsFormSheetMapper formSheetMapper;
    private final FsPerfAnnexMapper annexMapper;
    private final FsPerfAwardMapper awardMapper;
    private final FsPerfYearParamMapper yearParamMapper;
    private final SysDeptMapper deptMapper;
    private final ObjectMapper objectMapper;
    private final OperLogService operLogService;
    private final FlowService flowService;
    private final ApprovalCoordinator approvals;
    private final ApprovalQueryService approvalQueries;
    private final SnapshotService snapshotService;
    private final PerfPeopleService peopleService;

    public Map<String, Object> assess(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanRead(user, orgId);
        SysDept dept = requireOrg(orgId);
        FsPerfYear campaign = yearState(year);
        ensureOrg(year, orgId);
        ensureStructure(year, orgId);
        FsPerfOrg org = findOrg(year, orgId);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("orgId", orgId);
        view.put("status", campaign.getStatus());
        view.put("node", flowService.openNode(FlowService.YEAR_LOCK, year, 0, 0L));
        view.put("decemberReady", decemberDetail(year, orgId) != null);
        List<FsPerfLine> lines = listLines(year, orgId);
        fillProjectNumbers(orgId, lines);
        view.put("lines", lines);
        view.put("org", org);
        view.put("people", peopleService.snapshot(dept, org));
        return view;
    }

    @Transactional
    public Map<String, Object> saveOperators(LoginUser user, int year, long orgId, List<PerfPeopleService.OperatorForm> forms) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        peopleService.replaceOperators(year, orgId, forms);
        settleOrg(year, orgId);
        return assess(user, year, orgId);
    }

    @Transactional
    public Map<String, Object> saveDuty(LoginUser user, PerfPeopleService.DutySave form) {
        if (user == null || !user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可维护职务出勤");
        }
        if (form == null) {
            throw new IllegalArgumentException("请填写出勤");
        }
        assertOpen(form.getYear());
        ensurePerfOrg(form.getYear(), form.getOrgId());
        return peopleService.saveDuty(user, form);
    }

    public boolean yearLocked(int year) {
        FsPerfYear row = yearMapper.selectOne(new LambdaQueryWrapper<FsPerfYear>().eq(FsPerfYear::getPeriodYear, year));
        return row != null && LOCKED.equals(row.getStatus());
    }

    public void assertYearOpen(int year) {
        assertOpen(year);
    }

    public FsPerfOrg ensurePerfOrg(int year, long orgId) {
        requireOrg(orgId);
        return ensureOrg(year, orgId);
    }

    public void resettle(int year, long orgId) {
        settleOrg(year, orgId);
    }

    @Transactional
    public Map<String, Object> pull(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanWrite(user, orgId);
        SysDept dept = requireOrg(orgId);
        assertOpen(year);
        ensureOrg(year, orgId);
        ensureStructure(year, orgId);
        if (hasBookLines(year, orgId)) {
            Map<String, Object> view = assess(user, year, orgId);
            view.put("message", "考核主表已按会审稿分年列示，未再用12月明细覆盖");
            return view;
        }
        FsSheet december = decemberDetail(year, orgId);
        Map<String, Map<String, Object>> byProject = indexDetail(december);
        List<Map<String, Object>> projects = projectRows(orgId);
        Map<String, FsPerfLine> existing = indexData(year, orgId);
        int sort = 100;
        for (Map<String, Object> project : projects) {
            String projectId = PerfJsonRows.text(project.get("id"));
            if (projectId == null) {
                continue;
            }
            String key = dataKey(projectId, year);
            FsPerfLine line = existing.get(key);
            boolean created = line == null;
            if (created) {
                line = newLine(year, orgId, key, sort);
                line.setProjectId(projectId);
                line.setBizYear(year);
            }
            if (!"INTERNAL".equals(line.getSectionCode())) {
                line.setSectionCode(PerfFormulas.sectionOfNature(project.get("projectNature")));
            }
            line.setProjectName(PerfJsonRows.text(project.get("projectName")));
            String number = PerfJsonRows.text(project.get("projectNo"));
            if (number != null) {
                line.setProjectNo(number);
            }
            line.setPartyA(PerfJsonRows.text(project.get("partyA")));
            if (created || line.getRegionCode() == null) {
                line.setRegionCode(PerfFormulas.suggestRegion(
                        PerfJsonRows.text(project.get("projectRegion")), dept.getRegion()));
            }
            if (line.getAgeYears() == null) {
                line.setAgeYears(PerfFormulas.suggestAge(year, PerfJsonRows.text(project.get("completeDate"))));
            }
            fillBookIfEmpty(line, byProject.get(projectId));
            line.setSortNo(sortFor(line.getSectionCode(), sort));
            if (created) {
                lineMapper.insert(line);
            } else {
                lineMapper.updateById(line);
            }
            sort++;
        }
        refreshOrg(year, orgId);
        Map<String, Object> view = assess(user, year, orgId);
        if (december == null) {
            view.put("message", "该经营单位尚未归档该年12月未结算收入明细，未用更早月份顶上");
        }
        return view;
    }

    @Transactional
    public Map<String, Object> saveLines(LoginUser user, int year, long orgId, List<LineForm> forms) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        ensureStructure(year, orgId);
        List<LineForm> incoming = forms == null ? List.of() : forms;
        Set<String> seen = new HashSet<>();
        lineMapper.delete(new LambdaQueryWrapper<FsPerfLine>()
                .eq(FsPerfLine::getPeriodYear, year)
                .eq(FsPerfLine::getOrgId, orgId)
                .in(FsPerfLine::getRowKind, DATA, DETAIL));
        Map<String, Integer> cursor = new HashMap<>();
        for (LineForm form : incoming) {
            if (form.getProjectId() == null || form.getProjectId().isBlank()) {
                throw new IllegalArgumentException("项目行需要项目");
            }
            if (form.getBizYear() == null) {
                throw new IllegalArgumentException("项目行需要业务年度");
            }
            String rowKind = normalizeRowKind(form.getRowKind());
            String key = dataKey(form.getProjectId().trim(), form.getBizYear());
            if (!seen.add(key)) {
                throw new ConflictException("同一单位同一考核年下，同一项目的同一业务年度只能有一行");
            }
            String section = normalizeSection(form.getSectionCode());
            int next = cursor.merge(section, 1, Integer::sum);
            FsPerfLine line = newLine(year, orgId, key, sortFor(section, next));
            line.setRowKind(rowKind);
            line.setProjectId(form.getProjectId().trim());
            line.setBizYear(form.getBizYear());
            line.setSectionCode(normalizeSection(form.getSectionCode()));
            line.setProjectName(form.getProjectName());
            line.setProjectNo(normalizeProjectNo(form.getProjectNo()));
            line.setPartyA(form.getPartyA());
            line.setRegionCode(normalizeRegion(form.getRegionCode()));
            line.setAgeYears(form.getAgeYears());
            line.setBaseAmt(form.getBaseAmt());
            line.setOutputAddback(form.getOutputAddback());
            line.setCollectionAmt(form.getCollectionAmt());
            line.setProfitRate(form.getProfitRate());
            line.setManualOverride(form.getManualOverride() != null && form.getManualOverride() == 1 ? 1 : 0);
            line.setOutputAmt(form.getOutputAmt());
            line.setSettledAmt(form.getSettledAmt());
            line.setVatAmt(form.getVatAmt());
            line.setArAmt(form.getArAmt());
            line.setUnsettledAmt(form.getUnsettledAmt());
            line.setCostUntransferred(form.getCostUntransferred());
            line.setCashIncome(form.getCashIncome());
            line.setIncomeInc(form.getIncomeInc());
            line.setIncomeDec(form.getIncomeDec());
            line.setPriorIncomeInc(form.getPriorIncomeInc());
            line.setPriorIncomeDec(form.getPriorIncomeDec());
            line.setCostTransferred(form.getCostTransferred());
            line.setCostInc(form.getCostInc());
            line.setCostDec(form.getCostDec());
            line.setPriorCostInc(form.getPriorCostInc());
            line.setPriorCostDec(form.getPriorCostDec());
            line.setGrossMargin(form.getGrossMargin());
            line.setBudgetMargin(form.getBudgetMargin());
            line.setProfitInc(form.getProfitInc());
            line.setProfitDec(form.getProfitDec());
            line.setPriorProfitInc(form.getPriorProfitInc());
            line.setPriorProfitDec(form.getPriorProfitDec());
            line.setPriorAllocProfit(form.getPriorAllocProfit());
            line.setAdjustSplit(form.getAdjustSplit() != null && form.getAdjustSplit() == 1 ? 1 : 0);
            line.setBookProfit(form.getBookProfit());
            line.setAllocProfit(form.getAllocProfit());
            line.setConstruction(form.getConstruction() != null && form.getConstruction() == 1 ? 1 : 0);
            line.setRemark(form.getRemark());
            line.setSerialNo(form.getSerialNo());
            line.setYearLabel(blankToNull(form.getYearLabel()));
            if (line.getBaseAmt() == null) {
                line.setBaseAmt(line.getUnsettledAmt());
            }
            lineMapper.insert(line);
        }
        applyCostWriteback(year, orgId);
        refreshOrg(year, orgId);
        return assess(user, year, orgId);
    }

    @Transactional
    public Map<String, Object> calculate(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        refreshOrg(year, orgId);
        return assess(user, year, orgId);
    }

    @Transactional
    public Map<String,Object> lockYear(LoginUser user,int year) {
        approvals.compatibility(user,new ApprovalRef("YEAR",year,0,0),ApprovalAction.COMPLETE,null,null,null);
        return yearFlow(year);
    }
    @Transactional
    public Map<String,Object> submitYear(LoginUser user,int year) {
        approvals.compatibility(user,new ApprovalRef("YEAR",year,0,0),ApprovalAction.SUBMIT,null,null,null);
        return yearFlow(year);
    }
    @Transactional
    public Map<String,Object> agreeYear(LoginUser user,int year,String comment) {
        approvals.compatibility(user,new ApprovalRef("YEAR",year,0,0),ApprovalAction.AGREE,comment,null,null);
        return yearFlow(year);
    }
    @Transactional
    public Map<String,Object> returnYear(LoginUser user,int year,String comment) {
        approvals.compatibility(user,new ApprovalRef("YEAR",year,0,0),ApprovalAction.RETURN,comment,null,null);
        return yearFlow(year);
    }
    @Transactional
    public Map<String,Object> withdrawYear(LoginUser user,int year) {
        approvals.compatibilityWithdraw(user,new ApprovalRef("YEAR",year,0,0));
        return yearFlow(year);
    }

    private Map<String, Object> yearFlow(int year) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("status", yearState(year).getStatus());
        view.put("node", flowService.openNode(FlowService.YEAR_LOCK, year, 0, 0L));
        view.put("returnComment", flowService.latestReturn(FlowService.YEAR_LOCK, year, 0, 0L));
        return view;
    }

    public Map<String, Object> cleanupRate(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanRead(user, orgId);
        requireOrg(orgId);
        CleanupRead read = readCleanup(year, orgId);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("orgId", orgId);
        view.put("ready", read.found());
        view.put("baseAmt", read.totals().base());
        view.put("cleanedAmt", read.totals().cleaned());
        BigDecimal ratio = PerfCleanupMath.ratio(read.totals());
        view.put("ratio", ratio);
        boolean below = read.found() && PerfCleanupMath.belowTen(ratio);
        view.put("belowTen", below);
        view.put("noReward", below);
        view.put("managerCut", below);
        FsPerfOrg org = findOrg(year, orgId);
        view.put("managerDeduct", org == null ? null : org.getManagerDeduct());
        if (!read.found()) {
            view.put("message", "该经营单位尚未归档该年12月收入清理表");
        }
        return view;
    }

    public Map<String, Object> yearParam(LoginUser user, int year) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可查看年度参数");
        }
        return yearParamView(year);
    }

    @Transactional
    public Map<String, Object> saveYearParam(LoginUser user, YearParamForm form) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可修改年度参数");
        }
        if (form == null) {
            throw new IllegalArgumentException("请填写年度参数");
        }
        int year = form.getYear();
        assertOpen(year);
        FsPerfYearParam row = findYearParam(year);
        boolean created = row == null;
        if (created) {
            row = new FsPerfYearParam();
            row.setPeriodYear(year);
        }
        row.setCashflowSlope(requireRate(form.getCashflowSlope(), "现金流斜率"));
        row.setCashflowCap(requireRate(form.getCashflowCap(), "区间内封顶"));
        row.setCashflowOverDeduct(requireRate(form.getCashflowOverDeduct(), "区间外定档"));
        row.setInstituteRatio(requireRate(form.getInstituteRatio(), "院级兑现比例"));
        row.setNote(normalizeNote(form.getNote()));
        if (created) {
            yearParamMapper.insert(row);
        } else {
            yearParamMapper.updateById(row);
        }
        List<SysDept> depts = deptMapper.selectList(new LambdaQueryWrapper<SysDept>().eq(SysDept::getFillable, 1));
        for (SysDept dept : depts) {
            if (findOrg(year, dept.getDeptId()) != null) {
                settleOrg(year, dept.getDeptId());
            }
        }
        operLogService.record(user, "SAVE", "考核年参数", year, null, null, "保存现金流与院级兑现比例");
        return yearParamView(year);
    }

    @Transactional
    public void saveRollupNote(LoginUser user, int year, long orgId, String note) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可修改全院总表");
        }
        requireOrg(orgId);
        assertOpen(year);
        FsPerfOrg org = ensureOrg(year, orgId);
        org.setBoardNote(normalizeNote(note));
        orgMapper.updateById(org);
    }

    public List<Map<String, Object>> rollupCandidates(LoginUser user, int year) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可查看全院总表");
        }
        Set<Long> listed = new HashSet<>();
        for (FsPerfOrg org : boardsOf(year)) {
            if (hasSerial(org.getBoardJson())) {
                listed.add(org.getOrgId());
            }
        }
        List<Map<String, Object>> candidates = new ArrayList<>();
        for (SysDept dept : deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .orderByAsc(SysDept::getOrderNum)
                .orderByAsc(SysDept::getDeptId))) {
            if (dept.getDeptId() == null || listed.contains(dept.getDeptId())) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", dept.getDeptId());
            item.put("name", dept.getDeptName());
            candidates.add(item);
        }
        return candidates;
    }

    @Transactional
    public void saveRollupRow(LoginUser user, RollupRowForm form) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可修改全院总表");
        }
        if (form == null) {
            throw new IllegalArgumentException("请填写总表行");
        }
        int year = form.getYear();
        assertOpen(year);
        String name = form.getOrgName() == null ? "" : form.getOrgName().trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new IllegalArgumentException("请填写单位名称");
        }
        SysDept dept = form.getOrgId() == null ? findDeptByName(name) : requireOrg(form.getOrgId());
        if (dept == null) {
            dept = insertReviewDept(name);
        }
        FsPerfOrg org = ensureOrg(year, dept.getDeptId());
        if (form.getOrgId() == null && hasSerial(org.getBoardJson())) {
            throw new IllegalArgumentException("该单位已在本年总表中");
        }
        Map<String, Object> fields = form.getFields() == null ? Map.of() : form.getFields();
        Map<String, Object> board = new LinkedHashMap<>();
        board.put("orgLabel", name);
        BigDecimal serial = PerfJsonRows.money(fields.get("serial"));
        board.put("serial", serial == null ? nextSerial(year) : serial.intValue());
        for (String key : BOARD_MONEY) {
            board.put(key, PerfJsonRows.money(fields.get(key)));
        }
        org.setBoardJson(writeBoard(board));
        org.setBoardNote(normalizeNote(form.getNote()));
        orgMapper.updateById(org);
    }

    @Transactional
    public void deleteRollupRow(LoginUser user, int year, long orgId) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可修改全院总表");
        }
        requireOrg(orgId);
        assertOpen(year);
        FsPerfOrg org = findOrg(year, orgId);
        if (org == null) {
            return;
        }
        orgMapper.update(null, new LambdaUpdateWrapper<FsPerfOrg>()
                .eq(FsPerfOrg::getId, org.getId())
                .set(FsPerfOrg::getBoardJson, null)
                .set(FsPerfOrg::getBoardNote, ""));
    }

    private List<FsPerfOrg> boardsOf(int year) {
        return orgMapper.selectList(new LambdaQueryWrapper<FsPerfOrg>()
                .eq(FsPerfOrg::getPeriodYear, year)
                .isNotNull(FsPerfOrg::getBoardJson)
                .ne(FsPerfOrg::getBoardJson, ""));
    }

    private boolean hasSerial(String json) {
        if (json == null || json.isBlank()) {
            return false;
        }
        try {
            Map<String, Object> board = objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
            return PerfJsonRows.money(board.get("serial")) != null;
        } catch (Exception ex) {
            return false;
        }
    }

    private int nextSerial(int year) {
        int max = 0;
        for (FsPerfOrg org : boardsOf(year)) {
            if (!hasSerial(org.getBoardJson())) {
                continue;
            }
            try {
                Map<String, Object> board = objectMapper.readValue(org.getBoardJson(), new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                });
                BigDecimal serial = PerfJsonRows.money(board.get("serial"));
                if (serial != null) {
                    max = Math.max(max, serial.intValue());
                }
            } catch (Exception ignored) {
                // 坏掉的快照不参与序号。
            }
        }
        return max + 1;
    }

    private SysDept findDeptByName(String name) {
        return deptMapper.selectOne(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDeptName, name)
                .last("LIMIT 1"));
    }

    private SysDept insertReviewDept(String name) {
        SysDept dept = new SysDept();
        dept.setDeptId(nextDeptId());
        dept.setParentId(0L);
        dept.setAncestors("0");
        dept.setDeptName(name);
        dept.setOrderNum(99);
        dept.setStatus("0");
        dept.setDelFlag(0);
        dept.setRegion("NONE");
        dept.setBranch("NONE");
        dept.setFillable(0);
        deptMapper.insert(dept);
        return dept;
    }

    private long nextDeptId() {
        List<Object> values = deptMapper.selectObjs(new QueryWrapper<SysDept>().select("MAX(dept_id)"));
        if (values == null || values.isEmpty() || values.get(0) == null) {
            return 1L;
        }
        return ((Number) values.get(0)).longValue() + 1L;
    }

    private String writeBoard(Map<String, Object> cells) {
        try {
            return objectMapper.writeValueAsString(cells);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法保存总表");
        }
    }

    public Map<String, Object> adjusts(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanRead(user, orgId);
        requireOrg(orgId);
        ensureAdjustHeaders(year, orgId);
        return adjustView(year, orgId);
    }

    @Transactional
    public Map<String, Object> saveAdjusts(LoginUser user, int year, long orgId, List<AdjustForm> forms) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        ensureStructure(year, orgId);
        adjustMapper.delete(new LambdaQueryWrapper<FsPerfAdjust>()
                .eq(FsPerfAdjust::getPeriodYear, year)
                .eq(FsPerfAdjust::getOrgId, orgId));
        Set<String> headers = new HashSet<>();
        int extra = 0;
        for (AdjustForm form : forms == null ? List.<AdjustForm>of() : forms) {
            PerfAdjustCategory category = PerfAdjustCategory.parse(form.getCategoryCode());
            boolean header = form.getPreset() != null && form.getPreset() == 1;
            if (header) {
                if (headers.add(category.name())) {
                    insertHeader(year, orgId, category);
                }
                continue;
            }
            if (form.getProjectId() != null && !form.getProjectId().isBlank() && form.getBizYear() == null) {
                throw new IllegalArgumentException("挂了项目的调整行需要业务年度");
            }
            FsPerfAdjust row = new FsPerfAdjust();
            row.setPeriodYear(year);
            row.setOrgId(orgId);
            row.setCategoryCode(category.name());
            row.setDirection(category == PerfAdjustCategory.FREE
                    ? normalizeDirection(form.getDirection())
                    : category.direction());
            row.setProjectId(blankToNull(form.getProjectId()));
            row.setBizYear(form.getBizYear());
            row.setAmount(form.getAmount());
            row.setRemark(form.getRemark());
            row.setPreset(0);
            row.setCountInTotal(category.countsInTotal() ? 1 : 0);
            row.setSortNo(category.sortNo() + 1 + extra);
            adjustMapper.insert(row);
            extra++;
        }
        for (PerfAdjustCategory category : PerfAdjustCategory.values()) {
            if (category != PerfAdjustCategory.FREE && headers.add(category.name())) {
                insertHeader(year, orgId, category);
            }
        }
        applyCostWriteback(year, orgId);
        storeAdjustTotals(year, orgId);
        refreshOrg(year, orgId);
        return adjustView(year, orgId);
    }

    @Transactional
    public Map<String, Object> rollup(LoginUser user, int year) {
        if (!user.isFullAccess()) {
            throw new com.fsdemo.common.ForbiddenException("仅机关财务可查看全院总表");
        }
        FsPerfYear campaign = yearState(year);
        List<SysDept> depts = new ArrayList<>(deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getFillable, 1)
                .orderByAsc(SysDept::getOrderNum)
                .orderByAsc(SysDept::getDeptId)));
        Set<Long> seen = new HashSet<>();
        for (SysDept dept : depts) {
            seen.add(dept.getDeptId());
        }
        List<FsPerfOrg> importedBoards = orgMapper.selectList(new LambdaQueryWrapper<FsPerfOrg>()
                .eq(FsPerfOrg::getPeriodYear, year)
                .isNotNull(FsPerfOrg::getBoardJson)
                .ne(FsPerfOrg::getBoardJson, ""));
        for (FsPerfOrg importedOrg : importedBoards) {
            if (importedOrg.getOrgId() == null || !seen.add(importedOrg.getOrgId())) {
                continue;
            }
            SysDept extra = deptMapper.selectById(importedOrg.getOrgId());
            if (extra != null) {
                depts.add(extra);
            }
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysDept dept : depts) {
            FsPerfOrg org = orgView(year, dept.getDeptId());
            BigDecimal[] linked = assessmentTotals(year, dept.getDeptId());
            Map<String, Object> cleanup = cleanupRate(user, year, dept.getDeptId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("orgId", dept.getDeptId());
            row.put("orgName", dept.getDeptName());
            row.put("adjustInc", org.getAdjustInc());
            row.put("adjustDec", org.getAdjustDec());
            row.put("adjustNet", org.getAdjustNet());
            row.put("cleanupRatio", cleanup.get("ratio"));
            row.put("belowTen", cleanup.get("belowTen"));
            row.put("cleanupReady", cleanup.get("ready"));
            row.put("cashIncome", PerfWage.referencedCash(org.getCashIncome(), linked[0]));
            row.put("initialProfit", org.getInitialProfit());
            BigDecimal[] profitAdjust = profitAdjustments(year, dept.getDeptId());
            row.put("profitInc", profitAdjust[0]);
            row.put("profitDec", profitAdjust[1]);
            row.put("priorAllocProfit", profitAdjust[2]);
            row.put("profitDeduct", linked[2]);
            row.put("agedDeduct", linked[2]);
            row.put("outputDeduct", linked[3]);
            row.put("assessProfit", subtractMoney(org.getInitialProfit(), linked[2]));
            row.put("profitRate", org.getProfitRate());
            row.put("rateGap", rateGap(org.getProfitRate()));
            row.put("rateDeduct", org.getRateDeduct());
            row.put("arIncrease", org.getArIncrease());
            row.put("arDeduct", org.getArDeduct());
            row.put("costExcessDeduct", org.getCostExcessDeduct());
            row.put("netCash", org.getNetCash());
            row.put("distributable", org.getDistributable());
            row.put("coverageRate", org.getCoverageRate());
            row.put("cashflowDeductRate", org.getCashflowDeductRate());
            row.put("cashflowFactor", org.getCashflowFactor());
            row.put("adjustedDistributable", org.getAdjustedDistributable());
            row.put("wageAdjust", null);
            row.put("actualWage", org.getPayableWage());
            row.put("revisedPerCapita", null);
            row.put("issuedPerCapita", null);
            row.put("distributableWage", null);
            row.put("actualTurnInProfit", null);
            row.put("factor15", null);
            row.put("factor20a", null);
            row.put("factor10", null);
            row.put("factor20b", null);
            row.put("unsettledCostRate", null);
            row.put("serial", null);
            row.put("boardImported", false);
            row.put("managerDeduct", org.getManagerDeduct());
            row.put("headcount", PerfWage.assessHeadcount(
                    org.getHeadcountOperator(), org.getHeadcountEmployee(), org.getHeadcount()));
            row.put("perCapitaProfit", org.getPerCapitaProfit());
            Map<String, Object> people = peopleService.snapshot(dept, org);
            row.put("overseas", people.get("overseas"));
            row.put("floorShortCount", people.get("shortCount"));
            row.put("perCapitaWage", org.getPerCapitaWage());
            row.put("wagePool", org.getWagePool());
            row.put("instituteHold", org.getInstituteHold());
            row.put("payableWage", org.getPayableWage());
            row.put("turnedInWage", PerfWage.turnedInWage(org.getAdjustedDistributable(), org.getWagePool()));
            row.put("awardEligible", org.getAwardEligible());
            overlayBoard(row, org.getBoardJson());
            row.put("note", org.getBoardNote() == null ? "" : org.getBoardNote());
            rows.add(row);
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("status", campaign.getStatus());
        Map<String, Object> board = approvalQueries.board(user, FlowService.YEAR_LOCK, year, 0, 0L);
        view.put("node", board.get("node"));
        view.put("canAct", board.get("canAct"));
        view.put("nodes", board.get("nodes"));
        view.put("opinions", board.get("opinions"));
        view.put("returnComment", flowService.latestReturn(FlowService.YEAR_LOCK, year, 0, 0L));
        rows.sort(java.util.Comparator.comparing(
                (Map<String, Object> row) -> PerfJsonRows.money(row.get("serial")),
                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
        if (year == 2025) {
            rows.removeIf(row -> !Boolean.TRUE.equals(row.get("boardImported"))
                    || PerfJsonRows.money(row.get("serial")) == null);
        }
        view.put("rows", rows);
        return view;
    }

    private static final BigDecimal BOARD_RATE_FLOOR = new BigDecimal("0.11");
    private static final String[] BOARD_MONEY = {
            "cashIncome", "initialProfit", "agedDeduct", "outputDeduct", "assessProfit", "profitRate", "rateGap", "rateDeduct",
            "arIncrease", "arDeduct", "netCash", "unsettledCostRate", "costExcessDeduct", "coverageRate",
            "distributable", "factor15", "factor20a", "factor10", "factor20b", "adjustedDistributable",
            "headcount", "perCapitaProfit", "perCapitaWage", "wagePool", "wageAdjust", "actualWage",
            "turnedInWage", "revisedPerCapita", "issuedPerCapita", "distributableWage", "actualTurnInProfit"
    };

    /** 定稿快照盖住同一列的测算数。快照里没有的列仍留测算值。 */
    private void overlayBoard(Map<String, Object> row, String json) {
        if (json == null || json.isBlank()) {
            return;
        }
        Map<String, Object> board;
        try {
            board = objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ex) {
            return;
        }
        if (board.isEmpty()) {
            return;
        }
        row.put("boardImported", true);
        Object label = board.get("orgLabel");
        String orgLabel = PerfJsonRows.text(label);
        if (orgLabel != null) {
            row.put("orgName", orgLabel);
        }
        for (String key : BOARD_MONEY) {
            if (!board.containsKey(key)) {
                continue;
            }
            Object raw = board.get(key);
            if (raw == null || String.valueOf(raw).isBlank()) {
                row.put(key, null);
                continue;
            }
            row.put(key, PerfJsonRows.money(raw));
        }
        Object serial = board.get("serial");
        if (serial != null && !String.valueOf(serial).isBlank()) {
            row.put("serial", PerfJsonRows.money(serial));
        }
    }

    private static BigDecimal subtractMoney(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return null;
        }
        return nz(left).subtract(nz(right));
    }

    private static BigDecimal rateGap(BigDecimal profitRate) {
        if (profitRate == null) {
            return null;
        }
        if (profitRate.compareTo(BOARD_RATE_FLOOR) > 0) {
            return BigDecimal.ZERO;
        }
        return BOARD_RATE_FLOOR.subtract(profitRate).multiply(new BigDecimal("2"));
    }

    private void applyCostWriteback(int year, long orgId) {
        Map<String, BigDecimal> inc = new HashMap<>();
        Map<String, BigDecimal> dec = new HashMap<>();
        for (FsPerfAdjust row : listAdjust(year, orgId)) {
            if (row.getCountInTotal() == null || row.getCountInTotal() != 1) {
                continue;
            }
            if (row.getProjectId() == null || row.getBizYear() == null || row.getAmount() == null) {
                continue;
            }
            String key = dataKey(row.getProjectId(), row.getBizYear());
            Map<String, BigDecimal> bucket = "DEC".equals(row.getDirection()) ? dec : inc;
            bucket.put(key, nz(bucket.get(key)).add(row.getAmount()));
        }
        for (FsPerfLine line : listLines(year, orgId)) {
            if (!DATA.equals(line.getRowKind())) {
                continue;
            }
            String key = line.getLineKey();
            if (!inc.containsKey(key) && !dec.containsKey(key)) {
                continue;
            }
            line.setCostInc(inc.getOrDefault(key, BigDecimal.ZERO));
            line.setCostDec(dec.getOrDefault(key, BigDecimal.ZERO));
            lineMapper.updateById(line);
        }
    }

    private void storeAdjustTotals(int year, long orgId) {
        BigDecimal inc = BigDecimal.ZERO;
        BigDecimal dec = BigDecimal.ZERO;
        for (FsPerfAdjust row : listAdjust(year, orgId)) {
            if (row.getCountInTotal() == null || row.getCountInTotal() != 1 || row.getAmount() == null) {
                continue;
            }
            if ("DEC".equals(row.getDirection())) {
                dec = dec.add(row.getAmount());
            } else {
                inc = inc.add(row.getAmount());
            }
        }
        FsPerfOrg org = ensureOrg(year, orgId);
        org.setAdjustInc(inc);
        org.setAdjustDec(dec);
        org.setAdjustNet(inc.subtract(dec));
        orgMapper.updateById(org);
    }

    private Map<String, Object> adjustView(int year, long orgId) {
        FsPerfOrg org = orgView(year, orgId);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("orgId", orgId);
        view.put("rows", listAdjust(year, orgId));
        view.put("adjustInc", org.getAdjustInc());
        view.put("adjustDec", org.getAdjustDec());
        view.put("adjustNet", org.getAdjustNet());
        view.put("node", flowService.openNode(FlowService.YEAR_LOCK, year, 0, 0L));
        List<Map<String, String>> categories = new ArrayList<>();
        for (PerfAdjustCategory category : PerfAdjustCategory.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", category.name());
            item.put("label", category.label());
            item.put("direction", category.direction());
            categories.add(item);
        }
        view.put("categories", categories);
        return view;
    }

    private void ensureAdjustHeaders(int year, long orgId) {
        List<FsPerfAdjust> rows = listAdjust(year, orgId);
        if (!rows.isEmpty()) {
            return;
        }
        for (PerfAdjustCategory category : PerfAdjustCategory.values()) {
            if (category == PerfAdjustCategory.FREE) {
                continue;
            }
            insertHeader(year, orgId, category);
        }
    }

    private void insertHeader(int year, long orgId, PerfAdjustCategory category) {
        FsPerfAdjust row = new FsPerfAdjust();
        row.setPeriodYear(year);
        row.setOrgId(orgId);
        row.setCategoryCode(category.name());
        row.setDirection(category.direction());
        row.setPreset(1);
        row.setCountInTotal(0);
        row.setSortNo(category.sortNo());
        row.setRemark(category == PerfAdjustCategory.HEAT ? "已统计进津补贴，不重复计入" : category.label());
        adjustMapper.insert(row);
    }

    private void fillBookIfEmpty(FsPerfLine line, Map<String, Object> detail) {
        if (detail == null) {
            if (line.getBaseAmt() == null) {
                line.setBaseAmt(line.getUnsettledAmt());
            }
            return;
        }
        line.setOutputAmt(first(line.getOutputAmt(), firstMoney(detail, "yearOutput", "completedOutput")));
        line.setSettledAmt(first(line.getSettledAmt(), PerfJsonRows.money(detail.get("settleSubtotal"))));
        line.setVatAmt(first(line.getVatAmt(), PerfJsonRows.money(detail.get("currentVat"))));
        line.setArAmt(first(line.getArAmt(), PerfJsonRows.money(detail.get("arPart"))));
        line.setUnsettledAmt(first(line.getUnsettledAmt(), PerfJsonRows.money(detail.get("unsettledIncome"))));
        line.setCostUntransferred(first(line.getCostUntransferred(), PerfJsonRows.money(detail.get("costUntransferred"))));
        line.setBookProfit(first(line.getBookProfit(), PerfJsonRows.money(detail.get("profit"))));
        if (line.getBaseAmt() == null) {
            line.setBaseAmt(line.getUnsettledAmt());
        }
    }

    /** 读取未建立的年度时返回默认状态，避免并行GET创建同一条年度记录。 */
    private FsPerfYear yearState(int year) {
        checkYear(year);
        FsPerfYear found = yearMapper.selectOne(new LambdaQueryWrapper<FsPerfYear>().eq(FsPerfYear::getPeriodYear, year));
        if (found != null) return found;
        FsPerfYear empty = new FsPerfYear();
        empty.setPeriodYear(year);
        empty.setStatus(OPEN);
        return empty;
    }

    /** 仅写事务建立年度，再由assertOpen取得业务行锁。 */
    private FsPerfYear ensureYear(int year) {
        FsPerfYear row = yearState(year);
        if (row.getId() == null) {
            try { yearMapper.insert(row); }
            catch (DuplicateKeyException ignored) { return yearState(year); }
        }
        return row;
    }

    private FsPerfOrg ensureOrg(int year, long orgId) {
        FsPerfOrg found = findOrg(year, orgId);
        if (found != null) {
            return found;
        }
        FsPerfOrg created = new FsPerfOrg();
        created.setPeriodYear(year);
        created.setOrgId(orgId);
        orgMapper.insert(created);
        return created;
    }

    private FsPerfOrg findOrg(int year, long orgId) {
        return orgMapper.selectOne(new LambdaQueryWrapper<FsPerfOrg>()
                .eq(FsPerfOrg::getPeriodYear, year)
                .eq(FsPerfOrg::getOrgId, orgId));
    }

    /** 查询缺省单位仅构造空视图，不创建或结算考核结果。 */
    private FsPerfOrg orgView(int year, long orgId) {
        FsPerfOrg org = findOrg(year, orgId);
        if (org == null) {
            org = new FsPerfOrg();
            org.setPeriodYear(year);
            org.setOrgId(orgId);
        }
        return org;
    }

    private void ensureStructure(int year, long orgId) {
        Map<String, FsPerfLine> byKey = new HashMap<>();
        for (FsPerfLine line : listLines(year, orgId)) {
            byKey.put(line.getLineKey(), line);
        }
        repairStructure(year, orgId, byKey, "sub:SELF", SUBTOTAL, "SELF", "自有项目小计", 2000);
        repairStructure(year, orgId, byKey, "sub:INTERNAL", SUBTOTAL, "INTERNAL", "内部合作项目小计", 4000);
        repairStructure(year, orgId, byKey, "sub:COOP", SUBTOTAL, "COOP", "合作项目小计", 6000);
        repairStructure(year, orgId, byKey, "fee", FEE, null, "日常经营费调整利润", 7000);
        repairStructure(year, orgId, byKey, "total", TOTAL, null, "单项目考核利润合计", 8000);
    }

    private void repairStructure(
            int year,
            long orgId,
            Map<String, FsPerfLine> byKey,
            String key,
            String kind,
            String section,
            String name,
            int sort
    ) {
        FsPerfLine line = byKey.get(key);
        if (line == null) {
            insertStructure(year, orgId, byKey, key, kind, section, name, sort);
            return;
        }
        boolean dirty = false;
        if (name != null && !name.equals(line.getProjectName())) {
            line.setProjectName(name);
            dirty = true;
        }
        if (line.getSortNo() == null || line.getSortNo() != sort) {
            line.setSortNo(sort);
            dirty = true;
        }
        if (dirty) {
            lineMapper.updateById(line);
        }
    }

    private void insertStructure(
            int year,
            long orgId,
            Map<String, FsPerfLine> byKey,
            String key,
            String kind,
            String section,
            String name,
            int sort
    ) {
        if (byKey.containsKey(key)) {
            return;
        }
        FsPerfLine line = newLine(year, orgId, key, sort);
        line.setRowKind(kind);
        line.setSectionCode(section);
        line.setProjectName(name);
        lineMapper.insert(line);
    }

    private FsPerfLine newLine(int year, long orgId, String key, int sort) {
        FsPerfLine line = new FsPerfLine();
        line.setPeriodYear(year);
        line.setOrgId(orgId);
        line.setLineKey(key);
        line.setRowKind(DATA);
        line.setManualOverride(0);
        line.setQualityOnly(0);
        line.setConstruction(0);
        line.setAdjustSplit(0);
        line.setSortNo(sort);
        return line;
    }

    private List<FsPerfLine> listLines(int year, long orgId) {
        return lineMapper.selectList(new LambdaQueryWrapper<FsPerfLine>()
                .eq(FsPerfLine::getPeriodYear, year)
                .eq(FsPerfLine::getOrgId, orgId)
                .orderByAsc(FsPerfLine::getSortNo)
                .orderByAsc(FsPerfLine::getId));
    }

    private List<FsPerfAdjust> listAdjust(int year, long orgId) {
        return adjustMapper.selectList(new LambdaQueryWrapper<FsPerfAdjust>()
                .eq(FsPerfAdjust::getPeriodYear, year)
                .eq(FsPerfAdjust::getOrgId, orgId)
                .orderByAsc(FsPerfAdjust::getSortNo)
                .orderByAsc(FsPerfAdjust::getId));
    }

    private Map<String, FsPerfLine> indexData(int year, long orgId) {
        Map<String, FsPerfLine> map = new HashMap<>();
        for (FsPerfLine line : listLines(year, orgId)) {
            if (DATA.equals(line.getRowKind())) {
                map.put(line.getLineKey(), line);
            }
        }
        return map;
    }

    private FsSheet decemberDetail(int year, long orgId) {
        return sheetMapper.selectOne(new LambdaQueryWrapper<FsSheet>()
                .eq(FsSheet::getPeriodYear, year)
                .eq(FsSheet::getPeriodMonth, 12)
                .eq(FsSheet::getOrgId, orgId)
                .eq(FsSheet::getKind, SheetService.KIND_DETAIL));
    }

    private List<Map<String, Object>> projectRows(long orgId) {
        FsSheet sheet = sheetMapper.selectOne(new LambdaQueryWrapper<FsSheet>()
                .eq(FsSheet::getPeriodYear, SheetService.PROJECT_YEAR)
                .eq(FsSheet::getPeriodMonth, SheetService.PROJECT_MONTH)
                .eq(FsSheet::getOrgId, orgId)
                .eq(FsSheet::getKind, SheetService.KIND_PROJECT));
        if (sheet == null) {
            return List.of();
        }
        return PerfJsonRows.rows(objectMapper, sheet.getDataJson()).stream()
                .filter(row -> !PerfJsonRows.isTotal(row))
                .toList();
    }

    /** 考核行的项目编号以本单位项目信息为准。对上项目后覆盖旧编号，临时主键不当成编号。 */
    private void fillProjectNumbers(long orgId, List<FsPerfLine> lines) {
        Map<String, String> byId = new HashMap<>();
        Map<String, String> byName = new HashMap<>();
        java.util.Set<String> ambiguous = new java.util.HashSet<>();
        for (Map<String, Object> project : projectRows(orgId)) {
            String id = PerfJsonRows.text(project.get("id"));
            String number = PerfJsonRows.text(project.get("projectNo"));
            String name = compactName(PerfJsonRows.text(project.get("projectName")));
            if (id != null && number != null) {
                byId.put(id, number);
            }
            if (name != null && number != null) {
                String previous = byName.put(name, number);
                if (previous != null && !previous.equals(number)) {
                    ambiguous.add(name);
                }
            }
        }
        byName.keySet().removeAll(ambiguous);
        Map<Integer, String> bySerial = new HashMap<>();
        for (FsPerfLine line : lines) {
            if (!"DATA".equals(line.getRowKind()) || line.getSerialNo() == null) {
                continue;
            }
            String resolved = resolveProjectNo(line, byId, byName);
            if (resolved != null) {
                bySerial.put(line.getSerialNo(), resolved);
            }
        }
        for (FsPerfLine line : lines) {
            String resolved = resolveProjectNo(line, byId, byName);
            if (resolved == null && line.getSerialNo() != null) {
                resolved = bySerial.get(line.getSerialNo());
            }
            if (resolved != null) {
                line.setProjectNo(resolved);
            } else if (!officialProjectNo(line.getProjectNo())) {
                line.setProjectNo(null);
            }
        }
    }

    private static String resolveProjectNo(FsPerfLine line, Map<String, String> byId, Map<String, String> byName) {
        if (line.getProjectId() != null) {
            String fromId = byId.get(line.getProjectId());
            if (fromId != null) {
                return fromId;
            }
        }
        String name = compactName(line.getProjectName());
        return name == null ? null : byName.get(name);
    }

    private static String compactName(String name) {
        if (name == null) {
            return null;
        }
        String compact = name.trim().replaceAll("\\s+", "");
        return compact.isEmpty() ? null : compact;
    }

    private static boolean officialProjectNo(String value) {
        return value != null && value.matches("\\d{4}-\\d{1,6}");
    }

    private static String normalizeProjectNo(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > 64) {
            throw new IllegalArgumentException("项目编号不能超过 64 字");
        }
        return trimmed;
    }

    private Map<String, Map<String, Object>> indexDetail(FsSheet december) {
        Map<String, Map<String, Object>> map = new HashMap<>();
        if (december == null) {
            return map;
        }
        for (Map<String, Object> row : PerfJsonRows.rows(objectMapper, december.getDataJson())) {
            if (PerfJsonRows.isTotal(row)) {
                continue;
            }
            String projectId = PerfJsonRows.text(row.get("projectId"));
            if (projectId != null) {
                map.putIfAbsent(projectId, row);
            }
        }
        return map;
    }

    private CleanupRead readCleanup(int year, long orgId) {
        PerfCleanupMath.Totals totals = PerfCleanupMath.Totals.empty();
        boolean found = false;
        for (String code : List.of("CLEANUP_SELF", "CLEANUP_COOP")) {
            FsFormSheet sheet = cleanupSheet(code, year, orgId);
            if (sheet == null) {
                continue;
            }
            found = true;
            totals = totals.add(PerfCleanupMath.accumulate(PerfJsonRows.rows(objectMapper, sheet.getDataJson())));
        }
        return new CleanupRead(found, totals);
    }

    private boolean cleanupBelowTen(int year, long orgId) {
        CleanupRead read = readCleanup(year, orgId);
        return read.found() && PerfCleanupMath.belowTen(PerfCleanupMath.ratio(read.totals()));
    }

    private PerfYearRule yearRule(int year) {
        FsPerfYearParam row = findYearParam(year);
        if (row == null) {
            return PerfYearRule.DEFAULTS;
        }
        return new PerfYearRule(
                row.getCashflowSlope(),
                row.getCashflowCap(),
                row.getCashflowOverDeduct(),
                row.getInstituteRatio());
    }

    private FsPerfYearParam findYearParam(int year) {
        return yearParamMapper.selectOne(new LambdaQueryWrapper<FsPerfYearParam>()
                .eq(FsPerfYearParam::getPeriodYear, year));
    }

    private Map<String, Object> yearParamView(int year) {
        FsPerfYearParam row = findYearParam(year);
        PerfYearRule rule = yearRule(year);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("stored", row != null);
        view.put("cashflowSlope", rule.slope());
        view.put("cashflowCap", rule.cap());
        view.put("cashflowOverDeduct", rule.overDeduct());
        view.put("instituteRatio", rule.instituteRatio());
        String note = row == null ? null : row.getNote();
        view.put("note", note == null || note.isBlank() ? null : note);
        view.put("status", yearState(year).getStatus());
        return view;
    }

    private static BigDecimal requireRate(BigDecimal value, String label) {
        if (value == null) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        if (value.signum() < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(label + "需在 0 到 100% 之间");
        }
        return value.setScale(4, java.math.RoundingMode.HALF_UP);
    }

    private static String normalizeNote(String note) {
        if (note == null || note.isBlank()) {
            return "";
        }
        String trimmed = note.trim();
        if (trimmed.length() > 200) {
            throw new IllegalArgumentException("备注不能超过 200 字");
        }
        return trimmed;
    }

    private static boolean sameMoney(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == null && right == null;
        }
        return left.compareTo(right) == 0;
    }

    private FsFormSheet cleanupSheet(String bizCode, int year, long orgId) {
        FsFormTemplate template = templateMapper.selectOne(new LambdaQueryWrapper<FsFormTemplate>()
                .eq(FsFormTemplate::getBizCode, bizCode));
        if (template == null) {
            return null;
        }
        return formSheetMapper.selectOne(new LambdaQueryWrapper<FsFormSheet>()
                .eq(FsFormSheet::getTemplateId, template.getId())
                .eq(FsFormSheet::getPeriodYear, year)
                .eq(FsFormSheet::getPeriodMonth, 12)
                .eq(FsFormSheet::getOrgId, orgId));
    }

    private SysDept requireOrg(long orgId) {
        SysDept dept = deptMapper.selectById(orgId);
        if (dept == null) {
            throw new IllegalArgumentException("经营单位不存在");
        }
        return dept;
    }

    private void assertOpen(int year) {
        ensureYear(year);
        FsPerfYear campaign = yearMapper.lockYear(year);
        if (LOCKED.equals(campaign.getStatus())) {
            throw new IllegalArgumentException("考核年度已锁定");
        }
        if (flowService.activeForUpdate(new ApprovalRef("YEAR", year, 0, 0)) != null) {
            throw new IllegalArgumentException("考核年已提交，退回后才能修改");
        }
    }

    private static void checkYear(int year) {
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("考核年度不正确");
        }
    }

    static String dataKey(String projectId, int bizYear) {
        return "p:" + projectId + ":" + bizYear;
    }

    private static int sortFor(String section, int seq) {
        int base = switch (section == null ? "SELF" : section) {
            case "SELF" -> 1000;
            case "INTERNAL" -> 3000;
            case "COOP" -> 5000;
            default -> 1000;
        };
        return base + seq;
    }

    private static String normalizeRowKind(String raw) {
        if (raw == null || raw.isBlank() || DATA.equals(raw)) {
            return DATA;
        }
        if (DETAIL.equals(raw)) {
            return DETAIL;
        }
        throw new IllegalArgumentException("未知考核行");
    }

    private boolean hasBookLines(int year, long orgId) {
        for (FsPerfLine line : listLines(year, orgId)) {
            if (line.getSerialNo() != null) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeSection(String raw) {
        if (raw == null || raw.isBlank()) {
            return "SELF";
        }
        return switch (raw) {
            case "SELF", "INTERNAL", "COOP" -> raw;
            default -> throw new IllegalArgumentException("未知考核分段");
        };
    }

    private static String normalizeRegion(String raw) {
        if (raw == null || raw.isBlank() || PerfFormulas.DOMESTIC.equals(raw)) {
            return PerfFormulas.DOMESTIC;
        }
        if (PerfFormulas.OVERSEAS.equals(raw)) {
            return PerfFormulas.OVERSEAS;
        }
        throw new IllegalArgumentException("未知区域口径");
    }

    private static String normalizeDirection(String raw) {
        if ("DEC".equals(raw)) {
            return "DEC";
        }
        if ("INC".equals(raw) || raw == null || raw.isBlank()) {
            return "INC";
        }
        throw new IllegalArgumentException("调整方向只能是调增或调减");
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static BigDecimal first(BigDecimal current, BigDecimal incoming) {
        return current != null ? current : incoming;
    }

    private static BigDecimal firstMoney(Map<String, Object> row, String primary, String fallback) {
        BigDecimal value = PerfJsonRows.money(row.get(primary));
        return value != null ? value : PerfJsonRows.money(row.get(fallback));
    }

    @Transactional
    public Map<String, Object> saveOrg(LoginUser user, int year, long orgId, OrgForm form) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        FsPerfOrg org = ensureOrg(year, orgId);
        if (form != null) {
            org.setCashIncome(form.getCashIncome());
            org.setNetCash(form.getNetCash());
            org.setArOpening(form.getArOpening());
            org.setArEnding(form.getArEnding());
            org.setArIncrease(form.getArIncrease());
            boolean headcountChanged = !sameMoney(org.getHeadcount(), form.getHeadcount())
                    || !sameMoney(org.getHeadcountOperator(), form.getHeadcountOperator())
                    || !sameMoney(org.getHeadcountEmployee(), form.getHeadcountEmployee());
            org.setHeadcount(form.getHeadcount());
            org.setHeadcountOperator(form.getHeadcountOperator());
            org.setHeadcountEmployee(form.getHeadcountEmployee());
            if (headcountChanged || org.getHeadcountSource() == null) {
                org.setHeadcountSource(FsPerfOrg.HEADCOUNT_MANUAL);
            }
            org.setScaleFactor(form.getScaleFactor() == null ? BigDecimal.ONE : form.getScaleFactor());
        }
        orgMapper.updateById(org);
        settleOrg(year, orgId);
        return assess(user, year, orgId);
    }

    public Map<String, Object> annex(LoginUser user, int year, long orgId, String sheetCode) {
        PerfAccess.assertCanRead(user, orgId);
        requireOrg(orgId);
        PerfAnnexSheet sheet = PerfAnnexSheet.parse(sheetCode);
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        String totalKey = PerfAnnexMath.totalKey(sheet);
        for (FsPerfAnnex stored : listAnnex(year, orgId, sheet.name())) {
            Map<String, Object> cells = readAnnex(stored.getDataJson());
            cells.put("id", stored.getId() == null ? "" : String.valueOf(stored.getId()));
            cells.put("kind", "DATA");
            rows.add(cells);
            total = total.add(nz(PerfJsonRows.money(cells.get(totalKey))));
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("orgId", orgId);
        view.put("sheetCode", sheet.name());
        view.put("rows", rows);
        view.put("total", total);
        view.put("campaignStatus", yearState(year).getStatus());
        view.put("node", flowService.openNode(FlowService.YEAR_LOCK, year, 0, 0L));
        return view;
    }

    @Transactional
    public Map<String, Object> saveAnnex(LoginUser user, int year, long orgId, String sheetCode, List<Map<String, Object>> forms) {
        PerfAccess.assertCanWrite(user, orgId);
        requireOrg(orgId);
        assertOpen(year);
        PerfAnnexSheet sheet = PerfAnnexSheet.parse(sheetCode);
        annexMapper.delete(new LambdaQueryWrapper<FsPerfAnnex>()
                .eq(FsPerfAnnex::getPeriodYear, year)
                .eq(FsPerfAnnex::getOrgId, orgId)
                .eq(FsPerfAnnex::getSheetCode, sheet.name()));
        int sort = 1;
        for (Map<String, Object> form : forms == null ? List.<Map<String, Object>>of() : forms) {
            Map<String, Object> cells = new LinkedHashMap<>();
            if (form != null) {
                cells.putAll(form);
            }
            cells.remove("id");
            cells.remove("kind");
            if (cells.values().stream().allMatch(value -> value == null || String.valueOf(value).isBlank())) {
                continue;
            }
            PerfAnnexMath.apply(sheet, cells);
            FsPerfAnnex row = new FsPerfAnnex();
            row.setPeriodYear(year);
            row.setOrgId(orgId);
            row.setSheetCode(sheet.name());
            row.setSortNo(sort++);
            row.setDataJson(writeAnnex(cells));
            annexMapper.insert(row);
        }
        return annex(user, year, orgId, sheet.name());
    }

    private Map<String, Object> readAnnex(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    private String writeAnnex(Map<String, Object> cells) {
        try {
            return objectMapper.writeValueAsString(cells);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法保存附表");
        }
    }

    private List<FsPerfAnnex> listAnnex(int year, long orgId, String sheetCode) {
        return annexMapper.selectList(new LambdaQueryWrapper<FsPerfAnnex>()
                .eq(FsPerfAnnex::getPeriodYear, year)
                .eq(FsPerfAnnex::getOrgId, orgId)
                .eq(FsPerfAnnex::getSheetCode, sheetCode)
                .orderByAsc(FsPerfAnnex::getSortNo)
                .orderByAsc(FsPerfAnnex::getId));
    }

    public Map<String, Object> awards(LoginUser user, int year, long orgId) {
        PerfAccess.assertCanRead(user, orgId);
        requireOrg(orgId);
        FsPerfOrg org = orgView(year, orgId);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("orgId", orgId);
        view.put("campaignStatus", yearState(year).getStatus());
        view.put("node", flowService.openNode(FlowService.YEAR_LOCK, year, 0, 0L));
        view.put("awardEligible", org.getAwardEligible());
        view.put("rows", listAwards(year, orgId));
        List<Map<String, String>> types = new ArrayList<>();
        for (PerfAwardCode code : PerfAwardCode.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", code.name());
            item.put("label", code.label());
            types.add(item);
        }
        view.put("types", types);
        return view;
    }

    @Transactional
    public Map<String, Object> saveAward(LoginUser user, AwardForm form) {
        PerfAccess.assertCanWrite(user, form.getOrgId());
        requireOrg(form.getOrgId());
        assertOpen(form.getYear());
        PerfAwardCode.parse(form.getAwardCode());
        FsPerfOrg org = ensureOrg(form.getYear(), form.getOrgId());
        settleOrg(form.getYear(), form.getOrgId());
        org = findOrg(form.getYear(), form.getOrgId());
        String status = form.getStatus() == null ? "DRAFT" : form.getStatus();
        if (!user.isFullAccess() && "APPROVED".equals(status)) {
            throw new com.fsdemo.common.ForbiddenException("核定专项奖需要机关财务");
        }
        if ("APPROVED".equals(status) && org.getAwardEligible() != null && org.getAwardEligible() == 0) {
            throw new IllegalArgumentException("应收账款较年初降幅未达到10%，不参与专项奖");
        }
        FsPerfAward row = form.getId() == null ? new FsPerfAward() : awardMapper.selectById(form.getId());
        if (row == null) {
            throw new IllegalArgumentException("专项奖不存在");
        }
        if (form.getId() != null && (form.getOrgId() != row.getOrgId() || form.getYear() != row.getPeriodYear())) {
            throw new IllegalArgumentException("专项奖不属于该经营单位");
        }
        row.setPeriodYear(form.getYear());
        row.setOrgId(form.getOrgId());
        row.setAwardCode(form.getAwardCode());
        row.setDeclaredAmt(form.getDeclaredAmt());
        row.setRemark(form.getRemark());
        if ("APPROVED".equals(status)) {
            row.setApprovedAmt(form.getApprovedAmt() != null ? form.getApprovedAmt() : form.getDeclaredAmt());
            row.setStatus("APPROVED");
        } else if ("SUBMITTED".equals(status)) {
            row.setStatus("SUBMITTED");
            row.setApprovedAmt(null);
        } else {
            row.setStatus("DRAFT");
            row.setApprovedAmt(null);
        }
        if (form.getId() == null) {
            awardMapper.insert(row);
        } else {
            awardMapper.updateById(row);
        }
        settleOrg(form.getYear(), form.getOrgId());
        return awards(user, form.getYear(), form.getOrgId());
    }

    @Transactional
    public Map<String, Object> deleteAward(LoginUser user, long id) {
        FsPerfAward row = awardMapper.selectById(id);
        if (row == null) {
            throw new IllegalArgumentException("专项奖不存在");
        }
        PerfAccess.assertCanWrite(user, row.getOrgId());
        assertOpen(row.getPeriodYear());
        if ("APPROVED".equals(row.getStatus())) {
            throw new IllegalArgumentException("已核定的专项奖不能删除");
        }
        int year = row.getPeriodYear();
        long orgId = row.getOrgId();
        awardMapper.deleteById(id);
        settleOrg(year, orgId);
        return awards(user, year, orgId);
    }

    /** 按经营单位考核表重算项目公式，再把收现合计和考核利润合计推进单位结果。 */
    private void refreshOrg(int year, long orgId) {
        ensureStructure(year, orgId);
        List<FsPerfLine> lines = listLines(year, orgId);
        PerfWage.inheritAdjustments(lines, year);
        for (FsPerfLine line : lines) {
            if (DATA.equals(line.getRowKind()) || DETAIL.equals(line.getRowKind())) {
                PerfFormulas.apply(line);
                PerfWage.applyProfit(line);
            }
        }
        PerfFormulas.fillSubtotals(lines);
        PerfWage.fillSheetTotals(lines);
        for (FsPerfLine line : lines) {
            lineMapper.updateById(line);
        }
        settleOrg(year, orgId);
    }

    /** 收现合计、考核利润合计、三年以上回款扣减、产值折减。下标 0、1、2、3。 */
    private BigDecimal[] assessmentTotals(int year, long orgId) {
        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal profit = BigDecimal.ZERO;
        BigDecimal agedReturn = BigDecimal.ZERO;
        BigDecimal outputDeduct = BigDecimal.ZERO;
        for (FsPerfLine line : listLines(year, orgId)) {
            if (!DATA.equals(line.getRowKind())) {
                continue;
            }
            cash = cash.add(nz(line.getCashIncome()));
            profit = profit.add(nz(line.getAssessProfit()));
            agedReturn = agedReturn.add(nz(line.getProfitDeduct()));
            outputDeduct = outputDeduct.add(nz(line.getOutputDeduct()));
        }
        return new BigDecimal[]{cash, profit, agedReturn, outputDeduct};
    }

    /** 项目行利润调增、调减合计。没有数时返回空，避免把空表显示成 0。 */
    private BigDecimal[] profitAdjustments(int year, long orgId) {
        BigDecimal inc = BigDecimal.ZERO;
        BigDecimal dec = BigDecimal.ZERO;
        BigDecimal priorAlloc = BigDecimal.ZERO;
        boolean anyInc = false;
        boolean anyDec = false;
        boolean anyAlloc = false;
        for (FsPerfLine line : listLines(year, orgId)) {
            if (!DATA.equals(line.getRowKind())) {
                continue;
            }
            if (line.getPriorProfitInc() != null || line.getProfitInc() != null) {
                anyInc = true;
                inc = inc.add(nz(line.getPriorProfitInc()).add(nz(line.getProfitInc())));
            }
            if (line.getPriorProfitDec() != null || line.getProfitDec() != null) {
                anyDec = true;
                dec = dec.add(nz(line.getPriorProfitDec()).add(nz(line.getProfitDec())));
            }
            if (line.getPriorAllocProfit() != null) {
                anyAlloc = true;
                priorAlloc = priorAlloc.add(line.getPriorAllocProfit());
            }
        }
        return new BigDecimal[]{anyInc ? inc : null, anyDec ? dec : null, anyAlloc ? priorAlloc : null};
    }

    private void settleOrg(int year, long orgId) {
        SysDept dept = requireOrg(orgId);
        FsPerfOrg org = ensureOrg(year, orgId);
        BigDecimal lineCash = BigDecimal.ZERO;
        BigDecimal lineProfit = BigDecimal.ZERO;
        BigDecimal lineExcess = BigDecimal.ZERO;
        for (FsPerfLine line : listLines(year, orgId)) {
            if (!DATA.equals(line.getRowKind())) {
                continue;
            }
            lineCash = lineCash.add(nz(line.getCashIncome()));
            lineProfit = lineProfit.add(nz(line.getAssessProfit()));
            lineExcess = lineExcess.add(nz(line.getCostExcess()));
        }
        String region = PerfFormulas.OVERSEAS.equalsIgnoreCase(dept.getRegion())
                ? PerfFormulas.OVERSEAS
                : PerfFormulas.DOMESTIC;
        boolean cleanupBelow = cleanupBelowTen(year, orgId);
        PerfWage.settle(org, lineCash, lineProfit, lineExcess, region, yearRule(year), cleanupBelow);
        peopleService.applyQuotas(org, cleanupBelow);
        BigDecimal approved = BigDecimal.ZERO;
        for (FsPerfAward award : listAwards(year, orgId)) {
            if ("APPROVED".equals(award.getStatus())) {
                approved = approved.add(nz(award.getApprovedAmt()));
            }
        }
        PerfWage.payable(org, approved);
        orgMapper.updateById(org);
    }

    private List<FsPerfAward> listAwards(int year, long orgId) {
        return awardMapper.selectList(new LambdaQueryWrapper<FsPerfAward>()
                .eq(FsPerfAward::getPeriodYear, year)
                .eq(FsPerfAward::getOrgId, orgId)
                .orderByAsc(FsPerfAward::getId));
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    @Data
    public static class LineForm {
        private String projectId;
        private Integer bizYear;
        private String sectionCode;
        private String projectName;
        private String projectNo;
        private String partyA;
        private String regionCode;
        private Integer ageYears;
        private BigDecimal baseAmt;
        private BigDecimal outputAddback;
        private BigDecimal collectionAmt;
        private BigDecimal profitRate;
        private Integer manualOverride;
        private BigDecimal outputAmt;
        private BigDecimal settledAmt;
        private BigDecimal vatAmt;
        private BigDecimal arAmt;
        private BigDecimal unsettledAmt;
        private BigDecimal costUntransferred;
        private BigDecimal cashIncome;
        private BigDecimal incomeInc;
        private BigDecimal incomeDec;
        private BigDecimal priorIncomeInc;
        private BigDecimal priorIncomeDec;
        private BigDecimal costTransferred;
        private BigDecimal costInc;
        private BigDecimal costDec;
        private BigDecimal priorCostInc;
        private BigDecimal priorCostDec;
        private BigDecimal grossMargin;
        private BigDecimal budgetMargin;
        private BigDecimal profitInc;
        private BigDecimal profitDec;
        private BigDecimal priorProfitInc;
        private BigDecimal priorProfitDec;
        private BigDecimal priorAllocProfit;
        private Integer adjustSplit;
        private BigDecimal bookProfit;
        private BigDecimal allocProfit;
        private Integer construction;
        private String remark;
        private String rowKind;
        private Integer serialNo;
        private String yearLabel;
    }

    @Data
    public static class AdjustForm {
        private String categoryCode;
        private String direction;
        private String projectId;
        private Integer bizYear;
        private BigDecimal amount;
        private String remark;
        private Integer preset;
    }

    @Data
    public static class AnnexForm {
        private String projectId;
        private String lineName;
        private String counterparty;
        private BigDecimal n1;
        private BigDecimal n2;
        private BigDecimal n3;
        private BigDecimal n4;
        private String remark;
    }

    @Data
    public static class OrgForm {
        private BigDecimal cashIncome;
        private BigDecimal netCash;
        private BigDecimal arOpening;
        private BigDecimal arEnding;
        private BigDecimal arIncrease;
        private BigDecimal headcount;
        private BigDecimal headcountOperator;
        private BigDecimal headcountEmployee;
        private BigDecimal scaleFactor;
    }

    private record CleanupRead(boolean found, PerfCleanupMath.Totals totals) {
    }

    @Data
    public static class YearParamForm {
        private int year;
        private BigDecimal cashflowSlope;
        private BigDecimal cashflowCap;
        private BigDecimal cashflowOverDeduct;
        private BigDecimal instituteRatio;
        private String note;
    }

    @Data
    public static class RollupRowForm {
        private int year;
        private Long orgId;
        private String orgName;
        private String note;
        private Map<String, Object> fields;
    }

    @Data
    public static class AwardForm {
        private Long id;
        private int year;
        private long orgId;
        private String awardCode;
        private BigDecimal declaredAmt;
        private BigDecimal approvedAmt;
        private String status;
        private String remark;
    }
}
