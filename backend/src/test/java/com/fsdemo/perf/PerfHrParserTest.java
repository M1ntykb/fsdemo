package com.fsdemo.perf;

import com.fsdemo.system.SysDept;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfHrParserTest {

    @Test
    void splitRowsAndSingleValueAndUnmatchedName() throws Exception {
        byte[] bytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var split = workbook.createSheet("2026年示例单位甲考核表-会审稿");
            split.createRow(1).createCell(0).setCellValue("经营者");
            split.getRow(1).createCell(1).setCellValue(3);
            split.createRow(2).createCell(0).setCellValue("员工");
            split.getRow(2).createCell(1).setCellValue(5);
            split.createRow(3).createCell(0).setCellValue("合计");
            split.getRow(3).createCell(1).setCellValue(8);
            var single = workbook.createSheet("示例单位戊");
            single.createRow(0).createCell(0).setCellValue("考核人数");
            single.getRow(0).createCell(1).setCellValue("28.8");
            var missed = workbook.createSheet("不会对上的表");
            missed.createRow(0).createCell(0).setCellValue("经营者");
            missed.getRow(0).createCell(1).setCellValue(1);
            missed.createRow(1).createCell(0).setCellValue("员工");
            missed.getRow(1).createCell(1).setCellValue(2);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            bytes = out.toByteArray();
        }
        SysDept matched = dept(21L, "示例单位甲");
        SysDept other = dept(22L, "示例单位乙");
        PerfHrParser.WorkbookDraft draft = PerfHrParser.parse(bytes, "示例考核.xlsx", List.of(matched, other));
        assertEquals(2026, draft.detectedYear());
        assertEquals(3, draft.sheets().size());
        PerfHrParser.SheetDraft first = draft.sheets().get(0);
        assertTrue(first.matched());
        assertEquals(21L, first.orgId());
        assertEquals(PerfHrParser.SPLIT, first.kind());
        assertEquals(0, new BigDecimal("3").compareTo(first.operatorCount()));
        assertEquals(0, new BigDecimal("5").compareTo(first.employeeCount()));
        PerfHrParser.SheetDraft second = draft.sheets().get(1);
        assertFalse(second.matched());
        assertEquals(PerfHrParser.SINGLE, second.kind());
        assertEquals(0, new BigDecimal("28.8").compareTo(second.total()));
        assertNull(second.operatorCount());
        assertFalse(draft.sheets().get(2).matched());
        assertEquals("示例单位戊", draft.sheets().get(1).normalizedName());
    }

    @Test
    void rejectsNonExcelBytes() {
        assertThrows(IllegalArgumentException.class, () -> PerfHrParser.parse(new byte[] {1, 2, 3}, "note.pdf", List.of()));
    }

    private static SysDept dept(long id, String name) {
        SysDept dept = new SysDept();
        dept.setDeptId(id);
        dept.setDeptName(name);
        dept.setFillable(1);
        return dept;
    }
}
