package com.fsdemo.form;

import com.fsdemo.system.SysDept;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CleanupLinkTest {

    @Test
    void natureSplitsSelfAndCoop() {
        assertTrue(CleanupLink.matchesNature(CleanupCodes.SELF, "自营项目"));
        assertTrue(CleanupLink.matchesNature(CleanupCodes.SELF, null));
        assertTrue(CleanupLink.matchesNature(CleanupCodes.SELF, ""));
        assertFalse(CleanupLink.matchesNature(CleanupCodes.SELF, "合作项目"));
        assertTrue(CleanupLink.matchesNature(CleanupCodes.COOP, "合作项目"));
        assertFalse(CleanupLink.matchesNature(CleanupCodes.COOP, "自营项目"));
        assertTrue(CleanupLink.matchesNature(CleanupCodes.TICKET, "合作项目"));
        assertTrue(CleanupLink.matchesNature(CleanupCodes.TICKET, "自营项目"));
    }

    @Test
    void pullKeepsMonthlyAmountsAndOverlaysTicket() {
        SysDept org = new SysDept();
        org.setDeptName("示例填报单位");
        org.setRegion("国内");

        Map<String, Object> self = project("p-self", "示例工程一", "示例委托单位甲", "自营项目", 10);
        Map<String, Object> coop = project("p-coop", "示例合作工程", "示例委托单位乙", "合作项目", 20);

        Map<String, Object> existing = new LinkedHashMap<>();
        existing.put("projectId", "p-self");
        existing.put("col_17", 5);
        existing.put("col_14", "月表里的旧原因");

        Map<String, Object> ticket = new LinkedHashMap<>();
        ticket.put("projectId", "p-self");
        ticket.put("col_14", "示例形成原因");
        ticket.put("col_10", 8);

        List<Map<String, Object>> pulled = CleanupLink.pullMonthly(
                CleanupCodes.SELF,
                List.of(self, coop),
                List.of(existing),
                List.of(ticket),
                org
        );
        assertEquals(1, pulled.size());
        Map<String, Object> row = pulled.getFirst();
        assertEquals("p-self", row.get("projectId"));
        assertEquals("示例工程一", row.get("col_04"));
        assertEquals("示例填报单位", row.get("col_02"));
        assertEquals(5, row.get("col_17"));
        assertEquals("示例形成原因", row.get("col_14"));
        assertEquals(8, row.get("col_10"));
        assertEquals(1, row.get("col_01"));

        List<Map<String, Object>> coopRows = CleanupLink.pullMonthly(
                CleanupCodes.COOP,
                List.of(self, coop),
                List.of(),
                List.of(),
                org
        );
        assertEquals(1, coopRows.size());
        assertEquals("p-coop", coopRows.getFirst().get("projectId"));
    }

    @Test
    void alignTicketFollowsCatalogAndKeepsSlowFields() {
        SysDept org = new SysDept();
        org.setDeptName("示例填报单位");

        Map<String, Object> first = project("p1", "示例工程一", "示例委托单位甲", "自营项目", 10);
        Map<String, Object> second = project("p2", "示例工程二", "示例委托单位乙", "合作项目", 20);

        Map<String, Object> saved = new LinkedHashMap<>();
        saved.put("projectId", "p1");
        saved.put("col_15", "示例清理方案");

        List<Map<String, Object>> rows = CleanupLink.alignTicket(List.of(first, second), List.of(saved), org);
        assertEquals(2, rows.size());
        assertEquals("示例清理方案", rows.getFirst().get("col_15"));
        assertEquals("示例工程二", rows.get(1).get("col_04"));
    }

    @Test
    void overlayIdentityDoesNotDropMonthlyColumns() {
        SysDept org = new SysDept();
        org.setDeptName("示例填报单位乙");

        Map<String, Object> project = project("p1", "示例工程三", "示例委托单位丙", "自营项目", 30);
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("projectId", "p1");
        row.put("col_17", 3);
        rows.add(row);

        CleanupLink.overlayIdentity(rows, List.of(project), org);
        assertEquals("示例工程三", rows.getFirst().get("col_04"));
        assertEquals(3, rows.getFirst().get("col_17"));
        assertEquals("示例填报单位乙", rows.getFirst().get("col_05"));
    }

    private static Map<String, Object> project(
            String id,
            String name,
            String partyA,
            String nature,
            int amt
    ) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("projectName", name);
        row.put("partyA", partyA);
        row.put("projectNature", nature);
        row.put("contractAmt", amt);
        row.put("projectRegion", "示例市");
        return row;
    }
}
