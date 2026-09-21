package com.fsdemo.form;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * 虚构自营清理表，只复刻表头与口诀，不含真实合同与金额。
 */
public final class FormSampleWorkbooks {

    private FormSampleWorkbooks() {
    }

    public static byte[] ziyingBytes() throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("未结算收入清理表（自营）");
            wb.createSheet("Sheet1").createRow(0).createCell(0).setCellValue("排名");

            sheet.createRow(0).createCell(0).setCellValue("2026年未结算收入清理表");
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 46));

            Row meta = sheet.createRow(1);
            meta.createCell(0).setCellValue("填报单位：示例填报单位");
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 3));
            meta.createCell(8).setCellValue("填报时间：2026年8月31日");
            meta.createCell(36).setCellValue("单位：万元，保留两位小数。");

            Row h1 = sheet.createRow(2);
            h1.createCell(0).setCellValue("序号");
            h1.createCell(1).setCellValue("单位全称");
            h1.createCell(2).setCellValue("所属区划");
            h1.createCell(3).setCellValue("项目名称");
            h1.createCell(4).setCellValue("我方单位");
            h1.createCell(5).setCellValue("对方单位");
            h1.createCell(6).setCellValue("合同额");
            h1.createCell(7).setCellValue("项目所在区域");
            h1.createCell(8).setCellValue("年初未结算收入余额（示例期末余额）");
            h1.createCell(13).setCellValue("形成原因");
            h1.createCell(14).setCellValue("清理方案");
            h1.createCell(15).setCellValue("本年清理金额（针对年初余额）");
            h1.createCell(24).setCellValue("本月清理金额（针对年初余额）");
            h1.createCell(32).setCellValue("期末未结算收入余额（针对年初存量未结算收入）");
            h1.createCell(37).setCellValue("预计回款");
            h1.createCell(38).setCellValue("责任部门");
            h1.createCell(39).setCellValue("责任人");
            h1.createCell(40).setCellValue("备注");
            h1.createCell(41).setCellValue("核对");
            h1.createCell(46).setCellValue("风险等级");

            mergeCol(sheet, 0, 7);
            sheet.addMergedRegion(new CellRangeAddress(2, 3, 8, 12));
            mergeCol(sheet, 13, 14);
            sheet.addMergedRegion(new CellRangeAddress(2, 3, 15, 23));
            sheet.addMergedRegion(new CellRangeAddress(2, 3, 24, 31));
            sheet.addMergedRegion(new CellRangeAddress(2, 3, 32, 36));
            mergeCol(sheet, 37, 40);
            sheet.addMergedRegion(new CellRangeAddress(2, 4, 41, 45));
            sheet.addMergedRegion(new CellRangeAddress(2, 4, 46, 46));

            Row h3 = sheet.createRow(4);
            h3.createCell(8).setCellValue("小计");
            h3.createCell(9).setCellValue("1年（含）账龄余额");
            h3.createCell(10).setCellValue("1年以上-3年（含）以下账余额");
            h3.createCell(11).setCellValue("3年以上-5年（含）以下账龄余额");
            h3.createCell(12).setCellValue("5年以上账龄余额");
            h3.createCell(15).setCellValue("小计");
            putYearClearHeaders(h3, 16);
            putYearClearHeaders(h3, 24);
            h3.createCell(32).setCellValue("小计");
            h3.createCell(33).setCellValue("1年（含）账龄余额");
            h3.createCell(34).setCellValue("1年以上-3年（含）以下账余额");
            h3.createCell(35).setCellValue("3年以上-5年（含）以下账龄余额");
            h3.createCell(36).setCellValue("5年以上账龄余额");

            Row hint = sheet.createRow(5);
            for (int i = 0; i < 8; i++) {
                hint.createCell(i).setCellValue(i + 1);
            }
            hint.createCell(8).setCellValue("9=10+…+13");
            hint.createCell(9).setCellValue(10);
            hint.createCell(10).setCellValue(11);
            hint.createCell(11).setCellValue(12);
            hint.createCell(12).setCellValue(13);
            hint.createCell(13).setCellValue(14);
            hint.createCell(14).setCellValue(15);
            hint.createCell(15).setCellValue("16=17+…+20");
            hint.createCell(16).setCellValue(17);
            hint.createCell(18).setCellValue(18);
            hint.createCell(20).setCellValue(19);
            hint.createCell(22).setCellValue(20);
            hint.createCell(32).setCellValue("21=22+…+25");
            hint.createCell(33).setCellValue("22=10-17");
            hint.createCell(34).setCellValue("23=11-18");
            hint.createCell(35).setCellValue("24=12-19");
            hint.createCell(36).setCellValue("25=13-20");
            hint.createCell(38).setCellValue(26);
            hint.createCell(39).setCellValue(27);
            hint.createCell(40).setCellValue(28);

            fillData(sheet, 6, 1, "示例工程一", "示例委托单位甲", 100, 10, 20, 5, "实际收款", "中风险");
            fillData(sheet, 7, 2, "示例工程二", "示例委托单位乙", 80, 8, 4, 2, "开票结算", "低风险");

            Row total = sheet.createRow(8);
            total.createCell(0).setCellValue(3);
            total.createCell(3).setCellValue("合计");

            wb.write(out);
            return out.toByteArray();
        }
    }

    private static void mergeCol(Sheet sheet, int from, int to) {
        for (int c = from; c <= to; c++) {
            sheet.addMergedRegion(new CellRangeAddress(2, 4, c, c));
        }
    }

    private static void putYearClearHeaders(Row row, int start) {
        row.createCell(start).setCellValue("1年（含）账龄金额");
        row.createCell(start + 1).setCellValue("清理方式");
        row.createCell(start + 2).setCellValue("1年以上-3年（含）以下账金额");
        row.createCell(start + 3).setCellValue("清理方式");
        row.createCell(start + 4).setCellValue("3年以上-5年（含）以下账龄金额");
        row.createCell(start + 5).setCellValue("清理方式");
        row.createCell(start + 6).setCellValue("5年以上账龄金额");
        row.createCell(start + 7).setCellValue("清理方式");
    }

    private static void fillData(
            Sheet sheet,
            int r,
            int seq,
            String project,
            String party,
            double contract,
            double age1,
            double age13,
            double clear1,
            String method,
            String risk
    ) {
        int excelRow = r + 1;
        Row row = sheet.createRow(r);
        row.createCell(0).setCellValue(seq);
        row.createCell(1).setCellValue("示例填报单位");
        row.createCell(2).setCellValue("示例区划");
        row.createCell(3).setCellValue(project);
        row.createCell(4).setCellValue("示例填报单位");
        row.createCell(5).setCellValue(party);
        row.createCell(6).setCellValue(contract);
        row.createCell(7).setCellValue("1-国内（示例省）");
        row.createCell(8).setCellFormula("SUM(J" + excelRow + ":M" + excelRow + ")");
        row.createCell(9).setCellValue(age1);
        row.createCell(10).setCellValue(age13);
        row.createCell(11).setCellValue(0);
        row.createCell(12).setCellValue(0);
        row.createCell(13).setCellValue("在施项目按期回款");
        row.createCell(14).setCellValue("现场催收");
        row.createCell(15).setCellFormula("Q" + excelRow + "+S" + excelRow + "+U" + excelRow + "+W" + excelRow);
        row.createCell(16).setCellValue(clear1);
        row.createCell(17).setCellValue(method);
        row.createCell(18).setCellValue(0);
        row.createCell(20).setCellValue(0);
        row.createCell(22).setCellValue(0);
        row.createCell(24).setCellValue(1);
        row.createCell(25).setCellValue(method);
        row.createCell(32).setCellFormula("SUM(AH" + excelRow + ":AK" + excelRow + ")");
        row.createCell(33).setCellFormula("J" + excelRow + "-Q" + excelRow);
        row.createCell(34).setCellFormula("K" + excelRow + "-S" + excelRow);
        row.createCell(35).setCellFormula("L" + excelRow + "-U" + excelRow);
        row.createCell(36).setCellFormula("M" + excelRow + "-W" + excelRow);
        row.createCell(37).setCellValue(6);
        row.createCell(38).setCellValue("示例部门");
        row.createCell(39).setCellValue("示例责任人");
        row.createCell(41).setCellFormula("I" + excelRow + "-P" + excelRow + "-AG" + excelRow);
        row.createCell(42).setCellFormula("J" + excelRow + "-Q" + excelRow + "-AH" + excelRow);
        row.createCell(43).setCellFormula("K" + excelRow + "-S" + excelRow + "-AI" + excelRow);
        row.createCell(44).setCellFormula("L" + excelRow + "-U" + excelRow + "-AJ" + excelRow);
        row.createCell(45).setCellFormula("M" + excelRow + "-W" + excelRow + "-AK" + excelRow);
        row.createCell(46).setCellValue(risk);
    }
}
