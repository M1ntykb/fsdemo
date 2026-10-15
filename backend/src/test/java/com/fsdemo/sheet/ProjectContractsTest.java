package com.fsdemo.sheet;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectContractsTest {

    @Test
    void overlayCopiesOnlyContractFields() {
        Map<String, Object> project = new HashMap<>();
        project.put("id", "p1");
        project.put("partyA", "示例委托单位甲");
        project.put("projectName", "示例勘察项目（虚构）");
        project.put("contractAmt", 120);
        project.put("settleCurrent", 99);
        project.put("contractNo", "YF-DEMO-001");
        project.put("projectNo", "2026-001");
        Map<String, Object> detail = new HashMap<>();
        detail.put("settleCurrent", 10);
        ProjectContracts.overlay(detail, project);
        assertEquals("p1", detail.get("projectId"));
        assertEquals("示例委托单位甲", detail.get("partyA"));
        assertEquals(120, detail.get("contractAmt"));
        assertEquals(10, detail.get("settleCurrent"));
        assertEquals("2026-001", detail.get("projectNo"));
        assertFalse(detail.containsKey("contractNo"));
        assertFalse(detail.containsKey("settleCurrent") && "99".equals(String.valueOf(detail.get("settleCurrent"))));
    }

    @Test
    void fictionalCatalogHasNoRealClientNames() {
        List<Map<String, Object>> rows = ProjectContracts.fictionalCatalog();
        assertEquals(2, rows.size());
        assertTrue(String.valueOf(rows.getFirst().get("partyA")).contains("示例"));
        assertTrue(String.valueOf(rows.getFirst().get("projectName")).contains("虚构"));
        assertTrue(ProjectContracts.isSampleRow(rows.getFirst()));
        Map<String, Object> real = new HashMap<>();
        real.put("projectName", "自建项目");
        real.put("partyA", "自建委托单位");
        assertFalse(ProjectContracts.isSampleRow(real));
    }
}
