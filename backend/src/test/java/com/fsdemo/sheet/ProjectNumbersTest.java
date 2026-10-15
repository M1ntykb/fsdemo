package com.fsdemo.sheet;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectNumbersTest {

    @Test
    void numbersRestartEachYearAndKeepExisting() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(project("a", "示例工程甲", "2026-03-01", ""));
        rows.add(project("b", "示例工程乙", "2026-04-01", ""));
        rows.add(project("c", "示例工程丙", "2025-12-01", "2025-002"));
        rows.add(project("d", "示例工程丁", "", ""));
        Map<String, Object> sample = project("s", "示例勘察项目（虚构）", "2026-01-01", "");
        sample.put("contractNo", "YF-DEMO-009");
        rows.add(sample);
        Map<String, Object> blank = project("", "", "", "");
        blank.put("partyA", "");
        rows.add(blank);

        Map<String, Integer> linked = Map.of("d", 2024);
        assertTrue(ProjectNumbers.fill(rows, linked, 2026));

        assertEquals("2026-001", rows.get(0).get("projectNo"));
        assertEquals("2026-002", rows.get(1).get("projectNo"));
        assertEquals("2025-002", rows.get(2).get("projectNo"));
        assertEquals("2024-001", rows.get(3).get("projectNo"));
        assertFalse(rows.get(4).containsKey("projectNo"));
        assertFalse(rows.get(5).containsKey("projectNo"));
        assertFalse(ProjectNumbers.missing(rows));
    }

    @Test
    void nextSerialContinuesPastExisting() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(project("a", "示例工程甲", "2026-01-01", "2026-004"));
        rows.add(project("b", "示例工程乙", "", ""));
        assertTrue(ProjectNumbers.fill(rows, Map.of(), 2026));
        assertEquals("2026-004", rows.get(0).get("projectNo"));
        assertEquals("2026-005", rows.get(1).get("projectNo"));
    }

    @Test
    void signYearBeatsDetailYear() {
        Map<String, Object> row = project("a", "示例工程甲", "2025-06-01", "");
        assertEquals("2025", ProjectNumbers.yearOf(row, Map.of("a", 2026), 2024));
    }

    private static Map<String, Object> project(String id, String name, String signDate, String projectNo) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("kind", "DATA");
        row.put("projectName", name);
        row.put("partyA", "自建委托单位");
        row.put("signDate", signDate);
        if (!projectNo.isEmpty()) {
            row.put("projectNo", projectNo);
        }
        return row;
    }
}
