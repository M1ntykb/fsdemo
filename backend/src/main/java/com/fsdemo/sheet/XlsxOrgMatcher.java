package com.fsdemo.sheet;

import com.fsdemo.system.SysDept;

import java.util.List;

public final class XlsxOrgMatcher {

    private XlsxOrgMatcher() {
    }

    public static SysDept match(String sheetName, String resolvedName, List<SysDept> orgs) {
        if (orgs == null || orgs.isEmpty()) {
            return null;
        }
        SysDept byResolved = exact(resolvedName, orgs);
        if (byResolved != null) {
            return byResolved;
        }
        SysDept bySheet = exact(sheetName, orgs);
        if (bySheet != null) {
            return bySheet;
        }
        return longestContained(resolvedName, orgs);
    }

    private static SysDept longestContained(String name, List<SysDept> orgs) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String trimmed = name.trim();
        SysDept best = null;
        int bestLen = 1;
        for (SysDept org : orgs) {
            String dept = org.getDeptName() == null ? "" : org.getDeptName().trim();
            if (dept.length() <= bestLen || !trimmed.contains(dept)) {
                continue;
            }
            best = org;
            bestLen = dept.length();
        }
        return best;
    }

    private static SysDept exact(String name, List<SysDept> orgs) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String trimmed = name.trim();
        for (SysDept org : orgs) {
            if (org.getDeptName() != null && trimmed.equals(org.getDeptName().trim())) {
                return org;
            }
        }
        return null;
    }
}
