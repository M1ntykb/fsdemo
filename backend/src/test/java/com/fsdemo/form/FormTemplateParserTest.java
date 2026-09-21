package com.fsdemo.form;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormTemplateParserTest {

    @Test
    void ziyingSampleRecognizesPairsAndKoujue() throws Exception {
        byte[] bytes = FormSampleWorkbooks.ziyingBytes();
        Path fixture = Path.of("src/test/resources/form/ziying-sample.xlsx");
        if (!Files.exists(fixture)) {
            Files.createDirectories(fixture.getParent());
            Files.write(fixture, bytes);
        }
        List<FormTemplateParser.ParsedSheet> sheets = FormTemplateParser.parseWorkbook(new ByteArrayInputStream(bytes));
        FormTemplateParser.ParsedSheet skip = byName(sheets, "Sheet1");
        assertTrue(skip.skipped());

        FormTemplateParser.ParsedSheet ziying = byName(sheets, "未结算收入清理表（自营）");
        assertFalse(ziying.skipped());
        assertNotNull(ziying.schema());
        assertTrue(ziying.schema().getTitle().contains("未结算收入清理表"));
        assertEquals("万元", ziying.schema().getUnit());
        assertEquals("填报单位", ziying.schema().getMeta().getFirst().getLabel());

        List<FormColumn> cols = ziying.schema().getColumns();
        assertTrue(cols.size() >= 40, cols.stream().map(c -> c.getExcelIndex() + ":" + c.getGroup() + "/" + c.getLabel() + "=" + c.getFormula()).toList().toString());
        assertEquals("序号", col(cols, 1).getLabel());
        assertEquals("项目名称", col(cols, 4).getLabel());
        assertEquals("小计", col(cols, 9).getLabel());
        assertEquals("sum(col_10,col_11,col_12,col_13)", col(cols, 9).getFormula());
        assertEquals("col_17+col_19+col_21+col_23", col(cols, 16).getFormula());
        assertTrue(col(cols, 18).getLabel().contains("清理方式"));
        assertTrue(col(cols, 26).getLabel().contains("清理方式"));
        assertTrue(col(cols, 25).getGroup().contains("本月清理"));
        assertEquals("col_10-col_17", col(cols, 34).getFormula());
        assertEquals("col_09-col_16-col_33", col(cols, 42).getFormula());
        assertTrue(col(cols, 18).getOptions().contains("实际收款"));
        assertTrue(col(cols, 47).getOptions().contains("中风险"));

        List<Map<String, Object>> data = ziying.rows().stream()
                .filter(r -> "DATA".equals(r.get("kind")))
                .toList();
        assertEquals(2, data.size());
        assertEquals("示例委托单位甲", data.getFirst().get("col_06"));
        assertEquals("示例工程一", data.getFirst().get("col_04"));

        List<Map<String, Object>> calculated = FormFormulaEngine.applySheet(data, cols);
        Map<String, Object> first = calculated.getFirst();
        assertEquals(0, new java.math.BigDecimal("30").compareTo(
                FormFormulaEngine.num(first.get("col_09"))));
        assertEquals(0, new java.math.BigDecimal("5").compareTo(
                FormFormulaEngine.num(first.get("col_16"))));
        assertEquals(0, new java.math.BigDecimal("5").compareTo(
                FormFormulaEngine.num(first.get("col_34"))));
        assertEquals(0, new java.math.BigDecimal("0").compareTo(
                FormFormulaEngine.num(first.get("col_42"))));
        assertEquals("TOTAL", calculated.getLast().get("kind"));
    }

    @Test
    void convertFormulaRejectsOtherRows() {
        assertNull(FormTemplateParser.convertFormula("SUM(J7:M8)", 7));
        assertEquals("col_10-col_17", FormTemplateParser.convertFormula("J7-Q7", 7));
    }

    private static FormTemplateParser.ParsedSheet byName(List<FormTemplateParser.ParsedSheet> sheets, String name) {
        return sheets.stream().filter(s -> name.equals(s.sheetName())).findFirst().orElseThrow();
    }

    private static FormColumn col(List<FormColumn> columns, int excelIndex) {
        return columns.stream().filter(c -> c.getExcelIndex() == excelIndex).findFirst().orElseThrow();
    }
}
