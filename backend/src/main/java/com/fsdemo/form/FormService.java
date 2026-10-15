package com.fsdemo.form;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.period.PeriodStatusService;
import com.fsdemo.sheet.SheetService;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import com.fsdemo.trail.TrailService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FormService {

    private final FsFormTemplateMapper templateMapper;
    private final FsFormSheetMapper sheetMapper;
    private final SheetService sheetService;
    private final SysDeptMapper deptMapper;
    private final TrailService trailService;
    private final PeriodStatusService periodStatusService;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;

    public Map<String, Object> preview(LoginUser user, InputStream in) throws IOException {
        List<FormTemplateParser.ParsedSheet> parsed = FormTemplateParser.parseWorkbook(in);
        List<Map<String, Object>> sheets = new ArrayList<>();
        int usable = 0;
        for (FormTemplateParser.ParsedSheet item : parsed) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sheetName", item.sheetName());
            row.put("skipReason", item.skipReason());
            row.put("selected", item.skipReason() == null);
            if (item.schema() != null) {
                row.put("title", item.schema().getTitle());
                row.put("unit", item.schema().getUnit());
                row.put("meta", item.schema().getMeta());
                row.put("columns", item.schema().getColumns());
                row.put("rowCount", item.rows() == null ? 0 : item.rows().size());
            } else {
                row.put("rowCount", 0);
            }
            if (item.skipReason() == null) {
                usable++;
            }
            sheets.add(row);
        }
        trailService.record(user, "FORM_PREVIEW", null, null, null, "动态表单预览", "sheets=" + sheets.size(), "SUCCESS");
        return Map.of("sheets", sheets, "usableCount", usable);
    }

    @Transactional
    public Map<String, Object> createTemplate(LoginUser user, String name, String sourceSheet, FormSchema schema) {
        FormTemplateParser.sanitizeSchema(schema);
        String templateName = (name == null || name.isBlank()) ? schema.getTitle() : name.trim();
        FsFormTemplate row = new FsFormTemplate();
        row.setName(templateName);
        row.setSourceSheet(sourceSheet);
        row.setSchemaJson(writeJson(schema));
        row.setCreatedBy(user.getUsername());
        row.setCreatedAt(LocalDateTime.now());
        row.setDelFlag(0);
        templateMapper.insert(row);
        trailService.record(user, "FORM_TEMPLATE", null, null, null, templateName, "id=" + row.getId(), "SUCCESS");
        return toTemplateView(row);
    }

    public List<Map<String, Object>> listTemplates(LoginUser user) {
        List<FsFormTemplate> list = templateMapper.selectList(
                new LambdaQueryWrapper<FsFormTemplate>().orderByDesc(FsFormTemplate::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (FsFormTemplate row : list) {
            out.add(toTemplateView(row));
        }
        return out;
    }

    public Map<String, Object> getTemplate(LoginUser user, Long id) {
        return toTemplateView(requireTemplate(id));
    }

    public Map<String, Object> getTemplateByCode(LoginUser user, String bizCode) {
        return toTemplateView(requireByBizCode(bizCode));
    }

    @Transactional
    public Map<String, Object> updateTemplate(LoginUser user, Long id, String name, FormSchema schema) {
        FsFormTemplate row = requireTemplate(id);
        if (schema != null) {
            FormTemplateParser.sanitizeSchema(schema);
            row.setSchemaJson(writeJson(schema));
        }
        if (name != null && !name.isBlank()) {
            row.setName(name.trim());
        }
        templateMapper.updateById(row);
        trailService.record(user, "FORM_TEMPLATE", null, null, null, row.getName(), "update id=" + id, "SUCCESS");
        operLogService.record(user, "TEMPLATE", row.getName(), null, null, null, "修改模板");
        return toTemplateView(row);
    }

    @Transactional
    public void deleteTemplate(LoginUser user, Long id) {
        FsFormTemplate row = requireTemplate(id);
        if (CleanupCodes.isBuiltin(row.getBizCode())) {
            throw new IllegalArgumentException("内置清理表模板不能删除");
        }
        long used = sheetMapper.selectCount(new LambdaQueryWrapper<FsFormSheet>()
                .eq(FsFormSheet::getTemplateId, id));
        if (used > 0) {
            throw new IllegalArgumentException("该模板已有填报数据，无法删除");
        }
        templateMapper.deleteById(id);
        trailService.record(user, "FORM_TEMPLATE", null, null, null, row.getName(), "delete id=" + id, "SUCCESS");
    }

    @Transactional
    public Map<String, Object> getSheet(LoginUser user, Long templateId, int year, int month, Long orgId) {
        FormAccess.assertCanRead(user, orgId);
        FsFormTemplate template = requireTemplate(templateId);
        checkPeriod(year, month, template);
        FsFormSheet sheet = findSheet(templateId, year, month, orgId);
        if (sheet == null) {
            if (month > 0 && CleanupCodes.isMonthly(template.getBizCode()) && !periodStatusService.isEditable(year, month, orgId)) {
                sheet = new FsFormSheet();
                sheet.setTemplateId(templateId);
                sheet.setPeriodYear(year);
                sheet.setPeriodMonth(month);
                sheet.setOrgId(orgId);
                sheet.setDataJson(writeJson(Map.of("rows", List.of(), "meta", Map.of())));
            } else {
                sheet = newEmpty(user, template, year, month, orgId);
            }
        }
        return toSheetView(user, template, sheet);
    }

    @Transactional
    public Map<String, Object> pullFromProjects(LoginUser user, String bizCode, int year, int month, Long orgId) {
        if (!CleanupCodes.isMonthly(bizCode)) {
            throw new IllegalArgumentException("仅自营或合作清理表可从项目信息生成");
        }
        FormAccess.assertCanWrite(user, orgId);
        FsFormTemplate template = requireByBizCode(bizCode);
        checkPeriod(year, month, template);
        FsFormSheet existingSheet = findSheet(template.getId(), year, month, orgId);
        List<Map<String, Object>> existing = existingSheet == null ? List.of() : readRows(existingSheet);
        List<Map<String, Object>> tickets = List.of();
        FsFormTemplate ticketTpl = findByBizCode(CleanupCodes.TICKET);
        if (ticketTpl != null) {
            FsFormSheet ticketSheet = findSheet(ticketTpl.getId(), year, 0, orgId);
            if (ticketSheet != null) {
                tickets = readRows(ticketSheet);
            }
        }
        List<Map<String, Object>> built = CleanupLink.pullMonthly(
                bizCode,
                sheetService.listProjectRows(user, orgId),
                existing,
                tickets,
                deptMapper.selectById(orgId)
        );
        Map<String, Object> meta = existingSheet == null ? Map.of() : metaOf(existingSheet);
        return persist(user, template.getId(), year, month, orgId, built, meta, "PULL_PROJECTS");
    }

    @Transactional
    public Map<String, Object> saveSheet(
            LoginUser user,
            Long templateId,
            int year,
            int month,
            Long orgId,
            List<Map<String, Object>> rows,
            Map<String, Object> meta
    ) {
        return persist(user, templateId, year, month, orgId, rows, meta, "SAVE");
    }

    @Transactional
    public Map<String, Object> calculate(
            LoginUser user,
            Long templateId,
            int year,
            int month,
            Long orgId,
            List<Map<String, Object>> rows,
            Map<String, Object> meta
    ) {
        return persist(user, templateId, year, month, orgId, rows, meta, "CALC");
    }

    @Transactional
    public Map<String, Object> importXls(
            LoginUser user,
            Long templateId,
            int year,
            int month,
            Long orgId,
            InputStream in
    ) throws IOException {
        FormAccess.assertCanWrite(user, orgId);
        FsFormTemplate template = requireTemplate(templateId);
        checkPeriod(year, month, template);
        FormSchema schema = readSchema(template);
        List<FormTemplateParser.ParsedSheet> parsed = FormTemplateParser.parseWorkbook(in);
        FormTemplateParser.ParsedSheet match = matchSheet(parsed, template.getSourceSheet());
        List<Map<String, Object>> rows = remapRows(match.rows(), match.schema(), schema);
        return persist(user, templateId, year, month, orgId, rows, Map.of(), "IMPORT_XLSX");
    }

    public byte[] exportXlsx(LoginUser user, Long templateId, int year, int month, Long orgId) {
        Map<String, Object> view = getSheet(user, templateId, year, month, orgId);
        FormSchema schema = (FormSchema) view.get("schema");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) view.get("rows");
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            String title = schema.getTitle() == null ? "动态表单" : schema.getTitle();
            Sheet sheet = wb.createSheet(safeSheetName(title));
            Row header = sheet.createRow(0);
            List<FormColumn> columns = schema.getColumns();
            for (int i = 0; i < columns.size(); i++) {
                header.createCell(i).setCellValue(columns.get(i).getLabel());
            }
            int r = 1;
            for (Map<String, Object> row : rows) {
                Row excel = sheet.createRow(r++);
                for (int i = 0; i < columns.size(); i++) {
                    Object v = row.get(columns.get(i).getKey());
                    if (v == null) {
                        continue;
                    }
                    if (v instanceof Number n) {
                        excel.createCell(i).setCellValue(n.doubleValue());
                    } else {
                        excel.createCell(i).setCellValue(String.valueOf(v));
                    }
                }
            }
            wb.write(out);
            trailService.record(user, "EXPORT", year, month, orgId, title, "template=" + templateId, "SUCCESS");
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalArgumentException("无法导出表格");
        }
    }

    private Map<String, Object> persist(
            LoginUser user,
            Long templateId,
            int year,
            int month,
            Long orgId,
            List<Map<String, Object>> rows,
            Map<String, Object> meta,
            String action
    ) {
        FormAccess.assertCanWrite(user, orgId);
        FsFormTemplate template = requireTemplate(templateId);
        checkPeriod(year, month, template);
        assertCleanupEditable(template, year, month, orgId);
        FormSchema schema = readSchema(template);
        List<Map<String, Object>> working = prepareRows(user, template, orgId, rows);
        List<Map<String, Object>> calculated = FormFormulaEngine.applySheet(working, schema.getColumns());
        FsFormSheet sheet = findSheet(templateId, year, month, orgId);
        if (sheet == null) {
            sheet = new FsFormSheet();
            sheet.setTemplateId(templateId);
            sheet.setPeriodYear(year);
            sheet.setPeriodMonth(month);
            sheet.setOrgId(orgId);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rows", calculated);
        payload.put("meta", meta == null ? Map.of() : meta);
        sheet.setDataJson(writeJson(payload));
        sheet.setUpdatedBy(user.getUsername());
        sheet.setUpdatedAt(LocalDateTime.now());
        if (sheet.getId() == null) {
            sheetMapper.insert(sheet);
        } else {
            sheetMapper.updateById(sheet);
        }
        trailService.record(user, action, year, month, orgId, template.getName(), "rows=" + calculated.size(), "SUCCESS");
        return toSheetView(user, template, sheet);
    }

    private FsFormSheet newEmpty(LoginUser user, FsFormTemplate template, int year, int month, Long orgId) {
        FormSchema schema = readSchema(template);
        List<Map<String, Object>> seed;
        if (CleanupCodes.isTicket(template.getBizCode())) {
            seed = CleanupLink.alignTicket(
                    sheetService.listProjectRows(user, orgId),
                    List.of(),
                    deptMapper.selectById(orgId)
            );
        } else {
            Map<String, Object> blank = new LinkedHashMap<>();
            blank.put("id", UUID.randomUUID().toString());
            blank.put("kind", "DATA");
            seed = List.of(blank);
        }
        List<Map<String, Object>> rows = FormFormulaEngine.applySheet(seed, schema.getColumns());
        FsFormSheet sheet = new FsFormSheet();
        sheet.setTemplateId(template.getId());
        sheet.setPeriodYear(year);
        sheet.setPeriodMonth(month);
        sheet.setOrgId(orgId);
        sheet.setDataJson(writeJson(Map.of("rows", rows, "meta", Map.of())));
        sheet.setUpdatedBy(user.getUsername());
        sheet.setUpdatedAt(LocalDateTime.now());
        sheetMapper.insert(sheet);
        return sheet;
    }

    private FsFormSheet findSheet(Long templateId, int year, int month, Long orgId) {
        return sheetMapper.selectOne(new LambdaQueryWrapper<FsFormSheet>()
                .eq(FsFormSheet::getTemplateId, templateId)
                .eq(FsFormSheet::getPeriodYear, year)
                .eq(FsFormSheet::getPeriodMonth, month)
                .eq(FsFormSheet::getOrgId, orgId));
    }

    private FsFormTemplate requireTemplate(Long id) {
        FsFormTemplate row = templateMapper.selectById(id);
        if (row == null) {
            throw new IllegalArgumentException("表单模板不存在");
        }
        return row;
    }

    private FormSchema readSchema(FsFormTemplate template) {
        try {
            FormSchema schema = objectMapper.readValue(template.getSchemaJson(), FormSchema.class);
            FormTemplateParser.sanitizeSchema(schema);
            return schema;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("模板结构损坏");
        }
    }

    private Map<String, Object> toTemplateView(FsFormTemplate row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getId());
        view.put("name", row.getName());
        view.put("sourceSheet", row.getSourceSheet());
        view.put("bizCode", row.getBizCode());
        view.put("schema", readSchema(row));
        view.put("createdBy", row.getCreatedBy());
        view.put("createdAt", row.getCreatedAt());
        return view;
    }

    private Map<String, Object> toSheetView(LoginUser user, FsFormTemplate template, FsFormSheet sheet) {
        Map<String, Object> payload = readPayload(sheet);
        FormSchema schema = readSchema(template);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stored = (List<Map<String, Object>>) payload.getOrDefault("rows", List.of());
        List<Map<String, Object>> rows = prepareRows(user, template, sheet.getOrgId(), stored);
        if (CleanupCodes.isTicket(template.getBizCode())) {
            rows = FormFormulaEngine.applySheet(rows, schema.getColumns());
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", sheet.getId());
        view.put("templateId", template.getId());
        view.put("templateName", template.getName());
        view.put("year", sheet.getPeriodYear());
        view.put("month", sheet.getPeriodMonth());
        view.put("orgId", sheet.getOrgId());
        view.put("schema", schema);
        view.put("rows", rows);
        view.put("meta", payload.getOrDefault("meta", Map.of()));
        view.put("updatedBy", sheet.getUpdatedBy());
        view.put("updatedAt", sheet.getUpdatedAt());
        if (sheet.getPeriodMonth() != null && sheet.getPeriodMonth() > 0 && CleanupCodes.isMonthly(template.getBizCode())) {
            view.put("periodStatus", periodStatusService.describe(sheet.getPeriodYear(), sheet.getPeriodMonth(), sheet.getOrgId()));
        }
        return view;
    }

    private void assertCleanupEditable(FsFormTemplate template, int year, int month, Long orgId) {
        if (month > 0 && CleanupCodes.isMonthly(template.getBizCode()) && orgId != null) {
            periodStatusService.assertEditable(year, month, orgId);
        }
    }

    private List<Map<String, Object>> prepareRows(
            LoginUser user,
            FsFormTemplate template,
            Long orgId,
            List<Map<String, Object>> rows
    ) {
        List<Map<String, Object>> working = rows == null ? new ArrayList<>() : new ArrayList<>(rows);
        if (!CleanupCodes.isBuiltin(template.getBizCode())) {
            return working;
        }
        List<Map<String, Object>> projects = sheetService.listProjectRows(user, orgId);
        SysDept org = deptMapper.selectById(orgId);
        if (CleanupCodes.isTicket(template.getBizCode())) {
            return CleanupLink.alignTicket(projects, working, org);
        }
        CleanupLink.overlayIdentity(working, projects, org);
        return working;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readRows(FsFormSheet sheet) {
        Object rows = readPayload(sheet).get("rows");
        if (rows instanceof List<?> list) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    out.add(new LinkedHashMap<>((Map<String, Object>) map));
                }
            }
            return out;
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> metaOf(FsFormSheet sheet) {
        Object meta = readPayload(sheet).get("meta");
        if (meta instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, Object>) map);
        }
        return Map.of();
    }

    private FsFormTemplate requireByBizCode(String bizCode) {
        FsFormTemplate row = findByBizCode(bizCode);
        if (row == null) {
            throw new IllegalArgumentException("内置清理表模板不存在");
        }
        return row;
    }

    private FsFormTemplate findByBizCode(String bizCode) {
        if (bizCode == null || bizCode.isBlank()) {
            return null;
        }
        return templateMapper.selectOne(new LambdaQueryWrapper<FsFormTemplate>()
                .eq(FsFormTemplate::getBizCode, bizCode));
    }

    private Map<String, Object> readPayload(FsFormSheet sheet) {
        try {
            return objectMapper.readValue(sheet.getDataJson(), new TypeReference<>() {
            });
        } catch (Exception ex) {
            return Map.of("rows", List.of(), "meta", Map.of());
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法序列化表格");
        }
    }


    @Transactional
    public Map<String, Object> newMonthFromPrev(LoginUser user, Long templateId, int year, int month, Long orgId) {
        FormAccess.assertCanWrite(user, orgId);
        FsFormTemplate template = requireTemplate(templateId);
        checkPeriod(year, month, template);
        assertCleanupEditable(template, year, month, orgId);
        FsFormSheet existing = findSheet(templateId, year, month, orgId);
        if (existing != null) {
            return toSheetView(user, template, existing);
        }
        int[] prev = previousFormPeriod(year, month, template);
        FsFormSheet src = findSheet(templateId, prev[0], prev[1], orgId);
        FsFormSheet sheet;
        if (src == null) {
            sheet = newEmpty(user, template, year, month, orgId);
            trailService.record(user, "FORM_NEW_MONTH", year, month, orgId, template.getName(),
                    "empty; no source " + prev[0] + "-" + prev[1], "SUCCESS");
        } else {
            sheet = new FsFormSheet();
            sheet.setTemplateId(templateId);
            sheet.setPeriodYear(year);
            sheet.setPeriodMonth(month);
            sheet.setOrgId(orgId);
            sheet.setDataJson(src.getDataJson());
            sheet.setUpdatedBy(user.getUsername());
            sheet.setUpdatedAt(LocalDateTime.now());
            sheetMapper.insert(sheet);
            trailService.record(user, "FORM_NEW_MONTH", year, month, orgId, template.getName(),
                    "copiedFrom=" + prev[0] + "-" + prev[1], "SUCCESS");
        }
        return toSheetView(user, template, sheet);
    }

    public List<Map<String, Object>> listPeriods(LoginUser user, Long templateId, Long orgId) {
        FormAccess.assertCanRead(user, orgId);
        requireTemplate(templateId);
        List<FsFormSheet> list = sheetMapper.selectList(new LambdaQueryWrapper<FsFormSheet>()
                .eq(FsFormSheet::getTemplateId, templateId)
                .eq(FsFormSheet::getOrgId, orgId)
                .orderByDesc(FsFormSheet::getPeriodYear)
                .orderByDesc(FsFormSheet::getPeriodMonth));
        List<Map<String, Object>> out = new ArrayList<>();
        for (FsFormSheet row : list) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("year", row.getPeriodYear());
            item.put("month", row.getPeriodMonth());
             item.put("updatedAt", row.getUpdatedAt());
            item.put("updatedBy", row.getUpdatedBy());
            out.add(item);
        }
        return out;
    }

    private static int[] previousFormPeriod(int year, int month, FsFormTemplate template) {
        if (CleanupCodes.isTicket(template.getBizCode())) {
            return new int[]{year - 1, 0};
        }
        if (month <= 1) {
            return new int[]{year - 1, 12};
        }
        return new int[]{year, month - 1};
    }

    private static void checkPeriod(int year, int month, FsFormTemplate template) {
        if (year < 2000 || year > 2100) {
            throw new IllegalArgumentException("账期不合法");
        }
        if (CleanupCodes.isTicket(template.getBizCode())) {
            if (month != 0) {
                throw new IllegalArgumentException("清理工单按年填报");
            }
            return;
        }
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("账期不合法");
        }
    }

    static FormTemplateParser.ParsedSheet matchSheet(List<FormTemplateParser.ParsedSheet> parsed, String sourceSheet) {
        List<FormTemplateParser.ParsedSheet> ok = parsed.stream().filter(p -> !p.skipped()).toList();
        if (ok.isEmpty()) {
            throw new IllegalArgumentException("没有可导入的工作表");
        }
        if (sourceSheet != null && !sourceSheet.isBlank()) {
            for (FormTemplateParser.ParsedSheet item : ok) {
                if (sourceSheet.equals(item.sheetName())) {
                    return item;
                }
            }
        }
        if (ok.size() == 1) {
            return ok.getFirst();
        }
        throw new IllegalArgumentException("未找到工作表：" + sourceSheet);
    }

    static List<Map<String, Object>> remapRows(
            List<Map<String, Object>> incoming,
            FormSchema parsedSchema,
            FormSchema templateSchema
    ) {
        Map<Integer, String> parsedKey = new LinkedHashMap<>();
        if (parsedSchema != null) {
            for (FormColumn col : parsedSchema.getColumns()) {
                parsedKey.put(col.getExcelIndex(), col.getKey());
            }
        }
        Map<String, String> byLabel = new LinkedHashMap<>();
        if (parsedSchema != null) {
            for (FormColumn col : parsedSchema.getColumns()) {
                byLabel.put(col.getGroup() + "/" + col.getLabel(), col.getKey());
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : incoming == null ? List.<Map<String, Object>>of() : incoming) {
            if ("TOTAL".equals(row.get("kind"))) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("id", UUID.randomUUID().toString());
            copy.put("kind", "DATA");
            for (FormColumn col : templateSchema.getColumns()) {
                Object v = null;
                if (parsedKey.containsKey(col.getExcelIndex())) {
                    v = row.get(parsedKey.get(col.getExcelIndex()));
                }
                if (v == null) {
                    v = row.get(col.getKey());
                }
                if (v == null) {
                    v = row.get(byLabel.get(col.getGroup() + "/" + col.getLabel()));
                }
                copy.put(col.getKey(), v);
            }
            out.add(copy);
        }
        return out;
    }

    private static String safeSheetName(String title) {
        String name = title.replaceAll("[\\\\/?*\\[\\]]", "_");
        return name.length() > 31 ? name.substring(0, 31) : name;
    }
}
