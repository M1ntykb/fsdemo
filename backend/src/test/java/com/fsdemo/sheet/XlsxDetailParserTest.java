package com.fsdemo.sheet;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XlsxDetailParserTest {

    @Test
    void templateRoundTripKeepsFictionalSample() throws Exception {
        byte[] bytes = XlsxDetailParser.templateBytes();
        List<Map<String, Object>> rows = XlsxDetailParser.parse(new ByteArrayInputStream(bytes));
        assertFalse(rows.isEmpty());
        assertEquals("示例委托单位甲", rows.getFirst().get("partyA"));
        assertEquals("示例勘察项目（虚构）", rows.getFirst().get("projectName"));
    }

    @Test
    void aliasMapsWorkbookSheetNamesToDeptNames() {
        assertEquals("地下水资源", XlsxDetailParser.resolveOrgName("地下水资源（水文）"));
        assertEquals("地下水治理", XlsxDetailParser.resolveOrgName("云南"));
        assertEquals("广东", XlsxDetailParser.resolveOrgName("广州"));
        assertEquals("岩土施工", XlsxDetailParser.resolveOrgName("岩土"));
        assertEquals("勘察公司", XlsxDetailParser.resolveOrgName("勘察"));
        assertEquals("刚果（金）公司", XlsxDetailParser.resolveOrgName("刚果"));
        assertEquals("印尼公司", XlsxDetailParser.resolveOrgName("印尼"));
        assertEquals("印尼（国外）", XlsxDetailParser.resolveOrgName("印尼（国外）"));
    }

    @Test
    void workbookSkipsCoverAndTotalRowsAndReadsSecondHeaderLine() throws Exception {
        List<XlsxDetailParser.ParsedSheet> sheets = XlsxDetailParser.parseWorkbook(
                new ByteArrayInputStream(sampleArchiveWorkbook()));
        XlsxDetailParser.ParsedSheet cover = byName(sheets, "封皮");
        assertTrue(cover.skipped());
        XlsxDetailParser.ParsedSheet summary = byName(sheets, "汇总 ");
        assertTrue(summary.skipped());

        XlsxDetailParser.ParsedSheet guangzhou = byName(sheets, "广州");
        assertFalse(guangzhou.skipped());
        assertEquals("广东", guangzhou.resolvedName());
        assertEquals(1, guangzhou.rows().size());
        Map<String, Object> row = guangzhou.rows().getFirst();
        assertEquals("示例委托单位甲", row.get("partyA"));
        assertEquals(120.0, ((Number) row.get("contractAmt")).doubleValue(), 0.001);
        assertEquals(3.5, ((Number) row.get("prepay")).doubleValue(), 0.001);
        assertEquals(1.2, ((Number) row.get("constSite")).doubleValue(), 0.001);
        assertEquals(50.0, ((Number) row.get("yearOutput")).doubleValue(), 0.001);

        XlsxDetailParser.ParsedSheet kancha = byName(sheets, "勘察");
        assertEquals("勘察公司", kancha.resolvedName());
        assertEquals(1, kancha.rows().size());
        assertEquals("示例市政委托乙", kancha.rows().getFirst().get("partyA"));
    }

    @Test
    void normalizeStripsYearPrefixAndSpaces() {
        assertEquals("累计完工产值", XlsxDetailParser.normalizeTitle("2026年累计完工产值"));
        assertEquals("预收账款", XlsxDetailParser.normalizeTitle("其中：　　　预收账款"));
        assertEquals("未结转成本", XlsxDetailParser.normalizeTitle("2026年考核期末未结转成本"));
    }

    @Test
    void keepsProjectNumberOnDetailRow() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("明细");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("甲方名称");
            header.createCell(1).setCellValue("工程名称");
            header.createCell(2).setCellValue("项目编号");
            header.createCell(3).setCellValue("已完工产值");
            Row data = sheet.createRow(1);
            data.createCell(0).setCellValue("自建委托单位");
            data.createCell(1).setCellValue("示例工程甲");
            data.createCell(2).setCellValue("2026-001");
            data.createCell(3).setCellValue(10);
            wb.write(out);
            List<Map<String, Object>> rows = XlsxDetailParser.parse(new ByteArrayInputStream(out.toByteArray()));
            assertEquals(1, rows.size());
            assertEquals("2026-001", rows.getFirst().get("projectNo"));
            assertEquals("示例工程甲", rows.getFirst().get("projectName"));
        }
    }

    private static XlsxDetailParser.ParsedSheet byName(List<XlsxDetailParser.ParsedSheet> sheets, String name) {
        return sheets.stream().filter(s -> name.equals(s.sheetName())).findFirst().orElseThrow();
    }

    private static byte[] sampleArchiveWorkbook() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.createSheet("封皮").createRow(0).createCell(0).setCellValue("未结算收入明细表");

            Sheet summary = wb.createSheet("汇总 ");
            Row sumHeader = summary.createRow(3);
            sumHeader.createCell(1).setCellValue("甲方名称");
            sumHeader.createCell(2).setCellValue("工程名称");

            Sheet gz = wb.createSheet("广州");
            gz.createRow(0).createCell(0).setCellValue("未结算收入明细表");
            Row group = gz.createRow(2);
            group.createCell(1).setCellValue("合同情况");
            group.createCell(7).setCellValue("2026年已结算");
            Row h1 = gz.createRow(3);
            h1.createCell(0).setCellValue("序号");
            h1.createCell(1).setCellValue("甲方名称");
            h1.createCell(2).setCellValue("工程名称");
            h1.createCell(3).setCellValue("合同价款(*决算价款)");
            h1.createCell(4).setCellValue("已完工产值");
            h1.createCell(5).setCellValue("往年已结算收入");
            h1.createCell(6).setCellValue("销项税总额");
            h1.createCell(7).setCellValue("决算情况");
            h1.createCell(8).setCellValue("小计");
            h1.createCell(9).setCellValue("结算往年收入");
            h1.createCell(10).setCellValue("结算当年收入");
            h1.createCell(11).setCellValue("当年销项税额");
            h1.createCell(12).setCellValue("利润");
            h1.createCell(15).setCellValue("2026年累计完工产值");
            Row h2 = gz.createRow(4);
            h2.createCell(13).setCellValue("其中：　　　预收账款");
            h2.createCell(14).setCellValue("工程施工余额");
            Row data = gz.createRow(5);
            data.createCell(1).setCellValue("示例委托单位甲");
            data.createCell(2).setCellValue("示例勘察项目（虚构）");
            data.createCell(3).setCellValue(120);
            data.createCell(4).setCellValue(80);
            data.createCell(5).setCellValue(20);
            data.createCell(6).setCellValue(4);
            data.createCell(7).setCellValue("在施，待结算-按合同额");
            data.createCell(9).setCellValue(0);
            data.createCell(10).setCellValue(10);
            data.createCell(11).setCellValue(0.6);
            data.createCell(12).setCellValue(1);
            data.createCell(13).setCellValue(3.5);
            data.createCell(14).setCellValue(1.2);
            data.createCell(15).setCellValue(50);
            Row total = gz.createRow(6);
            total.createCell(1).setCellValue("合计");
            total.createCell(3).setCellValue(120);

            Sheet kancha = wb.createSheet("勘察");
            Row kh = kancha.createRow(0);
            kh.createCell(0).setCellValue("甲方名称");
            kh.createCell(1).setCellValue("工程名称");
            kh.createCell(2).setCellValue("合同价款");
            Row kd = kancha.createRow(1);
            kd.createCell(0).setCellValue("示例市政委托乙");
            kd.createCell(1).setCellValue("示例岩土监测（虚构）");
            kd.createCell(2).setCellValue(86);

            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void assessmentSheetDoesNotRequirePartyA() throws Exception {
        List<XlsxDetailParser.ParsedSheet> sheets = XlsxDetailParser.parseWorkbook(
                new ByteArrayInputStream(assessmentWorkbook()));
        XlsxDetailParser.ParsedSheet note = byName(sheets, "填表说明");
        assertTrue(note.skipped());
        XlsxDetailParser.ParsedSheet assess = byName(sheets, "2025年考核表");
        assertFalse(assess.skipped());
        assertTrue(XlsxDetailParser.isPrimaryAssessmentSheet(assess.sheetName()));
        assertEquals(1, assess.rows().size());
        Map<String, Object> row = assess.rows().getFirst();
        assertNull(row.get("partyA"));
        assertEquals("示例工程一", row.get("projectName"));
        assertEquals(30.0, ((Number) row.get("yearOutput")).doubleValue(), 0.001);
        assertEquals(10.0, ((Number) row.get("settleCurrent")).doubleValue(), 0.001);
        assertEquals(20.0, ((Number) row.get("unsettledIncome")).doubleValue(), 0.001);
        assertEquals(4.0, ((Number) row.get("costUntransferred")).doubleValue(), 0.001);
    }

    private static byte[] assessmentWorkbook() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.createSheet("填表说明").createRow(0).createCell(0).setCellValue("说明");
            Sheet assess = wb.createSheet("2025年考核表");
            Row header = assess.createRow(3);
            header.createCell(0).setCellValue("项目名称");
            header.createCell(1).setCellValue("总收入（产值含税）");
            header.createCell(2).setCellValue("结算收入");
            header.createCell(3).setCellValue("销项税");
            header.createCell(4).setCellValue("应收账款");
            header.createCell(5).setCellValue("未结算收入");
            header.createCell(6).setCellValue("未结转成本");
            Row data = assess.createRow(4);
            data.createCell(0).setCellValue("示例工程一");
            data.createCell(1).setCellValue(30);
            data.createCell(2).setCellValue(10);
            data.createCell(3).setCellValue(1);
            data.createCell(4).setCellValue(2);
            data.createCell(5).setCellValue(20);
            data.createCell(6).setCellValue(4);
            Row total = assess.createRow(5);
            total.createCell(0).setCellValue("合计");
            total.createCell(1).setCellValue(30);
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void blankSheetNameHasNoOrg() {
        assertNull(XlsxDetailParser.resolveOrgName("  "));
    }
}
