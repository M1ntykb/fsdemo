package com.fsdemo.period;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.perf.FsPerfOrg;
import com.fsdemo.perf.FsPerfOrgMapper;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import com.fsdemo.sheet.FsSheet;
import com.fsdemo.sheet.FsSheetMapper;
import com.fsdemo.sheet.SheetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 锁定时各留一份只读快照：月度汇总、全院总表。 */
@Service
@RequiredArgsConstructor
public class SnapshotService {

    public static final String SUMMARY = "SUMMARY";
    public static final String ROLLUP = "ROLLUP";

    private final FsLockSnapshotMapper snapshotMapper;
    private final FsSheetMapper sheetMapper;
    private final FsPerfOrgMapper orgMapper;
    private final SysDeptMapper deptMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public void captureMonth(LoginUser user, int year, int month) {
        String sourceNo = year + "-" + month + "-SUMMARY";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sourceNo", sourceNo);
        payload.put("year", year);
        payload.put("month", month);
        payload.put("rows", summaryRows(year, month));
        save(sourceNo, SUMMARY, year, month, SheetService.SUMMARY_ORG_ID, payload, user);
    }

    @Transactional
    public void captureYear(LoginUser user, int year) {
        String sourceNo = year + "-ROLLUP";
        List<Map<String, Object>> rows = new ArrayList<>();
        List<FsPerfOrg> orgs = orgMapper.selectList(new LambdaQueryWrapper<FsPerfOrg>()
                .eq(FsPerfOrg::getPeriodYear, year));
        for (FsPerfOrg org : orgs) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("orgId", org.getOrgId());
            row.put("cashIncome", org.getCashIncome());
            row.put("distributable", org.getDistributable());
            row.put("initialProfit", org.getInitialProfit());
            row.put("coverageRate", org.getCoverageRate());
            row.put("cashflowFactor", org.getCashflowFactor());
            row.put("adjustedDistributable", org.getAdjustedDistributable());
            row.put("managerDeduct", org.getManagerDeduct());
            row.put("perCapitaWage", org.getPerCapitaWage());
            row.put("payableWage", org.getPayableWage());
            rows.add(row);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sourceNo", sourceNo);
        payload.put("year", year);
        payload.put("rows", rows);
        save(sourceNo, ROLLUP, year, 0, 0L, payload, user);
    }

    public List<Map<String, Object>> list(LoginUser user) {
        if (!user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可查看锁定快照");
        }
        List<FsLockSnapshot> rows = snapshotMapper.selectList(new LambdaQueryWrapper<FsLockSnapshot>()
                .orderByDesc(FsLockSnapshot::getLockedAt)
                .last("LIMIT 30"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (FsLockSnapshot row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("sourceNo", row.getSourceNo());
            item.put("kind", row.getKind());
            item.put("year", row.getBizYear());
            item.put("month", row.getBizMonth());
            item.put("lockedBy", row.getLockedBy());
            item.put("lockedAt", row.getLockedAt());
            out.add(item);
        }
        return out;
    }

    public Map<String, Object> read(LoginUser user, int year, Integer month, String kind) {
        if (!user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可查看锁定快照");
        }
        String sourceNo = ROLLUP.equals(kind) ? year + "-ROLLUP" : year + "-" + month + "-SUMMARY";
        FsLockSnapshot found = snapshotMapper.selectOne(new LambdaQueryWrapper<FsLockSnapshot>()
                .eq(FsLockSnapshot::getSourceNo, sourceNo));
        if (found == null) {
            throw new IllegalArgumentException("还没有锁定快照");
        }
        try {
            Map<String, Object> body = objectMapper.readValue(found.getPayloadJson(), new com.fasterxml.jackson.core.type.TypeReference<>() {
            });
            if (ROLLUP.equals(found.getKind())) {
                body.put("rows", withOrgNames(body.get("rows")));
            }
            body.put("kind", found.getKind());
            body.put("lockedBy", found.getLockedBy());
            body.put("lockedAt", found.getLockedAt());
            return body;
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("锁定快照无法读取");
        }
    }

    private List<Map<String, Object>> withOrgNames(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            map.forEach((key, value) -> row.put(String.valueOf(key), value));
            Object orgId = row.get("orgId");
            if (orgId instanceof Number number) {
                SysDept dept = deptMapper.selectById(number.longValue());
                row.put("orgName", dept == null ? "" : dept.getDeptName());
            }
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, Object>> summaryRows(int year, int month) {
        FsSheet sheet = sheetMapper.selectOne(new LambdaQueryWrapper<FsSheet>()
                .eq(FsSheet::getPeriodYear, year)
                .eq(FsSheet::getPeriodMonth, month)
                .eq(FsSheet::getOrgId, SheetService.SUMMARY_ORG_ID)
                .eq(FsSheet::getKind, SheetService.KIND_SUMMARY));
        if (sheet == null || sheet.getDataJson() == null) {
            return List.of();
        }
        try {
            Map<String, Object> body = objectMapper.readValue(sheet.getDataJson(), new com.fasterxml.jackson.core.type.TypeReference<>() {
            });
            Object raw = body.get("rows");
            if (!(raw instanceof List<?> list)) {
                return List.of();
            }
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    map.forEach((k, v) -> row.put(String.valueOf(k), v));
                    rows.add(row);
                }
            }
            return rows;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void save(
            String sourceNo,
            String kind,
            int year,
            int month,
            long orgId,
            Map<String, Object> payload,
            LoginUser user
    ) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法写入锁定快照");
        }
        FsLockSnapshot found = snapshotMapper.selectOne(new LambdaQueryWrapper<FsLockSnapshot>()
                .eq(FsLockSnapshot::getSourceNo, sourceNo));
        if (found == null) {
            found = new FsLockSnapshot();
            found.setSourceNo(sourceNo);
            found.setKind(kind);
            found.setBizYear(year);
            found.setBizMonth(month);
            found.setOrgId(orgId);
        }
        found.setPayloadJson(json);
        found.setLockedBy(user.getUsername());
        found.setLockedAt(LocalDateTime.now());
        if (found.getId() == null) {
            snapshotMapper.insert(found);
        } else {
            snapshotMapper.updateById(found);
        }
    }
}
