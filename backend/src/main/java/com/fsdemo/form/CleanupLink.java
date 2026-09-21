package com.fsdemo.form;

import com.fsdemo.system.SysDept;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class CleanupLink {

    private CleanupLink() {
    }

    static boolean matchesNature(String bizCode, Object projectNature) {
        String nature = projectNature == null ? "" : String.valueOf(projectNature);
        boolean coop = nature.contains("合作");
        if (CleanupCodes.COOP.equals(bizCode)) {
            return coop;
        }
        if (CleanupCodes.SELF.equals(bizCode)) {
            return !coop;
        }
        return CleanupCodes.TICKET.equals(bizCode);
    }

    static void applyProject(Map<String, Object> row, Map<String, Object> project, SysDept org) {
        Object id = project.get("id");
        if (id != null) {
            row.put("projectId", String.valueOf(id));
            row.put("id", String.valueOf(id));
        }
        row.put("kind", "DATA");
        if (org != null) {
            row.put("col_02", org.getDeptName());
            row.put("col_03", org.getRegion());
            row.put("col_05", org.getDeptName());
        }
        row.put("col_04", project.get("projectName"));
        row.put("col_06", project.get("partyA"));
        row.put("col_07", project.get("contractAmt"));
        row.put("col_08", project.get("projectRegion"));
    }

    static void applyTicket(Map<String, Object> row, Map<String, Object> ticket) {
        if (ticket == null) {
            return;
        }
        for (String key : CleanupSchemas.TICKET_KEYS) {
            if (ticket.get(key) != null) {
                row.put(key, ticket.get(key));
            }
        }
    }

    static Map<String, Object> newRow() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", UUID.randomUUID().toString());
        row.put("kind", "DATA");
        return row;
    }

    static List<Map<String, Object>> pullMonthly(
            String bizCode,
            List<Map<String, Object>> projects,
            List<Map<String, Object>> existingRows,
            List<Map<String, Object>> ticketRows,
            SysDept org
    ) {
        Map<String, Map<String, Object>> existing = indexByProject(existingRows);
        Map<String, Map<String, Object>> tickets = indexByProject(ticketRows);
        List<Map<String, Object>> out = new ArrayList<>();
        int seq = 1;
        for (Map<String, Object> project : projects == null ? List.<Map<String, Object>>of() : projects) {
            if (!matchesNature(bizCode, project.get("projectNature"))) {
                continue;
            }
            String pid = projectId(project);
            Map<String, Object> source = pid == null ? null : existing.get(pid);
            Map<String, Object> row = source == null ? newRow() : new LinkedHashMap<>(source);
            applyProject(row, project, org);
            applyTicket(row, pid == null ? null : tickets.get(pid));
            row.put("col_01", seq++);
            out.add(row);
        }
        return out;
    }

    static List<Map<String, Object>> alignTicket(
            List<Map<String, Object>> projects,
            List<Map<String, Object>> existingRows,
            SysDept org
    ) {
        Map<String, Map<String, Object>> existing = indexByProject(existingRows);
        List<Map<String, Object>> out = new ArrayList<>();
        int seq = 1;
        for (Map<String, Object> project : projects == null ? List.<Map<String, Object>>of() : projects) {
            String pid = projectId(project);
            Map<String, Object> source = pid == null ? null : existing.get(pid);
            Map<String, Object> row = source == null ? newRow() : new LinkedHashMap<>(source);
            applyProject(row, project, org);
            row.put("col_01", seq++);
            out.add(row);
        }
        return out;
    }

    static void overlayIdentity(
            List<Map<String, Object>> rows,
            List<Map<String, Object>> projects,
            SysDept org
    ) {
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> project : projects == null ? List.<Map<String, Object>>of() : projects) {
            String pid = projectId(project);
            if (pid != null) {
                byId.put(pid, project);
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            if (row == null || "TOTAL".equals(row.get("kind"))) {
                continue;
            }
            Object pid = row.get("projectId");
            if (pid == null) {
                continue;
            }
            Map<String, Object> project = byId.get(String.valueOf(pid));
            if (project == null) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>(row);
            applyProject(copy, project, org);
            rows.set(i, copy);
        }
    }

    static Map<String, Map<String, Object>> indexByProject(List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            if (row == null || "TOTAL".equals(row.get("kind"))) {
                continue;
            }
            Object id = row.get("projectId");
            if (id == null) {
                id = row.get("id");
            }
            if (id != null) {
                map.putIfAbsent(String.valueOf(id), row);
            }
        }
        return map;
    }

    private static String projectId(Map<String, Object> project) {
        Object id = project.get("id");
        return id == null ? null : String.valueOf(id);
    }
}
