package com.fsdemo.sheet;

import com.fsdemo.system.SysDept;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class XlsxOrgMatcherTest {

    @Test
    void matchesAliasedSheetToFillableDept() {
        SysDept guangdong = dept(24L, "广东");
        SysDept kancha = dept(21L, "勘察公司");
        List<SysDept> orgs = List.of(guangdong, kancha);
        assertEquals(24L, XlsxOrgMatcher.match("广州", "广东", orgs).getDeptId());
        assertEquals(21L, XlsxOrgMatcher.match("勘察", "勘察公司", orgs).getDeptId());
        assertNull(XlsxOrgMatcher.match("旧", "旧", orgs));
        SysDept sample = dept(30L, "示例单位甲");
        SysDept shorter = dept(31L, "示例单位");
        List<SysDept> named = List.of(shorter, sample);
        assertEquals(30L, XlsxOrgMatcher.match("示例单位甲工程公司", "示例单位甲工程公司", named).getDeptId());
    }

    private static SysDept dept(Long id, String name) {
        SysDept org = new SysDept();
        org.setDeptId(id);
        org.setDeptName(name);
        org.setFillable(1);
        return org;
    }
}
