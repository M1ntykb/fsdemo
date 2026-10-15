package com.fsdemo.sheet;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class XlsxDetailParser {

    private static final int MAX_ROWS = 500;
    private static final int MAX_COLS = 45;
    private static final int HEADER_SCAN_ROWS = 20;
    private static final Map<String, String> HEADERS = new LinkedHashMap<>();
    private static final Set<String> SKIP_TITLES = Set.of(
            "序号", "合同情况", "小计", "已结算", "未结算情况", "未结算收入小计",
            "未结算应收账款", "未结转成本小计", "未结转成本率", "期末应收款项",
            "到期应收账龄", "预警30个月即2.5年", "落实情况", "主管领导", "完工时间", "计划工作"
    );
    private static final Set<String> NUMERIC_KEYS = Set.of(
            "contractAmt", "completedOutput", "priorSettled", "outputVat",
            "settlePrior", "settleCurrent", "currentVat", "profit", "arPart",
            "prepay", "constSite", "prepaid", "revolving", "offBookPay", "estCost",
            "yearOutput", "arDue", "arUndue", "planCollect",
            "unsettledIncome", "costUntransferred"
    );

    static {
        HEADERS.put("甲方名称", "partyA");
        HEADERS.put("工程名称", "projectName");
        HEADERS.put("项目名称", "projectName");
        HEADERS.put("项目编号", "projectNo");
        HEADERS.put("合同签订时间", "signDate");
        HEADERS.put("工期及起止时间", "duration");
        HEADERS.put("项目进度", "progress");
        HEADERS.put("合同价款(*决算价款)", "contractAmt");
        HEADERS.put("合同价款", "contractAmt");
        HEADERS.put("已完工产值", "completedOutput");
        HEADERS.put("往年已结算收入", "priorSettled");
        HEADERS.put("销项税总额", "outputVat");
        HEADERS.put("决算情况", "settleStatus");
        HEADERS.put("结算往年收入", "settlePrior");
        HEADERS.put("结算当年收入", "settleCurrent");
        HEADERS.put("当年销项税额", "currentVat");
        HEADERS.put("利润", "profit");
        HEADERS.put("应收账款", "arPart");
        HEADERS.put("应收帐款", "arPart");
        HEADERS.put("预收账款", "prepay");
        HEADERS.put("工程施工余额", "constSite");
        HEADERS.put("预付账款", "prepaid");
        HEADERS.put("周转金", "revolving");
        HEADERS.put("账外应付", "offBookPay");
        HEADERS.put("预计成本", "estCost");
        HEADERS.put("备注", "remark");
        HEADERS.put("累计完工产值", "yearOutput");
        HEADERS.put("到期金额", "arDue");
        HEADERS.put("未到期金额", "arUndue");
        HEADERS.put("形成时间", "formTime");
        HEADERS.put("填报时间", "fillTime");
        HEADERS.put("回款责任人", "collector");
        HEADERS.put("清理措施", "planWork");
        HEADERS.put("预计回款金额", "planCollect");
    }

    public static final Map<String, String> SHEET_ALIAS = Map.ofEntries(
            Map.entry("广州", "广东"),
            Map.entry("岩土", "岩土施工"),
            Map.entry("云南", "地下水治理"),
            Map.entry("地下水治理（云南）", "地下水治理"),
            Map.entry("地下水资源（水文）", "地下水资源"),
            Map.entry("实验室", "土工实验室"),
            Map.entry("院部", "院部工程"),
            Map.entry("天津华勘", "华勘岩土"),
            Map.entry("华勘地热", "天津华勘地热"),
            Map.entry("华勘设计研究", "华勘设计研究院"),
            Map.entry("勘察", "勘察公司"),
            Map.entry("勘察一", "勘察一公司"),
            Map.entry("勘察二", "勘察二公司"),
            Map.entry("地勘", "地勘公司"),
            Map.entry("环境", "环境公司"),
            Map.entry("环境一", "环境工程一公司"),
            Map.entry("环境二", "环境工程二公司"),
            Map.entry("矿建", "矿建公司"),
            Map.entry("注浆", "注浆公司"),
            Map.entry("国外项目", "国外项目部"),
            Map.entry("苏丹", "苏丹公司"),
            Map.entry("刚果", "刚果（金）公司"),
            Map.entry("刚果国内", "刚果（金）公司国内"),
            Map.entry("加纳", "加纳项目部"),
            Map.entry("印尼", "印尼公司"),
            Map.entry("圭亚那", "圭亚那项目部"),
            Map.entry("津巴布韦", "津巴布韦项目部"),
            Map.entry("华勘博茨瓦纳", "华勘博茨瓦纳公司"),
            Map.entry("华勘巴西", "华勘巴西工程公司"),
            Map.entry("圭亚那工程", "圭亚那工程公司"),
            Map.entry("赞比亚", "华勘赞比亚公司"),
            Map.entry("哈萨克斯坦", "哈萨克斯坦公司"),
            Map.entry("厄瓜多尔", "厄瓜多尔公司")
    );

    private XlsxDetailParser() {
    }

    public record ParsedSheet(String sheetName, String resolvedName, List<Map<String, Object>> rows, String skipReason) {
        public boolean skipped() {
            return skipReason != null;
        }
    }

    public static List<Map<String, Object>> parse(InputStream in) throws IOException {
        try (Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getNumberOfSheets() == 0 ? null : wb.getSheetAt(0);
            if (sheet == null) {
                throw new IllegalArgumentException("工作簿没有工作表");
            }
            ParsedSheet parsed = parseSheet(sheet, new DataFormatter());
            if (parsed.skipped()) {
                throw new IllegalArgumentException(parsed.skipReason());
            }
            return parsed.rows();
        }
    }

    public static List<ParsedSheet> parseWorkbook(InputStream in) throws IOException {
        try (Workbook wb = new XSSFWorkbook(in)) {
            if (wb.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("工作簿没有工作表");
            }
            DataFormatter fmt = new DataFormatter();
            List<ParsedSheet> out = new ArrayList<>();
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                out.add(parseSheet(wb.getSheetAt(i), fmt));
            }
            return out;
        }
    }

    public static byte[] templateBytes() throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("明细导入");
            Row header = sheet.createRow(0);
            String[] titles = {
                    "甲方名称", "工程名称", "合同签订时间", "工期及起止时间", "项目进度",
                    "合同价款(*决算价款)", "已完工产值", "往年已结算收入", "销项税总额",
                    "决算情况", "结算往年收入", "结算当年收入", "当年销项税额"
            };
            for (int i = 0; i < titles.length; i++) {
                header.createCell(i).setCellValue(titles[i]);
            }
            Row sample = sheet.createRow(1);
            sample.createCell(0).setCellValue("示例委托单位甲");
            sample.createCell(1).setCellValue("示例勘察项目（虚构）");
            sample.createCell(2).setCellValue("2026-01-15");
            sample.createCell(3).setCellValue("2026-02-01 至 2026-12-31");
            sample.createCell(4).setCellValue("在施");
            sample.createCell(5).setCellValue(120);
            sample.createCell(6).setCellValue(80);
            sample.createCell(7).setCellValue(20);
            sample.createCell(8).setCellValue(4);
            sample.createCell(9).setCellValue("在施，待结算-按合同额");
            sample.createCell(10).setCellValue(0);
            sample.createCell(11).setCellValue(10);
            sample.createCell(12).setCellValue(0.6);
            wb.write(out);
            return out.toByteArray();
        }
    }

    public static String resolveOrgName(String sheetName) {
        if (sheetName == null || sheetName.isBlank()) {
            return null;
        }
        String trimmed = sheetName.trim();
        return SHEET_ALIAS.getOrDefault(trimmed, trimmed);
    }

    static ParsedSheet parseSheet(Sheet sheet, DataFormatter fmt) {
        String sheetName = sheet.getSheetName() == null ? "" : sheet.getSheetName();
        String resolved = resolveOrgName(sheetName);
        if (isCoverSheet(sheetName)) {
            return new ParsedSheet(sheetName, resolved, List.of(), "非明细工作表");
        }
        int headerRow = findHeader(sheet, fmt);
        if (headerRow < 0) {
            return new ParsedSheet(sheetName, resolved, List.of(), "不是明细表或考核表，已跳过");
        }
        Map<Integer, String> colKeys = mapColumns(sheet, headerRow, fmt);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int r = headerRow + 1; r <= sheet.getLastRowNum() && rows.size() < MAX_ROWS; r++) {
            Row excelRow = sheet.getRow(r);
            if (excelRow == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", UUID.randomUUID().toString());
            row.put("kind", "DATA");
            row.put("seq", rows.size() + 1);
            for (Map.Entry<Integer, String> e : colKeys.entrySet()) {
                String raw = text(excelRow.getCell(e.getKey()), fmt);
                row.put(e.getValue(), coerce(e.getValue(), raw));
            }
            if (skipDataRow(row)) {
                continue;
            }
            Object assessedUnsettled = row.get("unsettledIncome");
            Object assessedCost = row.get("costUntransferred");
            Map<String, Object> calculated = MeasureFormulas.applyRow(row);
            if (assessedUnsettled != null) {
                calculated.put("unsettledIncome", assessedUnsettled);
            }
            if (assessedCost != null) {
                calculated.put("costUntransferred", assessedCost);
            }
            rows.add(calculated);
        }
        return new ParsedSheet(sheetName, resolved, rows, null);
    }

    private static boolean isCoverSheet(String sheetName) {
        String name = sheetName.trim();
        return name.startsWith("封皮")
                || name.startsWith("封面")
                || name.startsWith("汇总")
                || name.contains("月报")
                || name.contains("填表说明")
                || name.equals("说明")
                || name.contains("目录");
    }

    /** 经营单位考核簿里，优先用名称含「考核表」且不是总表、说明、调整的那一张。 */
    public static boolean isPrimaryAssessmentSheet(String sheetName) {
        if (sheetName == null) {
            return false;
        }
        String name = sheetName.trim();
        return name.contains("考核表")
                && !name.contains("总表")
                && !name.contains("说明")
                && !name.contains("调整");
    }

    private static Map<Integer, String> mapColumns(Sheet sheet, int headerRow, DataFormatter fmt) {
        int lastCol = 0;
        List<Row> headerRows = new ArrayList<>();
        for (int r = headerRow; r <= headerRow + 2 && r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            headerRows.add(row);
            if (row != null) {
                lastCol = Math.max(lastCol, Math.min(row.getLastCellNum(), MAX_COLS));
            }
        }
        Map<Integer, String> colKeys = new LinkedHashMap<>();
        Set<String> used = new HashSet<>();
        for (int c = 0; c < lastCol; c++) {
            String key = null;
            for (Row header : headerRows) {
                if (header == null) {
                    continue;
                }
                String title = normalizeTitle(text(header.getCell(c), fmt));
                if (title.isEmpty() || SKIP_TITLES.contains(title)) {
                    continue;
                }
                String mapped = mapTitle(title);
                if (mapped != null) {
                    key = mapped;
                    break;
                }
            }
            if (key != null && used.add(key)) {
                colKeys.put(c, key);
            }
        }
        return colKeys;
    }

    private static String mapTitle(String title) {
        String exact = HEADERS.get(title);
        if (exact != null) {
            return exact;
        }
        if (title.startsWith("总收入") || title.startsWith("总产值")) {
            return "yearOutput";
        }
        if (title.startsWith("结算收入")) {
            return "settleCurrent";
        }
        if (title.startsWith("销项税")) {
            return "currentVat";
        }
        if (title.startsWith("未结算收入") && !title.contains("小计")) {
            return "unsettledIncome";
        }
        if (title.startsWith("未结转成本") && !title.contains("率") && !title.contains("小计")) {
            return "costUntransferred";
        }
        if ("账面利润".equals(title)) {
            return "profit";
        }
        return null;
    }

    private static int findHeader(Sheet sheet, DataFormatter fmt) {
        int last = Math.min(sheet.getLastRowNum(), HEADER_SCAN_ROWS);
        for (int r = 0; r <= last; r++) {
            if (rowHasIdentity(sheet, r, fmt) && rowHasMeasure(sheet, r, fmt)) {
                return r;
            }
        }
        return -1;
    }

    private static boolean rowHasIdentity(Sheet sheet, int rowIndex, DataFormatter fmt) {
        return rowContains(sheet, rowIndex, rowIndex, fmt, "甲方名称", "工程名称", "项目名称");
    }

    private static boolean rowHasMeasure(Sheet sheet, int rowIndex, DataFormatter fmt) {
        int last = Math.min(sheet.getLastRowNum(), rowIndex + 2);
        for (int r = rowIndex; r <= last; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int lastCell = Math.min(Math.max(row.getLastCellNum(), 0), MAX_COLS);
            for (int c = 0; c < lastCell; c++) {
                String title = normalizeTitle(text(row.getCell(c), fmt));
                if (title.isEmpty() || SKIP_TITLES.contains(title)) {
                    continue;
                }
                String mapped = mapTitle(title);
                if (mapped != null && !"partyA".equals(mapped) && !"projectName".equals(mapped)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean rowContains(Sheet sheet, int from, int to, DataFormatter fmt, String... titles) {
        Set<String> wanted = Set.of(titles);
        int last = Math.min(sheet.getLastRowNum(), to);
        for (int r = from; r <= last; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int lastCell = Math.min(Math.max(row.getLastCellNum(), 0), MAX_COLS);
            for (int c = 0; c < lastCell; c++) {
                if (wanted.contains(normalizeTitle(text(row.getCell(c), fmt)))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String text(Cell cell, DataFormatter fmt) {
        if (cell == null) {
            return "";
        }
        return fmt.formatCellValue(cell).trim();
    }

    private static Object coerce(String key, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (NUMERIC_KEYS.contains(key)) {
            try {
                return new java.math.BigDecimal(raw.replace(",", "")).setScale(2, java.math.RoundingMode.HALF_UP);
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return raw;
    }

    private static boolean skipDataRow(Map<String, Object> row) {
        String partyA = textValue(row.get("partyA"));
        String projectName = textValue(row.get("projectName"));
        if (partyA.isBlank() && projectName.isBlank()) {
            return true;
        }
        if (isTotalLabel(partyA) || isTotalLabel(projectName)) {
            return true;
        }
        return partyA.matches("\\d{4}年.*") && projectName.isBlank();
    }

    private static boolean isTotalLabel(String text) {
        return text.contains("小计") || text.contains("合计") || text.contains("总计");
    }

    private static String textValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    static String normalizeTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String s = raw.replace('\n', ' ').replace('\r', ' ')
                .replace('\u3000', ' ')
                .replace("其中：", "")
                .replace("其中:", "")
                .replaceAll("\\s+", "")
                .replaceFirst("^\\d{4}年", "")
                .replace("考核期末", "");
        return s;
    }
}
