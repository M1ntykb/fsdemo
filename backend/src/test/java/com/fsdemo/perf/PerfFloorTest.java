package com.fsdemo.perf;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerfFloorTest {

    @Test
    void overseasChiefAndStaffShowShortfallWithoutChangingPay() {
        FsPerfOrg org = new FsPerfOrg();
        org.setWagePool(new BigDecimal("100"));
        org.setHeadcountEmployee(new BigDecimal("2"));
        FsPerfOperator chief = person("CHIEF", "1", "30");
        FsPerfOperator deputy = person("DEPUTY", "0.75", "40");
        Map<String, Object> view = PerfFloor.view(PerfFormulas.OVERSEAS, org, List.of(chief, deputy));
        assertEquals(true, view.get("overseas"));
        assertEquals(2, view.get("shortCount"));
        assertEquals(0, new BigDecimal("30.0000").compareTo((BigDecimal) view.get("staffPool")));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) view.get("lines");
        assertEquals(0, new BigDecimal("10.0000").compareTo((BigDecimal) lines.get(0).get("shortfall")));
        assertEquals(0, new BigDecimal("0.0000").compareTo((BigDecimal) lines.get(1).get("shortfall")));
        assertEquals(0, new BigDecimal("5.0000").compareTo((BigDecimal) lines.get(2).get("shortfall")));
    }

    @Test
    void domesticSkipsFloor() {
        FsPerfOrg org = new FsPerfOrg();
        org.setWagePool(new BigDecimal("10"));
        Map<String, Object> view = PerfFloor.view(PerfFormulas.DOMESTIC, org, List.of(person("CHIEF", "1", "1")));
        assertEquals(false, view.get("overseas"));
        assertEquals(0, view.get("shortCount"));
    }

    private static FsPerfOperator person(String role, String share, String quota) {
        FsPerfOperator row = new FsPerfOperator();
        row.setPersonName("示例经营者");
        row.setRoleCode(role);
        row.setShareRatio(new BigDecimal(share));
        row.setQuota(new BigDecimal(quota));
        return row;
    }
}
