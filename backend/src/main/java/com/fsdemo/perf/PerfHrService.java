package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PerfHrService {

    static final String COMMITTED = "COMMITTED";

    private final FsPerfHrBatchMapper batchMapper;
    private final FsPerfHrBatchItemMapper itemMapper;
    private final FsPerfOrgMapper orgMapper;
    private final SysDeptMapper deptMapper;
    private final PerfService perfService;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;

    public PerfHrService(
            FsPerfHrBatchMapper batchMapper,
            FsPerfHrBatchItemMapper itemMapper,
            FsPerfOrgMapper orgMapper,
            SysDeptMapper deptMapper,
            PerfService perfService,
            OperLogService operLogService,
            ObjectMapper objectMapper
    ) {
        this.batchMapper = batchMapper;
        this.itemMapper = itemMapper;
        this.orgMapper = orgMapper;
        this.deptMapper = deptMapper;
        this.perfService = perfService;
        this.operLogService = operLogService;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> preview(LoginUser user, int year, String fileName, byte[] bytes) {
        requireFull(user);
        String safeName = safeFileName(fileName);
        requireExcel(safeName);
        List<SysDept> orgs = fillable();
        PerfHrParser.WorkbookDraft draft = PerfHrParser.parse(bytes, safeName, orgs);
        String sha = sha256(bytes);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("fileName", safeName);
        view.put("fileSha256", sha);
        view.put("detectedYear", draft.detectedYear());
        view.put("duplicate", duplicate(year, sha));
        view.put("locked", perfService.yearLocked(year));
        view.put("warnings", mergeWarnings(draft, year));
        view.put("sheets", sheetsOf(draft));
        view.put("orgOptions", options(orgs));
        return view;
    }

    @Transactional
    public Map<String, Object> commit(LoginUser user, String fileName, byte[] bytes, String confirmJson) {
        requireFull(user);
        String safeName = safeFileName(fileName);
        requireExcel(safeName);
        Confirm confirm = readConfirm(confirmJson);
        perfService.assertYearOpen(confirm.year());
        List<SysDept> orgs = fillable();
        PerfHrParser.WorkbookDraft draft = PerfHrParser.parse(bytes, safeName, orgs);
        if (draft.detectedYear() != null && draft.detectedYear() != confirm.year()) {
            throw new IllegalArgumentException("文件年份与所选年度不一致");
        }
        if (draft.warnings().contains("文件里出现了多个年度")) {
            throw new IllegalArgumentException("文件里出现了多个年度");
        }
        String sha = sha256(bytes);
        if (duplicate(confirm.year(), sha)) {
            throw new IllegalArgumentException("该文件已在该年度导入过");
        }
        Path stored = writeFile(sha, bytes);
        FsPerfHrBatch batch = new FsPerfHrBatch();
        batch.setPeriodYear(confirm.year());
        batch.setFileName(safeName);
        batch.setFileSha256(sha);
        batch.setStoredPath(stored.toString());
        batch.setUploadedBy(user.getUsername());
        batch.setUploadedAt(LocalDateTime.now());
        batch.setStatus(COMMITTED);
        batch.setNote(noteOf(confirm.note()));
        int matched = 0;
        int unmatched = 0;
        List<FsPerfHrBatchItem> items = new ArrayList<>();
        Map<String, Long> chosen = confirm.rows();
        for (PerfHrParser.SheetDraft sheet : draft.sheets()) {
            Long orgId = chosen.get(sheet.sheetName());
            SysDept dept = orgId == null ? null : findFillable(orgs, orgId);
            boolean apply = dept != null && (PerfHrParser.SPLIT.equals(sheet.kind()) || PerfHrParser.SINGLE.equals(sheet.kind()));
            if (apply) {
                applySheet(confirm.year(), dept.getDeptId(), sheet);
                matched++;
            } else {
                unmatched++;
            }
            FsPerfHrBatchItem item = new FsPerfHrBatchItem();
            item.setOrgId(apply ? dept.getDeptId() : null);
            item.setOrgName(trimName(apply ? dept.getDeptName() : sheet.normalizedName()));
            item.setSheetName(trimName(sheet.sheetName()));
            item.setOperatorCount(sheet.operatorCount());
            item.setEmployeeCount(sheet.employeeCount());
            item.setHeadcountTotal(sheet.total());
            item.setSourceKind(sheet.kind());
            item.setMatchStatus(apply ? "MATCHED" : "UNMATCHED");
            items.add(item);
        }
        batch.setMatchedCount(matched);
        batch.setUnmatchedCount(unmatched);
        batchMapper.insert(batch);
        for (FsPerfHrBatchItem item : items) {
            item.setBatchId(batch.getId());
            itemMapper.insert(item);
        }
        operLogService.record(user, "IMPORT", "考核人数", confirm.year(), null, null, "人力表导入人数");
        return detail(user, batch.getId());
    }

    public List<Map<String, Object>> batches(LoginUser user, int year) {
        requireFull(user);
        List<FsPerfHrBatch> rows = batchMapper.selectList(new LambdaQueryWrapper<FsPerfHrBatch>()
                .eq(FsPerfHrBatch::getPeriodYear, year)
                .orderByDesc(FsPerfHrBatch::getId)
                .last("LIMIT 50"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (FsPerfHrBatch row : rows) {
            out.add(summary(row));
        }
        return out;
    }

    public Map<String, Object> detail(LoginUser user, long id) {
        requireFull(user);
        FsPerfHrBatch batch = requireBatch(id);
        Map<String, Object> view = summary(batch);
        List<FsPerfHrBatchItem> items = itemMapper.selectList(new LambdaQueryWrapper<FsPerfHrBatchItem>()
                .eq(FsPerfHrBatchItem::getBatchId, id)
                .orderByAsc(FsPerfHrBatchItem::getId));
        view.put("items", items);
        return view;
    }

    public FsPerfHrBatch requireBatch(long id) {
        FsPerfHrBatch batch = batchMapper.selectById(id);
        if (batch == null) {
            throw new IllegalArgumentException("导入批次不存在");
        }
        return batch;
    }

    public Path storedFile(FsPerfHrBatch batch) {
        Path root = root();
        Path file = root.resolve(batch.getFileSha256() + ".bin").normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("原附件不在档");
        }
        return file;
    }

    private void applySheet(int year, long orgId, PerfHrParser.SheetDraft sheet) {
        FsPerfOrg org = perfService.ensurePerfOrg(year, orgId);
        if (PerfHrParser.SPLIT.equals(sheet.kind())) {
            org.setHeadcountOperator(sheet.operatorCount());
            org.setHeadcountEmployee(sheet.employeeCount());
            org.setHeadcountSource(FsPerfOrg.HEADCOUNT_HR);
        } else {
            org.setHeadcount(sheet.total());
            org.setHeadcountOperator(null);
            org.setHeadcountEmployee(null);
            org.setHeadcountSource(FsPerfOrg.HEADCOUNT_MANUAL);
        }
        orgMapper.updateById(org);
        perfService.resettle(year, orgId);
    }

    private List<String> mergeWarnings(PerfHrParser.WorkbookDraft draft, int year) {
        List<String> warnings = new ArrayList<>(draft.warnings());
        if (draft.detectedYear() != null && draft.detectedYear() != year) {
            warnings.add("文件年份与所选年度不一致");
        }
        return warnings;
    }

    private List<Map<String, Object>> sheetsOf(PerfHrParser.WorkbookDraft draft) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PerfHrParser.SheetDraft sheet : draft.sheets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sheetName", sheet.sheetName());
            row.put("normalizedName", sheet.normalizedName());
            row.put("orgId", sheet.orgId());
            row.put("orgName", sheet.orgName());
            row.put("operatorCount", sheet.operatorCount());
            row.put("employeeCount", sheet.employeeCount());
            row.put("total", sheet.total());
            row.put("kind", sheet.kind());
            row.put("matched", sheet.matched());
            row.put("warnings", sheet.warnings());
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> options(List<SysDept> orgs) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysDept org : orgs) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("orgId", org.getDeptId());
            row.put("orgName", org.getDeptName());
            rows.add(row);
        }
        return rows;
    }

    private Map<String, Object> summary(FsPerfHrBatch row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getId());
        view.put("year", row.getPeriodYear());
        view.put("fileName", row.getFileName());
        view.put("fileSha256", row.getFileSha256());
        view.put("uploadedBy", row.getUploadedBy());
        view.put("uploadedAt", row.getUploadedAt());
        view.put("matchedCount", row.getMatchedCount());
        view.put("unmatchedCount", row.getUnmatchedCount());
        view.put("status", row.getStatus());
        view.put("note", row.getNote());
        return view;
    }

    private boolean duplicate(int year, String sha) {
        Long count = batchMapper.selectCount(new LambdaQueryWrapper<FsPerfHrBatch>()
                .eq(FsPerfHrBatch::getPeriodYear, year)
                .eq(FsPerfHrBatch::getFileSha256, sha)
                .eq(FsPerfHrBatch::getStatus, COMMITTED));
        return count != null && count > 0;
    }

    private List<SysDept> fillable() {
        return deptMapper.selectList(new LambdaQueryWrapper<SysDept>().eq(SysDept::getFillable, 1));
    }

    private static SysDept findFillable(List<SysDept> orgs, long orgId) {
        for (SysDept org : orgs) {
            if (org.getDeptId() != null && org.getDeptId() == orgId) {
                return org;
            }
        }
        return null;
    }

    private Confirm readConfirm(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("请确认导入年度和单位");
        }
        try {
            ConfirmBody body = objectMapper.readValue(json, ConfirmBody.class);
            Map<String, Long> rows = new LinkedHashMap<>();
            if (body.rows != null) {
                for (ConfirmRow row : body.rows) {
                    if (row != null && row.sheetName != null && !row.sheetName.isBlank() && row.orgId != null) {
                        rows.put(row.sheetName, row.orgId);
                    }
                }
            }
            return new Confirm(body.year, body.note, rows);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("确认内容无法读取");
        }
    }

    private Path writeFile(String sha, byte[] bytes) {
        try {
            Path root = root();
            Files.createDirectories(root);
            Path file = root.resolve(sha + ".bin").normalize();
            if (!file.startsWith(root)) {
                throw new IllegalArgumentException("无法存档附件");
            }
            if (!Files.exists(file)) {
                Files.write(file, bytes);
            }
            return file;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法存档附件");
        }
    }

    private static Path root() {
        return Path.of("data", "perf-hr").toAbsolutePath().normalize();
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception ex) {
            throw new IllegalStateException("无法计算文件指纹");
        }
    }

    private static void requireFull(LoginUser user) {
        if (user == null || !user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可导入人力人数");
        }
    }

    private static void requireExcel(String fileName) {
        String lower = fileName.toLowerCase();
        if (!lower.endsWith(".xls") && !lower.endsWith(".xlsx")) {
            throw new IllegalArgumentException("只接受 xls 或 xlsx");
        }
    }

    private static String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("请上传 xls 或 xlsx");
        }
        String name = Path.of(fileName).getFileName().toString().trim();
        if (name.length() > 200) {
            name = name.substring(name.length() - 200);
        }
        return name;
    }

    private static String trimName(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
    }

    private static String noteOf(String note) {
        if (note == null || note.isBlank()) {
            return "";
        }
        String trimmed = note.trim();
        if (trimmed.length() > 200) {
            throw new IllegalArgumentException("备注不能超过 200 字");
        }
        return trimmed;
    }

    private record Confirm(int year, String note, Map<String, Long> rows) {
    }

    private static final class ConfirmBody {
        public int year;
        public String note;
        public List<ConfirmRow> rows;
    }

    private static final class ConfirmRow {
        public String sheetName;
        public Long orgId;
    }
}
