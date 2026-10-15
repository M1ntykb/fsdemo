package com.fsdemo.perf;

import com.fsdemo.sheet.XlsxOrgMatcher;
import com.fsdemo.sheet.XlsxOrgNameNormalizer;
import com.fsdemo.system.SysDept;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 从人力考核表里读经营者段和员工段。不按固定列号，匹配失败不猜单位。 */
public final class PerfHrParser {

    public static final int MAX_COLS = 80;
    public static final int MAX_ROWS = 2000;
    public static final int HEADER_SCAN = 30;
    public static final String SPLIT = "SPLIT";
    public static final String SINGLE = "SINGLE";
    public static final String NONE = "NONE";

    private static final Pattern YEAR = Pattern.compile("(20\\d{2})\\s*年");

    private PerfHrParser() {
    }

    public record SheetDraft(
            String sheetName,
            String normalizedName,
            Long orgId,
            String orgName,
            BigDecimal operatorCount,
            BigDecimal employeeCount,
            BigDecimal total,
            String kind,
            boolean matched,
            List<String> warnings
    ) {
    }

    public record WorkbookDraft(Integer detectedYear, List<String> warnings, List<SheetDraft> sheets) {
    }

    public static WorkbookDraft parse(byte[] bytes, String fileName, List<SysDept> orgs) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("请上传 xls 或 xlsx");
        }
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("工作簿没有工作表");
            }
            DataFormatter formatter = new DataFormatter();
            List<String> warnings = new ArrayList<>();
            List<SheetDraft> sheets = new ArrayList<>();
            Integer year = yearOf(fileName);
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                if (sheet.getLastRowNum() >= MAX_ROWS) {
                    throw new IllegalArgumentException("行数不能超过 " + MAX_ROWS);
                }
                Integer sheetYear = yearOf(sheet.getSheetName());
                if (sheetYear != null) {
                    if (year != null && !year.equals(sheetYear)) {
                        warnings.add("文件里出现了多个年度");
                    }
                    year = year == null ? sheetYear : year;
                }
                SheetDraft draft = readSheet(sheet, formatter, orgs);
                if (draft != null) {
                    sheets.add(draft);
                }
            }
            if (warnings.contains("文件里出现了多个年度")) {
                year = null;
            }
            return new WorkbookDraft(year, warnings, sheets);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法读取表格，请上传 xls 或 xlsx");
        }
    }

    private static SheetDraft readSheet(Sheet sheet, DataFormatter formatter, List<SysDept> orgs) {
        String sheetName = sheet.getSheetName() == null ? "" : sheet.getSheetName().trim();
        if (sheetName.isEmpty()) {
            return null;
        }
        BigDecimal operator = null;
        BigDecimal employee = null;
        BigDecimal total = null;
        BigDecimal headcount = null;
        String unitText = null;
        int lastRow = Math.min(sheet.getLastRowNum(), HEADER_SCAN - 1);
        for (int r = 0; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int lastCol = Math.min(row.getLastCellNum(), MAX_COLS);
            if (row.getLastCellNum() > MAX_COLS) {
                throw new IllegalArgumentException("列数不能超过 " + MAX_COLS);
            }
            for (int c = 0; c < lastCol; c++) {
                String label = textAt(sheet, formatter, r, c);
                if (label.isEmpty()) {
                    continue;
                }
                if ("经营者".equals(label)) {
                    operator = first(operator, neighborNumber(sheet, formatter, r, c));
                } else if ("员工".equals(label)) {
                    employee = first(employee, neighborNumber(sheet, formatter, r, c));
                } else if ("合计".equals(label)) {
                    total = first(total, neighborNumber(sheet, formatter, r, c));
                } else if ("考核人数".equals(label)) {
                    headcount = first(headcount, neighborNumber(sheet, formatter, r, c));
                } else if (("单位".equals(label) || "经营单位".equals(label) || "所属公司".equals(label)) && unitText == null) {
                    unitText = neighborText(sheet, formatter, r, c);
                }
            }
        }
        List<String> warnings = new ArrayList<>();
        String kind;
        BigDecimal shownTotal = total != null ? total : headcount;
        if (operator != null && employee != null) {
            kind = SPLIT;
            BigDecimal sum = operator.add(employee);
            if (shownTotal != null && shownTotal.compareTo(sum) != 0) {
                warnings.add("合计与两段之和不一致，按两段录入");
            }
        } else if (shownTotal != null) {
            kind = SINGLE;
        } else if (operator == null && employee == null && shownTotal == null && unitText == null && yearOf(sheetName) == null) {
            return null;
        } else {
            kind = NONE;
            warnings.add("未识别到考核人数");
        }
        String normalized = XlsxOrgNameNormalizer.normalize(sheetName);
        SysDept matched = XlsxOrgMatcher.match(normalized, sheetName, orgs);
        if (matched == null && unitText != null) {
            String unitName = XlsxOrgNameNormalizer.normalize(unitText);
            matched = XlsxOrgMatcher.match(unitName, unitText, orgs);
            if (matched != null) {
                normalized = unitName;
            }
        }
        return new SheetDraft(
                sheetName,
                normalized,
                matched == null ? null : matched.getDeptId(),
                matched == null ? null : matched.getDeptName(),
                operator,
                employee,
                shownTotal,
                kind,
                matched != null,
                warnings
        );
    }

    private static BigDecimal first(BigDecimal current, BigDecimal incoming) {
        return current != null ? current : incoming;
    }

    private static Integer yearOf(String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = YEAR.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        return Integer.valueOf(matcher.group(1));
    }

    private static BigDecimal neighborNumber(Sheet sheet, DataFormatter formatter, int row, int col) {
        BigDecimal right = numberAt(sheet, formatter, row, col + 1);
        if (right != null) {
            return right;
        }
        return numberAt(sheet, formatter, row + 1, col);
    }

    private static String neighborText(Sheet sheet, DataFormatter formatter, int row, int col) {
        String right = textAt(sheet, formatter, row, col + 1);
        if (!right.isEmpty() && numberAt(sheet, formatter, row, col + 1) == null) {
            return right;
        }
        return textAt(sheet, formatter, row + 1, col);
    }

    private static BigDecimal numberAt(Sheet sheet, DataFormatter formatter, int rowIndex, int col) {
        if (rowIndex < 0 || col < 0 || col >= MAX_COLS) {
            return null;
        }
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            return null;
        }
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            return BigDecimal.valueOf(cell.getNumericCellValue());
        }
        String text = formatter.formatCellValue(cell).trim().replace(",", "");
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String textAt(Sheet sheet, DataFormatter formatter, int rowIndex, int col) {
        if (rowIndex < 0 || col < 0) {
            return "";
        }
        Row row = sheet.getRow(rowIndex);
        if (row == null || col >= row.getLastCellNum()) {
            return "";
        }
        Cell cell = row.getCell(col);
        if (cell == null) {
            return "";
        }
        return formatter.formatCellValue(cell).trim();
    }
}
