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
        return exact(sheetName, orgs);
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
