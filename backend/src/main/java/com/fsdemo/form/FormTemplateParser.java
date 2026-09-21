package com.fsdemo.form;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellRangeAddress;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从 .xls / .xlsx 识别多层合并表头、同行公式与数据行，生成动态表单草案。
 */
public final class FormTemplateParser {

    public static final int MAX_COLS = 80;
    public static final int MAX_ROWS = 2000;
    public static final int HEADER_SCAN = 30;

    static final List<String> CLEAN_METHODS = List.of(
            "实际收款", "开票结算", "预收结转", "结算减少", "预收转收入", "其他"
    );
    static final List<String> RISK_LEVELS = List.of("低风险", "中风险", "高风险");

    private static final Pattern A1 = Pattern.compile("\\$?([A-Z]{1,3})\\$?(\\d+)");
    private static final Pattern HINT = Pattern.compile("^\\d+(\\.0+)?$|^\\d+=.+$");
    private static final Pattern KEY = Pattern.compile("^col_[0-9]{1,3}$");
    private static final Set<String> INPUTS = Set.of("text", "number", "date");

    private FormTemplateParser() {
    }

    public record ParsedSheet(
            String sheetName,
            String skipReason,
            FormSchema schema,
            List<Map<String, Object>> rows
    ) {
        public boolean skipped() {
            return skipReason != null;
        }
    }

    public static List<ParsedSheet> parseWorkbook(InputStream in) throws IOException {
        try (Workbook wb = WorkbookFactory.create(in)) {
            if (wb.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("工作簿没有工作表");
            }
            DataFormatter fmt = new DataFormatter();
            List<ParsedSheet> out = new ArrayList<>();
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                out.add(parseSheet(wb.getSheetAt(i), fmt));
            }
            return out;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法读取表格，请上传 xls 或 xlsx");
        }
    }

    public static void sanitizeSchema(FormSchema schema) {
        if (schema == null || schema.getColumns() == null || schema.getColumns().isEmpty()) {
            throw new IllegalArgumentException("表单至少需要一列");
        }
        if (schema.getColumns().size() > MAX_COLS) {
            throw new IllegalArgumentException("列数不能超过 " + MAX_COLS);
        }
        Set<String> keys = new LinkedHashSet<>();
        for (FormColumn col : schema.getColumns()) {
            if (col.getKey() == null || !KEY.matcher(col.getKey()).matches()) {
                throw new IllegalArgumentException("列标识不合法");
            }
            if (!keys.add(col.getKey())) {
                throw new IllegalArgumentException("列标识重复：" + col.getKey());
            }
            if (col.getLabel() == null || col.getLabel().isBlank()) {
                throw new IllegalArgumentException("列名不能为空");
            }
            if (col.getInput() == null || !INPUTS.contains(col.getInput())) {
                col.setInput("text");
            }
            if (col.getGroup() == null || col.getGroup().isBlank()) {
                col.setGroup("基础");
            }
            if (col.getWidth() < 52 || col.getWidth() > 320) {
                col.setWidth(Math.min(320, Math.max(52, col.getWidth())));
            }
            if (col.getFormula() != null && !col.getFormula().isBlank()) {
                try {
                    FormFormulaEngine.validate(col.getFormula());
                } catch (RuntimeException ex) {
                    throw new IllegalArgumentException("列「" + col.getLabel() + "」公式无法解析");
                }
                col.setEditable(false);
                col.setInput("number");
            } else {
                col.setFormula(null);
            }
            if (col.getOptions() == null) {
                col.setOptions(new ArrayList<>());
            }
        }
        if (schema.getMeta() == null) {
            schema.setMeta(new ArrayList<>());
        }
        if (schema.getTitle() == null || schema.getTitle().isBlank()) {
            schema.setTitle("未命名表单");
        }
    }

    static ParsedSheet parseSheet(Sheet sheet, DataFormatter fmt) {
        String name = sheet.getSheetName() == null ? "" : sheet.getSheetName();
        MergeIndex merges = MergeIndex.of(sheet);
        int lastCol = scanLastCol(sheet, merges, fmt);
        if (lastCol < 0) {
            return new ParsedSheet(name, "空表", null, List.of());
        }
        if (lastCol + 1 > MAX_COLS) {
            return new ParsedSheet(name, "列数超过 " + MAX_COLS, null, List.of());
        }
        int headerStart = findSeqRow(sheet, merges, fmt, lastCol);
        if (headerStart < 0) {
            return new ParsedSheet(name, "未找到含「序号」的表头", null, List.of());
        }
        int hintRow = -1;
        int headerEnd = headerStart;
        int dataStart = headerStart + 1;
        for (int r = headerStart; r < headerStart + 6 && r < HEADER_SCAN; r++) {
            if (r > headerStart && isHintRow(sheet, merges, fmt, r, lastCol)) {
                hintRow = r;
                headerEnd = r - 1;
                dataStart = r + 1;
                break;
            }
            headerEnd = r;
            dataStart = r + 1;
        }
        if (headerEnd < headerStart) {
            headerEnd = headerStart;
            dataStart = headerStart + 1;
            if (hintRow >= 0) {
                dataStart = hintRow + 1;
            }
        }
        List<FormColumn> columns = buildColumns(sheet, merges, fmt, headerStart, headerEnd, lastCol);
        if (columns.isEmpty()) {
            return new ParsedSheet(name, "未能识别字段", null, List.of());
        }
        List<Map<String, Object>> rows = readRows(sheet, merges, fmt, columns, dataStart);
        inferTypes(columns, rows);
        applySameRowFormulas(sheet, columns, dataStart);
        FormSchema schema = new FormSchema();
        schema.setTitle(firstTitle(sheet, merges, fmt, headerStart, lastCol));
        schema.setUnit(findUnit(sheet, merges, fmt, headerStart, lastCol));
        schema.setMeta(findMeta(sheet, merges, fmt, headerStart, lastCol));
        schema.setColumns(columns);
        return new ParsedSheet(name, null, schema, rows);
    }

    private static List<FormColumn> buildColumns(
            Sheet sheet,
            MergeIndex merges,
            DataFormatter fmt,
            int headerStart,
            int headerEnd,
            int lastCol
    ) {
        List<FormColumn> columns = new ArrayList<>();
        String[][] partsGrid = new String[headerEnd - headerStart + 1][lastCol + 1];
        for (int r = headerStart; r <= headerEnd; r++) {
            for (int c = 0; c <= lastCol; c++) {
                partsGrid[r - headerStart][c] = cellText(sheet, merges, fmt, r, c);
            }
        }
        for (int c = 0; c <= lastCol; c++) {
            List<String> parts = new ArrayList<>();
            for (int r = 0; r < partsGrid.length; r++) {
                String v = partsGrid[r][c];
                if (v == null || v.isBlank()) {
                    continue;
                }
                if (parts.isEmpty() || !parts.getLast().equals(v)) {
                    parts.add(v.trim());
                }
            }
            if (parts.isEmpty()) {
                continue;
            }
            String group = parts.getFirst();
            CellRangeAddress top = merges.region(headerStart, c);
            if (top != null && top.getFirstColumn() != top.getLastColumn()) {
                group = cellText(sheet, merges, fmt, top.getFirstRow(), top.getFirstColumn());
                if (group == null || group.isBlank()) {
                    group = parts.getFirst();
                }
            } else if (parts.size() == 1) {
                group = "基础";
            }
            String label = String.join(" / ", parts);
            if (parts.size() > 1 && group.equals(parts.getFirst())) {
                label = String.join(" / ", parts.subList(1, parts.size()));
            }
            FormColumn col = new FormColumn();
            col.setExcelIndex(c + 1);
            col.setKey(colKey(c + 1));
            col.setGroup(group.trim());
            col.setLabel(label.trim());
            col.setInput("text");
            col.setEditable(true);
            col.setWidth(widthOf(col.getLabel()));
            columns.add(col);
        }
        disambiguateCleanup(columns);
        return columns;
    }

    private static void disambiguateCleanup(List<FormColumn> columns) {
        for (int i = 0; i < columns.size(); i++) {
            FormColumn col = columns.get(i);
            if (!col.getLabel().endsWith("清理方式") && !"清理方式".equals(col.getLabel())) {
                continue;
            }
            for (int j = i - 1; j >= 0; j--) {
                FormColumn prev = columns.get(j);
                if (!prev.getGroup().equals(col.getGroup())) {
                    break;
                }
                if (prev.getLabel().contains("金额") || prev.getLabel().contains("账龄")) {
                    if (!col.getLabel().contains(prev.getLabel())) {
                        col.setLabel(prev.getLabel() + " / 清理方式");
                    }
                    break;
                }
            }
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (FormColumn col : columns) {
            String k = col.getGroup() + "\0" + col.getLabel();
            counts.put(k, counts.getOrDefault(k, 0) + 1);
        }
        Map<String, Integer> seen = new LinkedHashMap<>();
        for (FormColumn col : columns) {
            String k = col.getGroup() + "\0" + col.getLabel();
            if (counts.getOrDefault(k, 0) < 2) {
                continue;
            }
            int n = seen.getOrDefault(k, 0) + 1;
            seen.put(k, n);
            col.setLabel(col.getLabel() + " (" + n + ")");
        }
    }

    private static List<Map<String, Object>> readRows(
            Sheet sheet,
            MergeIndex merges,
            DataFormatter fmt,
            List<FormColumn> columns,
            int dataStart
    ) {
        List<Map<String, Object>> rows = new ArrayList<>();
        int last = Math.min(sheet.getLastRowNum(), dataStart + MAX_ROWS);
        for (int r = dataStart; r <= last && rows.size() < MAX_ROWS; r++) {
            Row excelRow = sheet.getRow(r);
            if (excelRow == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", UUID.randomUUID().toString());
            boolean any = false;
            StringBuilder blob = new StringBuilder();
            for (FormColumn col : columns) {
                Object v = readValue(excelRow.getCell(col.getExcelIndex() - 1), fmt);
                if (v != null && !"".equals(v)) {
                    any = true;
                    blob.append(v);
                    row.put(col.getKey(), v);
                }
            }
            if (!any) {
                continue;
            }
            String text = blob.toString();
            if (isTotalLabel(text) && !looksLikeProject(row, columns)) {
                row.put("kind", "TOTAL");
            } else {
                row.put("kind", "DATA");
            }
            rows.add(row);
        }
        return rows;
    }

    private static void inferTypes(List<FormColumn> columns, List<Map<String, Object>> rows) {
        List<Map<String, Object>> sample = rows.stream()
                .filter(r -> !"TOTAL".equals(r.get("kind")))
                .limit(30)
                .toList();
        for (FormColumn col : columns) {
            String label = col.getLabel() + col.getGroup();
            if (label.contains("清理方式")) {
                col.setInput("text");
                col.setOptions(mergeOptions(CLEAN_METHODS, distinctShort(sample, col.getKey(), 16)));
                continue;
            }
            if (label.contains("风险等级")) {
                col.setInput("text");
                col.setOptions(new ArrayList<>(RISK_LEVELS));
                continue;
            }
            int nums = 0;
            int dates = 0;
            int texts = 0;
            for (Map<String, Object> row : sample) {
                Object v = row.get(col.getKey());
                if (v == null || "".equals(v)) {
                    continue;
                }
                if (v instanceof Number || FormFormulaEngine.num(v) != null && looksNumeric(v)) {
                    nums++;
                } else if (looksDate(v)) {
                    dates++;
                } else {
                    texts++;
                }
            }
            if (dates > nums && dates > texts) {
                col.setInput("date");
            } else if (nums > texts) {
                col.setInput("number");
            } else {
                col.setInput("text");
                if (!isNameLike(label)) {
                    List<String> opts = distinctShort(sample, col.getKey(), 16);
                    if (opts.size() >= 2 && opts.size() <= 12) {
                        col.setOptions(opts);
                    }
                }
            }
        }
    }

    private static void applySameRowFormulas(Sheet sheet, List<FormColumn> columns, int dataStart) {
        for (int r = dataStart; r <= Math.min(sheet.getLastRowNum(), dataStart + 20); r++) {
            Row excelRow = sheet.getRow(r);
            if (excelRow == null) {
                continue;
            }
            boolean used = false;
            for (FormColumn col : columns) {
                Cell cell = excelRow.getCell(col.getExcelIndex() - 1);
                if (cell == null || cell.getCellType() != CellType.FORMULA) {
                    continue;
                }
                String converted = convertFormula(cell.getCellFormula(), r + 1);
                if (converted == null) {
                    continue;
                }
                try {
                    FormFormulaEngine.validate(converted);
                } catch (RuntimeException ex) {
                    continue;
                }
                col.setFormula(converted);
                col.setInput("number");
                col.setEditable(false);
                used = true;
            }
            if (used) {
                return;
            }
        }
    }

    static String convertFormula(String excel, int row1based) {
        if (excel == null || excel.isBlank()) {
            return null;
        }
        String f = excel.trim();
        if (f.startsWith("=")) {
            f = f.substring(1);
        }
        f = f.replace(" ", "");
        if (f.contains("!") || f.contains("#")) {
            return null;
        }
        Matcher sum = Pattern.compile("SUM\\(([A-Z]+\\d+):([A-Z]+\\d+)\\)", Pattern.CASE_INSENSITIVE).matcher(f);
        StringBuffer buf = new StringBuffer();
        while (sum.find()) {
            int[] a = parseA1(sum.group(1));
            int[] b = parseA1(sum.group(2));
            if (a == null || b == null || a[1] != row1based || b[1] != row1based) {
                return null;
            }
            int from = Math.min(a[0], b[0]);
            int to = Math.max(a[0], b[0]);
            List<String> keys = new ArrayList<>();
            for (int c = from; c <= to; c++) {
                keys.add(colKey(c));
            }
            sum.appendReplacement(buf, Matcher.quoteReplacement("sum(" + String.join(",", keys) + ")"));
        }
        sum.appendTail(buf);
        f = buf.toString();
        Matcher refs = A1.matcher(f.toUpperCase(Locale.ROOT));
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (refs.find()) {
            out.append(f, last, refs.start());
            int[] a1 = parseA1(refs.group());
            if (a1 == null || a1[1] != row1based) {
                return null;
            }
            out.append(colKey(a1[0]));
            last = refs.end();
        }
        out.append(f.substring(last));
        String converted = out.toString().replace(" ", "");
        String masked = converted.toUpperCase(Locale.ROOT).replace("COL_", "XX_");
        if (A1.matcher(masked).find()) {
            return null;
        }
        return converted;
    }

    private static int[] parseA1(String ref) {
        Matcher m = A1.matcher(ref.replace("$", "").toUpperCase(Locale.ROOT));
        if (!m.matches()) {
            return null;
        }
        return new int[]{lettersToIndex(m.group(1)), Integer.parseInt(m.group(2))};
    }

    static int lettersToIndex(String letters) {
        int n = 0;
        for (int i = 0; i < letters.length(); i++) {
            n = n * 26 + (letters.charAt(i) - 'A' + 1);
        }
        return n;
    }

    static String colKey(int excelIndex1) {
        return "col_" + String.format("%02d", excelIndex1);
    }

    private static int findSeqRow(Sheet sheet, MergeIndex merges, DataFormatter fmt, int lastCol) {
        for (int r = 0; r < HEADER_SCAN; r++) {
            for (int c = 0; c <= Math.min(lastCol, 8); c++) {
                String t = cellText(sheet, merges, fmt, r, c);
                if (t != null && t.replace(" ", "").startsWith("序号")) {
                    return r;
                }
            }
        }
        return -1;
    }

    private static boolean isHintRow(Sheet sheet, MergeIndex merges, DataFormatter fmt, int r, int lastCol) {
        int hints = 0;
        int filled = 0;
        for (int c = 0; c <= lastCol; c++) {
            String t = cellText(sheet, merges, fmt, r, c);
            if (t == null || t.isBlank()) {
                continue;
            }
            filled++;
            String compact = t.replace(" ", "");
            if (HINT.matcher(compact).matches() || compact.contains("=") && compact.chars().anyMatch(Character::isDigit)) {
                hints++;
            }
        }
        return filled >= 5 && hints * 2 >= filled;
    }

    private static int scanLastCol(Sheet sheet, MergeIndex merges, DataFormatter fmt) {
        int last = -1;
        for (int r = 0; r < HEADER_SCAN; r++) {
            for (int c = 0; c < MAX_COLS; c++) {
                String t = cellText(sheet, merges, fmt, r, c);
                if (t != null && !t.isBlank()) {
                    last = Math.max(last, c);
                }
            }
        }
        return last;
    }

    private static String firstTitle(Sheet sheet, MergeIndex merges, DataFormatter fmt, int headerStart, int lastCol) {
        for (int r = 0; r < headerStart; r++) {
            for (int c = 0; c <= lastCol; c++) {
                String t = cellText(sheet, merges, fmt, r, c);
                if (t != null && t.length() >= 4 && !t.contains("填报单位") && !t.contains("填报时间") && !t.contains("单位：")) {
                    return t.trim();
                }
            }
        }
        return sheet.getSheetName();
    }

    private static String findUnit(Sheet sheet, MergeIndex merges, DataFormatter fmt, int headerStart, int lastCol) {
        for (int r = 0; r < headerStart; r++) {
            for (int c = 0; c <= lastCol; c++) {
                String t = cellText(sheet, merges, fmt, r, c);
                if (t != null && t.contains("单位：") && !t.contains("填报单位")) {
                    int i = t.indexOf("单位：");
                    String rest = t.substring(i + 3).trim();
                    return rest.isEmpty() ? "万元" : rest.replaceAll("[，。\\s].*$", "");
                }
            }
        }
        return "万元";
    }

    private static List<FormMetaField> findMeta(Sheet sheet, MergeIndex merges, DataFormatter fmt, int headerStart, int lastCol) {
        List<FormMetaField> meta = new ArrayList<>();
        boolean unit = false;
        boolean time = false;
        for (int r = 0; r < headerStart; r++) {
            for (int c = 0; c <= lastCol; c++) {
                String t = cellText(sheet, merges, fmt, r, c);
                if (t == null) {
                    continue;
                }
                if (!unit && t.contains("填报单位")) {
                    FormMetaField f = new FormMetaField();
                    f.setKey("reportUnit");
                    f.setLabel("填报单位");
                    f.setInput("text");
                    meta.add(f);
                    unit = true;
                }
                if (!time && t.contains("填报时间")) {
                    FormMetaField f = new FormMetaField();
                    f.setKey("reportDate");
                    f.setLabel("填报时间");
                    f.setInput("date");
                    meta.add(f);
                    time = true;
                }
            }
        }
        return meta;
    }

    private static String cellText(Sheet sheet, MergeIndex merges, DataFormatter fmt, int r, int c) {
        CellRangeAddress region = merges.region(r, c);
        int rr = r;
        int cc = c;
        if (region != null) {
            rr = region.getFirstRow();
            cc = region.getFirstColumn();
        }
        Row row = sheet.getRow(rr);
        if (row == null) {
            return "";
        }
        Cell cell = row.getCell(cc);
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.FORMULA) {
            return "";
        }
        return fmt.formatCellValue(cell).trim();
    }

    private static Object readValue(Cell cell, DataFormatter fmt) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        if (type == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(cell)) {
                return LocalDate.ofInstant(cell.getDateCellValue().toInstant(), ZoneId.systemDefault()).toString();
            }
            double n = cell.getNumericCellValue();
            if (n == Math.rint(n) && Math.abs(n) < 1_000_000_000) {
                return n;
            }
            return n;
        }
        if (type == CellType.BOOLEAN) {
            return cell.getBooleanCellValue();
        }
        String t = fmt.formatCellValue(cell).trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean isTotalLabel(String text) {
        return text.contains("合计") || text.contains("小计") || text.contains("总计");
    }

    private static boolean looksLikeProject(Map<String, Object> row, List<FormColumn> columns) {
        for (FormColumn col : columns) {
            if (col.getLabel().contains("项目") || col.getLabel().contains("工程")) {
                Object v = row.get(col.getKey());
                if (v != null && String.valueOf(v).length() >= 4
                        && !String.valueOf(v).contains("合计")
                        && !String.valueOf(v).contains("小计")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean looksNumeric(Object v) {
        if (v instanceof Number) {
            return true;
        }
        String s = String.valueOf(v).trim().replace(",", "");
        return s.matches("-?\\d+(\\.\\d+)?");
    }

    private static boolean looksDate(Object v) {
        String s = String.valueOf(v).trim();
        return s.matches("\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}.*");
    }

    private static boolean isNameLike(String label) {
        return label.contains("名称") || label.contains("单位") || label.contains("项目")
                || label.contains("工程") || label.contains("原因") || label.contains("方案")
                || label.contains("备注") || label.contains("责任人");
    }

    private static List<String> distinctShort(List<Map<String, Object>> rows, String key, int maxLen) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Object v = row.get(key);
            if (v == null) {
                continue;
            }
            String s = String.valueOf(v).trim();
            if (s.isEmpty() || s.length() > maxLen) {
                continue;
            }
            if (s.chars().anyMatch(Character::isDigit) && s.length() > 6) {
                continue;
            }
            set.add(s);
        }
        return new ArrayList<>(set);
    }

    private static List<String> mergeOptions(List<String> defaults, List<String> extra) {
        LinkedHashSet<String> set = new LinkedHashSet<>(defaults);
        set.addAll(extra);
        return new ArrayList<>(set);
    }

    private static int widthOf(String label) {
        int len = label == null ? 4 : label.length();
        return Math.min(220, Math.max(88, 24 + len * 12));
    }

    private static final class MergeIndex {
        private final List<CellRangeAddress> regions;

        private MergeIndex(List<CellRangeAddress> regions) {
            this.regions = regions;
        }

        static MergeIndex of(Sheet sheet) {
            List<CellRangeAddress> list = new ArrayList<>();
            for (int i = 0; i < sheet.getNumMergedRegions(); i++) {
                list.add(sheet.getMergedRegion(i));
            }
            return new MergeIndex(list);
        }

        CellRangeAddress region(int r, int c) {
            for (CellRangeAddress a : regions) {
                if (a.isInRange(r, c)) {
                    return a;
                }
            }
            return null;
        }
    }
}
