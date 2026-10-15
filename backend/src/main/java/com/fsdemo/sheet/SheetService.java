package com.fsdemo.sheet;

import com.fsdemo.common.ConflictException;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.common.TextEncodingRepair;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.period.PeriodStatusService;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import com.fsdemo.trail.TrailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class SheetService {

    public static final String KIND_DETAIL = "DETAIL";
    public static final String KIND_SUMMARY = "SUMMARY";
    public static final String KIND_PROJECT = "PROJECT";
    public static final long SUMMARY_ORG_ID = 1L;
    public static final int PROJECT_YEAR = 0;
    public static final int PROJECT_MONTH = 0;

    private static final Pattern EXTRA_KEY = Pattern.compile("^extra_[a-zA-Z0-9]{1,32}$");
    private static final int MAX_EXTRA_COLUMNS = 12;

    private final FsSheetMapper sheetMapper;
    private final FsMeasureLineMapper measureLineMapper;
    private final SysDeptMapper orgMapper;
    private final TrailService trailService;
    private final PeriodStatusService periodStatusService;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> getSheet(LoginUser user, int year, int month, Long orgId, String kind) {
        int[] period = periodOf(kind, year, month);
        assertCanRead(user, orgId, kind);
        FsSheet sheet = find(period[0], period[1], orgId, kind);
        if (sheet == null) {
            boolean monthly = !KIND_PROJECT.equals(kind) && period[0] > 0;
            if (monthly && !periodStatusService.isEditable(period[0], period[1], orgId)) {
                sheet = new FsSheet();
                sheet.setPeriodYear(period[0]);
                sheet.setPeriodMonth(period[1]);
                sheet.setOrgId(orgId);
                sheet.setKind(kind);
                sheet.setDataJson(writeJson(payload(List.of(), List.of())));
            } else {
                sheet = createEmpty(period[0], period[1], orgId, kind, user);
            }
        }
        if (KIND_PROJECT.equals(kind) || KIND_DETAIL.equals(kind)) {
            sheet = stripSampleRows(sheet);
            ensureProjectNumbers(orgId);
            if (KIND_PROJECT.equals(kind)) {
                FsSheet numbered = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
                if (numbered != null) {
                    sheet = numbered;
                }
            }
        }
        if (KIND_DETAIL.equals(kind)) {
            ensureProjectCatalog(orgId, user);
            FsSheet stored = find(period[0], period[1], orgId, kind);
            if (stored != null) {
                sheet = stored;
            }
            if (sheet != null) {
                List<Map<String, Object>> linked = overlayOnly(orgId, withoutSampleRows(readRows(sheet)));
                sheet.setDataJson(writeJson(payload(linked, readExtraColumns(sheet))));
            }
        }
        return toView(sheet);
    }

    @Transactional
    public Map<String, Object> saveSheet(
            LoginUser user,
            int year,
            int month,
            Long orgId,
            String kind,
            List<Map<String, Object>> rows,
            List<Map<String, Object>> extraColumns
    ) {
        int[] period = periodOf(kind, year, month);
        return persist(user, period[0], period[1], orgId, kind, rows, extraColumns, "SAVE");
    }

    @Transactional
    public Map<String, Object> calculate(
            LoginUser user,
            int year,
            int month,
            Long orgId,
            String kind,
            List<Map<String, Object>> incomingRows,
            List<Map<String, Object>> incomingExtra
    ) {
        int[] period = periodOf(kind, year, month);
        year = period[0];
        month = period[1];
        assertCanWrite(user, orgId, kind);
        FsSheet existing = find(year, month, orgId, kind);
        List<Map<String, Object>> extraColumns = sanitizeExtraColumns(
                incomingExtra != null ? incomingExtra : readExtraColumns(existing));
        List<Map<String, Object>> rows;
        if (KIND_SUMMARY.equals(kind)) {
            List<Map<String, Object>> source = firstNonEmpty(incomingRows, readRows(existing));
            if (hasSummaryUnits(source)) {
                rows = recalculateSummaryRows(source);
            } else {
                rows = rebuildSummary(year, month, extraColumns, source);
            }
        } else {
            rows = calculateRows(kind, incomingRows == null ? List.of() : incomingRows, extraColumns);
        }
        return persist(user, year, month, orgId, kind, rows, extraColumns, "CALC");
    }

    @Transactional
    public int openNewMonth(LoginUser user, int year, int month) {
        if (!user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可开新月");
        }
        int[] prev = previousPeriod(year, month);
        List<FsSheet> sources = sheetMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FsSheet>()
                        .eq(FsSheet::getPeriodYear, prev[0])
                        .eq(FsSheet::getPeriodMonth, prev[1]));
        int copied = 0;
        for (FsSheet src : sources) {
            FsSheet exists = find(year, month, src.getOrgId(), src.getKind());
            if (exists != null || KIND_PROJECT.equals(src.getKind())) {
                continue;
            }
            if (!periodStatusService.isEditable(year, month, src.getOrgId())) {
                continue;
            }
            FsSheet copy = new FsSheet();
            copy.setPeriodYear(year);
            copy.setPeriodMonth(month);
            copy.setOrgId(src.getOrgId());
            copy.setKind(src.getKind());
            copy.setDataJson(src.getDataJson());
            copy.setUpdatedBy(user.getUsername());
            copy.setUpdatedAt(LocalDateTime.now());
            sheetMapper.insert(copy);
            syncMeasureLines(year, month, src.getOrgId(), src.getKind(), readRows(copy));
            copied++;
        }
        trailService.record(user, "NEW_MONTH", year, month, SUMMARY_ORG_ID, "开新月", "copied=" + copied, "SUCCESS");
        return copied;
    }

    @Transactional
    public Map<String, Object> importPrevMonth(LoginUser user, int year, int month, Long orgId, String kind) {
        if (KIND_PROJECT.equals(kind)) {
            throw new IllegalArgumentException("项目信息台账不按月导入，请直接在项目信息子表中改");
        }
        assertCanWrite(user, orgId, kind);
        assertPeriodWritable(year, month, orgId, kind);
        int[] prev = previousPeriod(year, month);
        FsSheet src = find(prev[0], prev[1], orgId, kind);
        if (src == null) {
            throw new IllegalArgumentException("上月没有可导入的表");
        }
        FsSheet dest = find(year, month, orgId, kind);
        if (dest == null) {
            dest = new FsSheet();
            dest.setPeriodYear(year);
            dest.setPeriodMonth(month);
            dest.setOrgId(orgId);
            dest.setKind(kind);
        }
        dest.setDataJson(src.getDataJson());
        dest.setUpdatedBy(user.getUsername());
        dest.setUpdatedAt(LocalDateTime.now());
        if (dest.getId() == null) {
            sheetMapper.insert(dest);
        } else {
            sheetMapper.updateById(dest);
        }
        syncMeasureLines(year, month, orgId, kind, readRows(dest));
        trailService.record(user, "IMPORT_PREV", year, month, orgId, targetLabel(kind, orgId), "importedFrom=" + prev[0] + "-" + prev[1], "SUCCESS");
        return toView(dest);
    }

    @Transactional
    public Map<String, Object> importXlsx(LoginUser user, int year, int month, Long orgId, java.io.InputStream in) {
        assertCanWrite(user, orgId, KIND_DETAIL);
        List<Map<String, Object>> rows;
        try {
            rows = XlsxDetailParser.parse(in);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法读取 xlsx，请使用系统模板");
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("导入表没有明细行");
        }
        return persist(user, year, month, orgId, KIND_DETAIL, rows, List.of(), "IMPORT_XLSX");
    }

    public List<Map<String, Object>> listArchives(LoginUser user) {
        List<FsSheet> sheets = sheetMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FsSheet>()
                        .eq(FsSheet::getKind, KIND_DETAIL)
                        .gt(FsSheet::getPeriodYear, 0)
                        .orderByDesc(FsSheet::getPeriodYear)
                        .orderByDesc(FsSheet::getPeriodMonth));
        Map<String, Map<String, Object>> byPeriod = new LinkedHashMap<>();
        for (FsSheet sheet : sheets) {
            if (!user.isFullAccess() && !user.getOrgId().equals(sheet.getOrgId())) {
                continue;
            }
            String key = sheet.getPeriodYear() + "-" + String.format("%02d", sheet.getPeriodMonth());
            Map<String, Object> item = byPeriod.get(key);
            if (item == null) {
                item = new LinkedHashMap<>();
                item.put("year", sheet.getPeriodYear());
                item.put("month", sheet.getPeriodMonth());
                item.put("orgCount", 0);
                item.put("rowCount", 0);
                item.put("updatedAt", sheet.getUpdatedAt());
                byPeriod.put(key, item);
            }
            item.put("orgCount", ((Number) item.get("orgCount")).intValue() + 1);
            item.put("rowCount", ((Number) item.get("rowCount")).intValue() + countDataRows(readRows(sheet)));
            if (sheet.getUpdatedAt() != null) {
                Object prev = item.get("updatedAt");
                if (prev == null || sheet.getUpdatedAt().isAfter((LocalDateTime) prev)) {
                    item.put("updatedAt", sheet.getUpdatedAt());
                }
            }
        }
        return new ArrayList<>(byPeriod.values());
    }

    public Map<String, Object> previewArchive(LoginUser user, int year, int month, java.io.InputStream in, String filename) {
        assertPeriod(year, month);
        List<XlsxDetailParser.ParsedSheet> parsed = readWorkbook(in);
        List<SysDept> fillable = fillableOrgs();
        SysDept fileOrg = fileOrg(filename, fillable);
        XlsxDetailParser.ParsedSheet primary = primaryAssessment(parsed, fillable);
        List<Map<String, Object>> sheets = new ArrayList<>();
        int matched = 0;
        int matchedRows = 0;
        for (XlsxDetailParser.ParsedSheet sheet : parsed) {
            Map<String, Object> item = describeArchiveSheet(user, year, month, fillable, sheet, fileOrg, primary);
            sheets.add(item);
            if ("MATCHED".equals(item.get("status"))) {
                matched++;
                matchedRows += ((Number) item.get("rowCount")).intValue();
            }
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("month", month);
        view.put("matchedCount", matched);
        view.put("matchedRows", matchedRows);
        view.put("sheets", sheets);
        return view;
    }

    @Transactional
    public Map<String, Object> importArchive(LoginUser user, int year, int month, java.io.InputStream in, String filename) {
        assertPeriod(year, month);
        List<XlsxDetailParser.ParsedSheet> parsed = readWorkbook(in);
        List<SysDept> fillable = fillableOrgs();
        SysDept fileOrg = fileOrg(filename, fillable);
        XlsxDetailParser.ParsedSheet primary = primaryAssessment(parsed, fillable);
        List<Map<String, Object>> sheets = new ArrayList<>();
        int imported = 0;
        int importedRows = 0;
        for (XlsxDetailParser.ParsedSheet sheet : parsed) {
            Map<String, Object> item = describeArchiveSheet(user, year, month, fillable, sheet, fileOrg, primary);
            if ("MATCHED".equals(item.get("status"))) {
                Long orgId = ((Number) item.get("orgId")).longValue();
                persist(user, year, month, orgId, KIND_DETAIL, sheet.rows(), null, "ARCHIVE_IMPORT");
                item.put("imported", true);
                imported++;
                importedRows += ((Number) item.get("rowCount")).intValue();
            } else {
                item.put("imported", false);
            }
            sheets.add(item);
        }
        if (imported == 0) {
            throw new IllegalArgumentException("没有可导入的明细表，请核对工作表名称与填报单位是否对应");
        }
        if (user.isFullAccess()) {
            FsSheet summary = find(year, month, SUMMARY_ORG_ID, KIND_SUMMARY);
            List<Map<String, Object>> extra = readExtraColumns(summary);
            List<Map<String, Object>> rebuilt = rebuildSummary(year, month, extra, readRows(summary));
            persist(user, year, month, SUMMARY_ORG_ID, KIND_SUMMARY, rebuilt, extra, "ARCHIVE_IMPORT");
        }
        trailService.record(
                user,
                "ARCHIVE_IMPORT",
                year,
                month,
                SUMMARY_ORG_ID,
                "历史归档",
                "imported=" + imported + " rows=" + importedRows,
                "SUCCESS");
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("month", month);
        view.put("importedCount", imported);
        view.put("importedRows", importedRows);
        view.put("sheets", sheets);
        return view;
    }

    private List<XlsxDetailParser.ParsedSheet> readWorkbook(java.io.InputStream in) {
        try {
            return XlsxDetailParser.parseWorkbook(in);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法读取 xlsx，请使用系统模板或测算表明细表");
        }
    }

    private static SysDept fileOrg(String filename, List<SysDept> fillable) {
        String stem = filename == null ? "" : filename;
        int slash = Math.max(stem.lastIndexOf('/'), stem.lastIndexOf('\\'));
        if (slash >= 0) {
            stem = stem.substring(slash + 1);
        }
        int dot = stem.lastIndexOf('.');
        if (dot > 0) {
            stem = stem.substring(0, dot);
        }
        String normalized = XlsxOrgNameNormalizer.normalize(stem);
        return XlsxOrgMatcher.match(normalized, normalized, fillable);
    }

    private static XlsxDetailParser.ParsedSheet primaryAssessment(
            List<XlsxDetailParser.ParsedSheet> parsed,
            List<SysDept> fillable
    ) {
        XlsxDetailParser.ParsedSheet best = null;
        for (XlsxDetailParser.ParsedSheet sheet : parsed) {
            if (sheet.skipped() || sheet.rows() == null || sheet.rows().isEmpty()) {
                continue;
            }
            if (XlsxOrgMatcher.match(sheet.sheetName(), sheet.resolvedName(), fillable) != null) {
                continue;
            }
            if (!XlsxDetailParser.isPrimaryAssessmentSheet(sheet.sheetName())) {
                continue;
            }
            if (best == null || sheet.rows().size() > best.rows().size()) {
                best = sheet;
            }
        }
        return best;
    }

    private Map<String, Object> describeArchiveSheet(
            LoginUser user,
            int year,
            int month,
            List<SysDept> fillable,
            XlsxDetailParser.ParsedSheet sheet,
            SysDept fileOrg,
            XlsxDetailParser.ParsedSheet primary
    ) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("sheetName", sheet.sheetName());
        item.put("resolvedName", sheet.resolvedName());
        item.put("rowCount", sheet.rows() == null ? 0 : sheet.rows().size());
        item.put("orgId", null);
        item.put("orgName", null);
        item.put("overwrite", false);
        if (sheet.skipped()) {
            item.put("status", "SKIPPED");
            item.put("reason", sheet.skipReason());
            return item;
        }
        SysDept org = XlsxOrgMatcher.match(sheet.sheetName(), sheet.resolvedName(), fillable);
        if (org == null && fileOrg != null && sheet == primary) {
            org = fileOrg;
        }
        if (org == null && fileOrg != null && primary != null) {
            item.put("status", "SKIPPED");
            item.put("reason", "附表未导入，已采用该单位考核表");
            return item;
        }
        if (org == null) {
            item.put("status", "UNMATCHED");
            item.put("reason", "未匹配到填报单位");
            return item;
        }
        item.put("orgId", org.getDeptId());
        item.put("orgName", org.getDeptName());
        if (!user.isFullAccess() && !user.getOrgId().equals(org.getDeptId())) {
            item.put("status", "FORBIDDEN");
            item.put("reason", "出纳仅可归档本公司明细");
            return item;
        }
        FsSheet existing = find(year, month, org.getDeptId(), KIND_DETAIL);
        item.put("overwrite", existing != null && countDataRows(readRows(existing)) > 0);
        if (sheet.rows() == null || sheet.rows().isEmpty()) {
            item.put("status", "SKIPPED");
            item.put("reason", "该工作表没有明细行");
            return item;
        }
        item.put("status", "MATCHED");
        item.put("reason", null);
        return item;
    }

    private List<SysDept> fillableOrgs() {
        return orgMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                        .eq(SysDept::getFillable, 1)
                        .orderByAsc(SysDept::getOrderNum));
    }

    private void assertPeriod(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("请选择有效账期");
        }
    }

    @Transactional
    public Map<String, Object> pullProjects(LoginUser user, int year, int month, Long orgId) {
        assertCanWrite(user, orgId, KIND_DETAIL);
        FsSheet catalog = ensureProjectCatalog(orgId, user);
        List<Map<String, Object>> projects = projectRows(catalog);
        FsSheet detail = find(year, month, orgId, KIND_DETAIL);
        List<Map<String, Object>> existing = detail == null ? List.of() : readRows(detail);
        List<Map<String, Object>> extra = detail == null ? List.of() : readExtraColumns(detail);
        List<Map<String, Object>> built = detailFromProjects(projects, existing);
        trailService.record(user, "PULL_PROJECTS", year, month, orgId, targetLabel(KIND_DETAIL, orgId), "projects=" + projects.size(), "SUCCESS");
        return persist(user, year, month, orgId, KIND_DETAIL, built, extra, "SAVE");
    }

    public List<Map<String, Object>> listProjectRows(LoginUser user, Long orgId) {
        assertCanRead(user, orgId, KIND_PROJECT);
        return projectRows(ensureProjectCatalog(orgId, user));
    }

    public List<Map<String, Object>> overview(LoginUser user, int year, int month) {
        List<SysDept> orgs = orgMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                        .eq(SysDept::getFillable, 1)
                        .orderByAsc(SysDept::getOrderNum));
        Map<Long, Map<String, Object>> periods = periodStatusService.describeMonth(year, month);
        List<Map<String, Object>> list = new ArrayList<>();
        for (SysDept org : orgs) {
            if (!user.isFullAccess() && !org.getDeptId().equals(user.getOrgId())) {
                continue;
            }
            FsSheet sheet = find(year, month, org.getDeptId(), KIND_DETAIL);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("orgId", org.getDeptId());
            item.put("orgName", org.getDeptName());
            item.put("region", org.getRegion());
            item.put("branch", org.getBranch());
            item.put("exists", sheet != null);
            item.put("updatedAt", sheet == null ? null : sheet.getUpdatedAt());
            item.put("rowCount", sheet == null ? 0 : countDataRows(readRows(sheet)));
            Map<String, Object> period = periods.get(org.getDeptId());
            if (period == null) {
                period = periodStatusService.describe(year, month, org.getDeptId());
            }
            item.put("periodStatus", period.get("status"));
            item.put("periodHint", period.get("hint"));
            list.add(item);
        }
        return list;
    }

    private Map<String, Object> persist(
            LoginUser user,
            int year,
            int month,
            Long orgId,
            String kind,
            List<Map<String, Object>> rows,
            List<Map<String, Object>> extraColumns,
            String action
    ) {
        assertCanWrite(user, orgId, kind);
        assertPeriodWritable(year, month, orgId, kind);
        FsSheet current = find(year, month, orgId, kind);
        List<Map<String, Object>> cleanExtra = extraColumns == null
                ? readExtraColumns(current)
                : sanitizeExtraColumns(extraColumns);
        List<Map<String, Object>> incoming = rows == null ? List.of() : rows;
        if (KIND_DETAIL.equals(kind)) {
            incoming = overlayOnly(orgId, incoming);
        }
        List<Map<String, Object>> calculated = calculateRows(kind, incoming, cleanExtra);
        if (KIND_PROJECT.equals(kind)) {
            ProjectNumbers.fill(calculated, firstDetailYears(orgId), ProjectNumbers.clockYear());
        }
        if (KIND_DETAIL.equals(kind)) {
            if (!"ARCHIVE_IMPORT".equals(action)) {
                upsertProjectsFromDetail(orgId, user, calculated, year);
            }
            for (Map<String, Object> row : calculated) {
                if (MeasureFormulas.isDataRow(row) && !"TOTAL".equals(row.get("kind")) && blankText(row.get("projectId"))) {
                    row.put("projectId", row.get("id"));
                }
            }
            assertUniqueDetailProjects(calculated);
        }
        FsSheet sheet = current;
        if (sheet == null) {
            sheet = new FsSheet();
            sheet.setPeriodYear(year);
            sheet.setPeriodMonth(month);
            sheet.setOrgId(orgId);
            sheet.setKind(kind);
        }
        List<String> diffs = SheetDiff.describe(readRows(current), calculated);
        sheet.setDataJson(writeJson(payload(calculated, cleanExtra)));
        sheet.setUpdatedBy(user.getUsername());
        sheet.setUpdatedAt(LocalDateTime.now());
        if (sheet.getId() == null) {
            sheetMapper.insert(sheet);
        } else {
            sheetMapper.updateById(sheet);
        }
        syncMeasureLines(year, month, orgId, kind, calculated);
        String detail = "rows=" + calculated.size() + " extraCols=" + cleanExtra.size();
        if (!diffs.isEmpty()) {
            detail = detail + " changed=" + String.join(",", diffs);
        }
        trailService.record(user, action, year, month, orgId, targetLabel(kind, orgId), detail, "SUCCESS");
        if (!KIND_PROJECT.equals(kind)) {
            operLogService.record(user, operAction(action), targetLabel(kind, orgId), year, month, orgId, operSummary(action, kind));
        }
        if (KIND_SUMMARY.equals(kind) && "SAVE".equals(action) && !diffs.isEmpty()) {
            trailService.record(user, "ADJUST", year, month, orgId, "汇总调差", String.join(",", diffs), "SUCCESS");
        }
        return toView(sheet);
    }

    private List<Map<String, Object>> calculateRows(String kind, List<Map<String, Object>> rows, List<Map<String, Object>> extraColumns) {
        List<String> extraKeys = extraNumberKeys(extraColumns);
        if (KIND_PROJECT.equals(kind)) {
            List<Map<String, Object>> out = new ArrayList<>();
            int seq = 1;
            for (Map<String, Object> row : rows) {
                if ("TOTAL".equals(row.get("kind"))) {
                    continue;
                }
                Map<String, Object> copy = new LinkedHashMap<>(row);
                if (copy.get("id") == null) {
                    copy.put("id", UUID.randomUUID().toString());
                }
                if (MeasureFormulas.isDataRow(copy) || copy.get("kind") == null) {
                    copy = MeasureFormulas.applyProjectRow(copy);
                    copy.put("kind", "DATA");
                    copy.put("seq", seq++);
                }
                out.add(copy);
            }
            return out;
        }
        if (KIND_SUMMARY.equals(kind)) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                if ("UNIT".equals(String.valueOf(row.get("kind")))) {
                    Map<String, Object> calc = MeasureFormulas.applyRow(row);
                    calc.put("kind", "UNIT");
                    out.add(calc);
                } else {
                    out.add(row);
                }
            }
            return out;
        }
        List<Map<String, Object>> data = new ArrayList<>();
        List<Map<String, Object>> extras = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            if (MeasureFormulas.isDataRow(row) && !"TOTAL".equals(row.get("kind"))) {
                Map<String, Object> calc = MeasureFormulas.applyRow(row);
                calc.put("kind", "DATA");
                if (calc.get("id") == null) {
                    calc.put("id", UUID.randomUUID().toString());
                }
                data.add(calc);
            } else if (!"TOTAL".equals(row.get("kind"))) {
                extras.add(row);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>(data);
        out.addAll(extras);
        Map<String, Object> total = MeasureFormulas.sumRows(data);
        MeasureFormulas.addExtraSums(total, data, extraKeys);
        total.put("kind", "TOTAL");
        total.put("id", "total");
        total.put("partyA", "合计");
        out.add(total);
        return out;
    }

    private static boolean hasSummaryUnits(List<Map<String, Object>> rows) {
        if (rows == null) {
            return false;
        }
        for (Map<String, Object> row : rows) {
            Object name = row.get("partyA");
            if (name != null && !String.valueOf(name).isBlank()) {
                return true;
            }
        }
        return false;
    }

    /** 汇总已有各单位行时，只按口诀重算本行，不用明细覆盖已导入的总表。 */
    private static List<Map<String, Object>> recalculateSummaryRows(List<Map<String, Object>> source) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : source) {
            Map<String, Object> calculated = MeasureFormulas.applyRow(row);
            calculated.put("partyA", row.get("partyA"));
            calculated.put("kind", row.get("kind"));
            calculated.put("id", row.get("id"));
            calculated.put("orgId", row.get("orgId"));
            calculated.put("seq", row.get("seq"));
            calculated.put("settleStatus", row.get("settleStatus"));
            out.add(calculated);
        }
        return out;
    }

    private List<Map<String, Object>> rebuildSummary(int year, int month) {
        return rebuildSummary(year, month, List.of(), List.of());
    }

    private List<Map<String, Object>> rebuildSummary(
            int year,
            int month,
            List<Map<String, Object>> extraColumns,
            List<Map<String, Object>> previous
    ) {
        List<SysDept> orgs = orgMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDept>()
                        .eq(SysDept::getFillable, 1));
        orgs.sort((a, b) -> {
            int r = Integer.compare(regionOrder(a.getRegion()), regionOrder(b.getRegion()));
            if (r != 0) {
                return r;
            }
            return Integer.compare(a.getOrderNum() == null ? 0 : a.getOrderNum(), b.getOrderNum() == null ? 0 : b.getOrderNum());
        });
        List<Map<String, Object>> domestic = new ArrayList<>();
        List<Map<String, Object>> overseas = new ArrayList<>();
        List<Map<String, Object>> other = new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        int seq = 1;
        for (SysDept org : orgs) {
            Map<String, Object> unit = unitFromDetail(year, month, org);
            unit.put("kind", "UNIT");
            unit.put("seq", seq++);
            unit.put("orgId", org.getDeptId());
            unit.put("partyA", org.getDeptName());
            unit.put("id", "org-" + org.getDeptId());
            copyExtraValues(unit, previous, extraColumns);
            switch (org.getRegion()) {
                case "DOMESTIC" -> domestic.add(unit);
                case "OVERSEAS" -> overseas.add(unit);
                case "OTHER" -> other.add(unit);
                default -> other.add(unit);
            }
        }
        List<String> extraKeys = extraNumberKeys(extraColumns);
        rows.addAll(domestic);
        rows.add(subtotal("华勘院国内小计", domestic, extraKeys));
        rows.addAll(overseas);
        rows.add(subtotal("华勘院国外小计", overseas, extraKeys));
        Map<String, Object> mid = MeasureFormulas.sumRows(concat(domestic, overseas));
        MeasureFormulas.addExtraSums(mid, concat(domestic, overseas), extraKeys);
        mid.put("kind", "SUBTOTAL");
        mid.put("id", "sum-mid");
        mid.put("partyA", "合计");
        rows.add(mid);
        rows.addAll(other);
        rows.add(subtotal("总计", concat(concat(domestic, overseas), other), extraKeys));
        return rows;
    }

    private Map<String, Object> unitFromDetail(int year, int month, SysDept org) {
        FsSheet detail = find(year, month, org.getDeptId(), KIND_DETAIL);
        if (detail == null) {
            Map<String, Object> empty = MeasureFormulas.applyRow(new LinkedHashMap<>());
            empty.put("kind", "UNIT");
            return empty;
        }
        List<Map<String, Object>> data = readRows(detail).stream()
                .filter(MeasureFormulas::isDataRow)
                .filter(r -> !"TOTAL".equals(r.get("kind")))
                .toList();
        return MeasureFormulas.sumRows(data);
    }

    private Map<String, Object> subtotal(String label, List<Map<String, Object>> units, List<String> extraKeys) {
        Map<String, Object> row = MeasureFormulas.sumRows(units);
        MeasureFormulas.addExtraSums(row, units, extraKeys);
        row.put("kind", "SUBTOTAL");
        row.put("id", "st-" + label);
        row.put("partyA", label);
        return row;
    }

    private List<Map<String, Object>> concat(List<Map<String, Object>> a, List<Map<String, Object>> b) {
        List<Map<String, Object>> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    private int regionOrder(String region) {
        return switch (region) {
            case "DOMESTIC" -> 1;
            case "OVERSEAS" -> 2;
            case "OTHER" -> 3;
            default -> 9;
        };
    }

    private FsSheet createEmpty(int year, int month, Long orgId, String kind, LoginUser user) {
        List<Map<String, Object>> rows;
        if (KIND_SUMMARY.equals(kind)) {
            rows = rebuildSummary(year, month);
        } else if (KIND_PROJECT.equals(kind)) {
            rows = List.of();
        } else {
            rows = detailFromProjects(projectRows(ensureProjectCatalog(orgId, user)), List.of());
        }
        FsSheet sheet = new FsSheet();
        sheet.setPeriodYear(year);
        sheet.setPeriodMonth(month);
        sheet.setOrgId(orgId);
        sheet.setKind(kind);
        sheet.setDataJson(writeJson(payload(rows, List.of())));
        sheet.setUpdatedBy(user.getUsername());
        sheet.setUpdatedAt(LocalDateTime.now());
        sheetMapper.insert(sheet);
        syncMeasureLines(year, month, orgId, kind, rows);
        return sheet;
    }

    private FsSheet find(int year, int month, Long orgId, String kind) {
        return sheetMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FsSheet>()
                        .eq(FsSheet::getPeriodYear, year)
                        .eq(FsSheet::getPeriodMonth, month)
                        .eq(FsSheet::getOrgId, orgId)
                        .eq(FsSheet::getKind, kind));
    }

    private Map<String, Object> toView(FsSheet sheet) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", sheet.getId());
        view.put("year", sheet.getPeriodYear());
        view.put("month", sheet.getPeriodMonth());
        view.put("orgId", sheet.getOrgId());
        view.put("kind", sheet.getKind());
        view.put("updatedBy", sheet.getUpdatedBy());
        view.put("updatedAt", sheet.getUpdatedAt());
        List<Map<String, Object>> rows = readRows(sheet);
        if (KIND_DETAIL.equals(sheet.getKind())) {
            rows = overlayOnly(sheet.getOrgId(), rows);
            view.put("projects", projectOptions(sheet.getOrgId()));
        }
        if (KIND_PROJECT.equals(sheet.getKind())) {
            List<Map<String, Object>> projected = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                if (MeasureFormulas.isDataRow(row) && !"TOTAL".equals(row.get("kind"))) {
                    projected.add(MeasureFormulas.applyProjectRow(row));
                } else {
                    projected.add(row);
                }
            }
            rows = projected;
            view.put("projects", projectOptions(rows));
        }
        view.put("rows", rows);
        view.put("extraColumns", readExtraColumns(sheet));
        if (KIND_PROJECT.equals(sheet.getKind()) || sheet.getPeriodYear() == null || sheet.getPeriodYear() <= 0) {
            view.put("periodStatus", idlePeriod());
        } else {
            view.put("periodStatus", periodStatusService.describe(sheet.getPeriodYear(), sheet.getPeriodMonth(), sheet.getOrgId()));
        }
        return view;
    }

    private static Map<String, Object> idlePeriod() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("status", PeriodStatusService.DRAFT);
        view.put("returned", false);
        view.put("editable", true);
        view.put("applies", false);
        view.put("hint", "项目台账不按月锁定");
        return view;
    }

    private void assertPeriodWritable(int year, int month, Long orgId, String kind) {
        if (KIND_PROJECT.equals(kind) || year <= 0 || orgId == null) {
            return;
        }
        periodStatusService.assertEditable(year, month, orgId);
    }

    private static String operAction(String action) {
        if (action != null && action.contains("IMPORT")) {
            return "IMPORT";
        }
        return "SAVE";
    }

    private static String operSummary(String action, String kind) {
        String table = KIND_SUMMARY.equals(kind) ? "汇总" : "明细";
        if (action != null && action.contains("IMPORT")) {
            return "导入" + table;
        }
        if ("CALC".equals(action)) {
            return "计算并保存" + table;
        }
        return "保存" + table;
    }

    private List<Map<String, Object>> readRows(FsSheet sheet) {
        if (sheet == null) {
            return List.of();
        }
        return readMapList(readPayload(sheet), "rows");
    }

    private List<Map<String, Object>> readExtraColumns(FsSheet sheet) {
        if (sheet == null) {
            return List.of();
        }
        return sanitizeExtraColumns(readMapList(readPayload(sheet), "extraColumns"));
    }

    private int countDataRows(List<Map<String, Object>> rows) {
        int n = 0;
        for (Map<String, Object> row : rows) {
            if (MeasureFormulas.isDataRow(row) && !"TOTAL".equals(row.get("kind"))) {
                n++;
            }
        }
        return n;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法序列化表格");
        }
    }

    private void assertCanRead(LoginUser user, Long orgId, String kind) {
        if (user.isFullAccess()) {
            return;
        }
        if (KIND_SUMMARY.equals(kind) || !user.getOrgId().equals(orgId)) {
            throw new ForbiddenException("出纳仅可查看本公司明细或项目信息");
        }
    }

    private void assertCanWrite(LoginUser user, Long orgId, String kind) {
        if (user.isFullAccess()) {
            return;
        }
        if (KIND_SUMMARY.equals(kind) || !user.getOrgId().equals(orgId)) {
            throw new ForbiddenException("出纳仅可编辑本公司明细或项目信息");
        }
    }

    private int[] previousPeriod(int year, int month) {
        if (month <= 1) {
            return new int[]{year - 1, 12};
        }
        return new int[]{year, month - 1};
    }

    private Map<String, Object> payload(List<Map<String, Object>> rows, List<Map<String, Object>> extraColumns) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("rows", rows);
        body.put("extraColumns", extraColumns);
        return body;
    }

    private Map<String, Object> readPayload(FsSheet sheet) {
        try {
            Map<String, Object> payload = objectMapper.readValue(sheet.getDataJson(), new TypeReference<>() {
            });
            return TextEncodingRepair.repairMap(payload);
        } catch (Exception ex) {
            throw new IllegalArgumentException("表格数据损坏");
        }
    }

    private List<Map<String, Object>> readMapList(Map<String, Object> payload, String key) {
        Object raw = payload.get(key);
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> mapped = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> row = new LinkedHashMap<>();
                map.forEach((k, v) -> row.put(String.valueOf(k), v));
                mapped.add(row);
            }
        }
        return mapped;
    }

    private List<Map<String, Object>> sanitizeExtraColumns(List<Map<String, Object>> incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> col : incoming) {
            if (out.size() >= MAX_EXTRA_COLUMNS) {
                break;
            }
            String key = String.valueOf(col.getOrDefault("key", "")).trim();
            String label = String.valueOf(col.getOrDefault("label", "")).trim();
            String input = String.valueOf(col.getOrDefault("input", "number")).trim();
            if (!EXTRA_KEY.matcher(key).matches() || label.isEmpty() || label.length() > 30) {
                continue;
            }
            if (!"text".equals(input) && !"number".equals(input)) {
                input = "number";
            }
            Map<String, Object> clean = new LinkedHashMap<>();
            clean.put("key", key);
            clean.put("label", label);
            clean.put("input", input);
            out.add(clean);
        }
        return out;
    }

    private List<String> extraNumberKeys(List<Map<String, Object>> extraColumns) {
        List<String> keys = new ArrayList<>();
        for (Map<String, Object> col : extraColumns) {
            if ("number".equals(String.valueOf(col.get("input")))) {
                keys.add(String.valueOf(col.get("key")));
            }
        }
        return keys;
    }

    private void copyExtraValues(
            Map<String, Object> unit,
            List<Map<String, Object>> previous,
            List<Map<String, Object>> extraColumns
    ) {
        if (previous == null || extraColumns.isEmpty()) {
            return;
        }
        Object id = unit.get("id");
        for (Map<String, Object> old : previous) {
            if (id != null && id.equals(old.get("id"))) {
                for (Map<String, Object> col : extraColumns) {
                    String key = String.valueOf(col.get("key"));
                    if (old.containsKey(key)) {
                        unit.put(key, old.get(key));
                    }
                }
                return;
            }
        }
    }

    private List<Map<String, Object>> firstNonEmpty(List<Map<String, Object>> preferred, List<Map<String, Object>> fallback) {
        if (preferred != null && !preferred.isEmpty()) {
            return preferred;
        }
        return fallback == null ? List.of() : fallback;
    }

    private void syncMeasureLines(int year, int month, Long orgId, String kind, List<Map<String, Object>> rows) {
        if (!KIND_DETAIL.equals(kind)) {
            return;
        }
        measureLineMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FsMeasureLine>()
                        .eq(FsMeasureLine::getOrgId, orgId)
                        .eq(FsMeasureLine::getPeriodYear, year)
                        .eq(FsMeasureLine::getPeriodMonth, month));
        for (Map<String, Object> row : rows) {
            if (!MeasureFormulas.isDataRow(row) || "TOTAL".equals(row.get("kind"))) {
                continue;
            }
            FsMeasureLine line = new FsMeasureLine();
            line.setOrgId(orgId);
            line.setPeriodYear(year);
            line.setPeriodMonth(month);
            line.setProjectId(String.valueOf(row.getOrDefault("projectId", row.getOrDefault("id", UUID.randomUUID().toString()))));
            line.setPartyA(text(row.get("partyA")));
            line.setProjectName(text(row.get("projectName")));
            line.setSignDate(text(row.get("signDate")));
            line.setDuration(text(row.get("duration")));
            line.setProgress(text(row.get("progress")));
            line.setDataJson(writeJson(row));
            measureLineMapper.insert(line);
        }
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean blankText(Object value) {
        return value == null || String.valueOf(value).isBlank();
    }

    private String targetLabel(String kind, Long orgId) {
        if (KIND_SUMMARY.equals(kind)) {
            return "汇总";
        }
        SysDept org = orgMapper.selectById(orgId);
        String name = org == null ? String.valueOf(orgId) : org.getDeptName();
        if (KIND_PROJECT.equals(kind)) {
            return "项目信息·" + name;
        }
        return "明细·" + name;
    }

    private int[] periodOf(String kind, int year, int month) {
        if (KIND_PROJECT.equals(kind)) {
            return new int[]{PROJECT_YEAR, PROJECT_MONTH};
        }
        return new int[]{year, month};
    }

    private FsSheet ensureProjectCatalog(Long orgId, LoginUser user) {
        FsSheet sheet = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
        if (sheet == null) {
            sheet = createEmpty(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT, user);
        }
        return stripSampleRows(sheet);
    }

    private FsSheet stripSampleRows(FsSheet sheet) {
        if (sheet == null || sheet.getId() == null) {
            return sheet;
        }
        List<Map<String, Object>> rows = readRows(sheet);
        List<Map<String, Object>> kept = withoutSampleRows(rows);
        if (kept.size() == rows.size()) {
            return sheet;
        }
        sheet.setDataJson(writeJson(payload(kept, readExtraColumns(sheet))));
        sheet.setUpdatedAt(LocalDateTime.now());
        sheetMapper.updateById(sheet);
        return sheet;
    }

    private static List<Map<String, Object>> withoutSampleRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> kept = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            if (!ProjectContracts.isSampleRow(row)) {
                kept.add(row);
            }
        }
        return kept;
    }

    private List<Map<String, Object>> projectRows(FsSheet catalog) {
        if (catalog == null) {
            return List.of();
        }
        return readRows(catalog).stream()
                .filter(MeasureFormulas::isDataRow)
                .filter(r -> !"TOTAL".equals(r.get("kind")))
                .filter(r -> !ProjectContracts.isSampleRow(r))
                .toList();
    }

    private List<Map<String, Object>> projectOptions(Long orgId) {
        FsSheet catalog = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
        return projectOptions(projectRows(catalog));
    }

    private List<Map<String, Object>> projectOptions(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("partyA", row.get("partyA"));
            item.put("projectName", row.get("projectName"));
            item.put(ProjectNumbers.KEY, row.get(ProjectNumbers.KEY));
            item.putAll(ProjectContracts.copyFields(row));
            out.add(item);
        }
        return out;
    }

    private List<Map<String, Object>> overlayOnly(Long orgId, List<Map<String, Object>> rows) {
        FsSheet catalog = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> project : projectRows(catalog)) {
            if (project.get("id") != null) {
                byId.put(String.valueOf(project.get("id")), project);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new LinkedHashMap<>(row);
            Object projectId = copy.get("projectId");
            if (!blankText(projectId) && byId.containsKey(String.valueOf(projectId))) {
                ProjectContracts.overlay(copy, byId.get(String.valueOf(projectId)));
            }
            out.add(copy);
        }
        return out;
    }

    private void persistProjectCatalog(
            Long orgId,
            List<Map<String, Object>> projects,
            List<Map<String, Object>> extra,
            int fallbackYear
    ) {
        FsSheet sheet = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
        if (sheet == null) {
            return;
        }
        int year = fallbackYear > 0 ? fallbackYear : ProjectNumbers.clockYear();
        ProjectNumbers.fill(projects, firstDetailYears(orgId), year);
        sheet.setDataJson(writeJson(payload(projects, extra == null ? List.of() : extra)));
        sheetMapper.updateById(sheet);
    }

    private List<Map<String, Object>> detailFromProjects(
            List<Map<String, Object>> projects,
            List<Map<String, Object>> previous
    ) {
        Map<String, Map<String, Object>> oldByProject = new LinkedHashMap<>();
        for (Map<String, Object> row : previous) {
            Object projectId = row.get("projectId");
            if (projectId != null) {
                oldByProject.put(String.valueOf(projectId), row);
            } else if (row.get("id") != null) {
                oldByProject.put(String.valueOf(row.get("id")), row);
            }
        }
        List<Map<String, Object>> data = new ArrayList<>();
        int seq = 1;
        for (Map<String, Object> project : projects) {
            String id = String.valueOf(project.getOrDefault("id", UUID.randomUUID().toString()));
            Map<String, Object> row = new LinkedHashMap<>(oldByProject.getOrDefault(id, Map.of()));
            row.put("id", id);
            row.put("kind", "DATA");
            row.put("seq", seq++);
            ProjectContracts.overlay(row, project);
            row.put("projectId", id);
            data.add(MeasureFormulas.applyRow(row));
        }
        return calculateRows(KIND_DETAIL, data, List.of());
    }

    private void upsertProjectsFromDetail(Long orgId, LoginUser user, List<Map<String, Object>> detailRows, int periodYear) {
        FsSheet catalog = ensureProjectCatalog(orgId, user);
        List<Map<String, Object>> projects = new ArrayList<>(projectRows(catalog));
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> project : projects) {
            if (project.get("id") != null) {
                byId.put(String.valueOf(project.get("id")), project);
            }
        }
        for (Map<String, Object> row : detailRows) {
            if (!MeasureFormulas.isDataRow(row) || "TOTAL".equals(row.get("kind")) || ProjectContracts.isSampleRow(row)) {
                continue;
            }
            String id = blankText(row.get("projectId"))
                    ? String.valueOf(row.getOrDefault("id", UUID.randomUUID().toString()))
                    : String.valueOf(row.get("projectId"));
            Map<String, Object> project = byId.getOrDefault(id, new LinkedHashMap<>());
            project.put("id", id);
            project.put("kind", "DATA");
            project.putAll(ProjectContracts.copyFields(row));
            if (blankText(project.get(ProjectNumbers.KEY)) && !blankText(row.get(ProjectNumbers.KEY))) {
                project.put(ProjectNumbers.KEY, String.valueOf(row.get(ProjectNumbers.KEY)).trim());
            }
            if (!byId.containsKey(id)) {
                project.put("seq", projects.size() + 1);
                projects.add(project);
                byId.put(id, project);
            }
        }
        persistProjectCatalog(orgId, projects, readExtraColumns(catalog), periodYear);
    }

    /** 项目信息里还没有编号的行，按经营单位和年度补上，并写回台账。 */
    private void ensureProjectNumbers(Long orgId) {
        if (orgId == null) {
            return;
        }
        FsSheet catalog = find(PROJECT_YEAR, PROJECT_MONTH, orgId, KIND_PROJECT);
        if (catalog == null) {
            return;
        }
        List<Map<String, Object>> rows = readRows(catalog);
        if (!ProjectNumbers.missing(rows)) {
            return;
        }
        boolean changed = ProjectNumbers.fill(rows, firstDetailYears(orgId), ProjectNumbers.clockYear());
        if (!changed) {
            return;
        }
        catalog.setDataJson(writeJson(payload(rows, readExtraColumns(catalog))));
        catalog.setUpdatedAt(LocalDateTime.now());
        sheetMapper.updateById(catalog);
    }

    private Map<String, Integer> firstDetailYears(Long orgId) {
        Map<String, Integer> years = new LinkedHashMap<>();
        List<FsSheet> sheets = sheetMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FsSheet>()
                        .eq(FsSheet::getOrgId, orgId)
                        .eq(FsSheet::getKind, KIND_DETAIL));
        for (FsSheet sheet : sheets) {
            Integer periodYear = sheet.getPeriodYear();
            if (periodYear == null || periodYear < 1900 || periodYear > 2100) {
                continue;
            }
            for (Map<String, Object> row : readRows(sheet)) {
                String id = blankText(row.get("projectId")) ? text(row.get("id")) : text(row.get("projectId"));
                if (blankText(id)) {
                    continue;
                }
                years.merge(id, periodYear, Math::min);
            }
        }
        return years;
    }

    /** Same org + year + month sheet: one DATA row per projectId (6A). */
    public static final String DETAIL_PROJECT_DUP_MESSAGE =
            "同一单位同一账期下，同一项目只能有一行明细";

    private void assertUniqueDetailProjects(List<Map<String, Object>> rows) {
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (Map<String, Object> row : rows) {
            if (!MeasureFormulas.isDataRow(row) || "TOTAL".equals(String.valueOf(row.get("kind")))) {
                continue;
            }
            Object raw = row.get("projectId");
            if (blankText(raw)) {
                raw = row.get("id");
            }
            if (blankText(raw)) {
                continue;
            }
            String projectId = String.valueOf(raw).trim();
            if (!seen.add(projectId)) {
                throw new ConflictException(DETAIL_PROJECT_DUP_MESSAGE);
            }
        }
    }
}
