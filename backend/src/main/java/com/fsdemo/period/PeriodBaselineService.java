package com.fsdemo.period;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.sheet.FsSheet;
import com.fsdemo.sheet.FsSheetMapper;
import com.fsdemo.sheet.SheetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 初稿通过时记下这一版。再次提交只列出相对底稿改过的格子。
 */
@Service
@RequiredArgsConstructor
public class PeriodBaselineService {

    private static final int MAX_CHANGES = 40;
    private static final String[] FIELDS = {
            "partyA", "projectName", "contractAmt", "completedOutput", "priorSettled", "outputVat",
            "settleStatus", "settlePrior", "settleCurrent", "currentVat", "profit", "arPart",
            "prepay", "constSite", "prepaid", "revolving", "offBookPay", "estCost"
    };
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("partyA", "甲方名称"),
            Map.entry("projectName", "工程名称"),
            Map.entry("contractAmt", "合同价款"),
            Map.entry("completedOutput", "已完工产值"),
            Map.entry("priorSettled", "往年已结算收入"),
            Map.entry("outputVat", "销项税总额"),
            Map.entry("settleStatus", "决算情况"),
            Map.entry("settlePrior", "结算往年收入"),
            Map.entry("settleCurrent", "结算当年收入"),
            Map.entry("currentVat", "当年销项税额"),
            Map.entry("profit", "利润"),
            Map.entry("arPart", "其中：应收账款"),
            Map.entry("prepay", "预收账款"),
            Map.entry("constSite", "工程施工余额"),
            Map.entry("prepaid", "预付账款"),
            Map.entry("revolving", "周转金"),
            Map.entry("offBookPay", "账外应付"),
            Map.entry("estCost", "预计成本")
    );

    private final FsPeriodBaselineMapper baselineMapper;
    private final FsSheetMapper sheetMapper;
    private final ObjectMapper objectMapper;

    public void rememberPassed(int year, int month, long orgId) {
        String json = currentJson(year, month, orgId);
        FsPeriodBaseline found = find(year, month, orgId);
        if (found == null) {
            FsPeriodBaseline created = new FsPeriodBaseline();
            created.setPeriodYear(year);
            created.setPeriodMonth(month);
            created.setOrgId(orgId);
            created.setDataJson(json);
            created.setUpdatedAt(LocalDateTime.now());
            baselineMapper.insert(created);
            return;
        }
        found.setDataJson(json);
        found.setUpdatedAt(LocalDateTime.now());
        baselineMapper.updateById(found);
    }

    public void rememberIfAbsent(int year, int month, long orgId) {
        if (find(year, month, orgId) == null) {
            rememberPassed(year, month, orgId);
        }
    }

    public boolean hasBaseline(int year, int month, long orgId) {
        return find(year, month, orgId) != null;
    }

    public List<Map<String, Object>> changes(int year, int month, long orgId) {
        FsPeriodBaseline baseline = find(year, month, orgId);
        if (baseline == null) {
            return List.of();
        }
        return diff(readRows(baseline.getDataJson()), currentRows(year, month, orgId));
    }

    private FsPeriodBaseline find(int year, int month, long orgId) {
        return baselineMapper.selectOne(new LambdaQueryWrapper<FsPeriodBaseline>()
                .eq(FsPeriodBaseline::getPeriodYear, year)
                .eq(FsPeriodBaseline::getPeriodMonth, month)
                .eq(FsPeriodBaseline::getOrgId, orgId));
    }

    private String currentJson(int year, int month, long orgId) {
        try {
            return objectMapper.writeValueAsString(Map.of("rows", currentRows(year, month, orgId)));
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法保存初稿底稿");
        }
    }

    private List<Map<String, Object>> currentRows(int year, int month, long orgId) {
        String kind = orgId == SheetService.SUMMARY_ORG_ID ? SheetService.KIND_SUMMARY : SheetService.KIND_DETAIL;
        FsSheet sheet = sheetMapper.selectOne(new LambdaQueryWrapper<FsSheet>()
                .eq(FsSheet::getPeriodYear, year)
                .eq(FsSheet::getPeriodMonth, month)
                .eq(FsSheet::getOrgId, orgId)
                .eq(FsSheet::getKind, kind));
        if (sheet == null || sheet.getDataJson() == null) {
            return List.of();
        }
        return readRows(sheet.getDataJson());
    }

    private List<Map<String, Object>> readRows(String json) {
        try {
            Map<String, Object> payload = objectMapper.readValue(json, new TypeReference<>() {
            });
            Object rows = payload.get("rows");
            if (!(rows instanceof List<?> list)) {
                return List.of();
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        row.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                    out.add(row);
                }
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static List<Map<String, Object>> diff(List<Map<String, Object>> before, List<Map<String, Object>> after) {
        Map<String, Map<String, Object>> oldById = index(before);
        Map<String, Map<String, Object>> newById = index(after);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : after) {
            if (out.size() >= MAX_CHANGES) {
                break;
            }
            if (!tracked(row)) {
                continue;
            }
            String id = String.valueOf(row.getOrDefault("id", ""));
            Map<String, Object> old = oldById.get(id);
            if (old == null) {
                out.add(change(id, labelOf(row), "", "整行", "", "新增"));
                continue;
            }
            for (String field : FIELDS) {
                if (out.size() >= MAX_CHANGES) {
                    break;
                }
                if (!same(old.get(field), row.get(field))) {
                    out.add(change(id, labelOf(row), field, LABELS.getOrDefault(field, field), text(old.get(field)), text(row.get(field))));
                }
            }
        }
        for (Map.Entry<String, Map<String, Object>> entry : oldById.entrySet()) {
            if (out.size() >= MAX_CHANGES) {
                break;
            }
            if (!tracked(entry.getValue()) || newById.containsKey(entry.getKey())) {
                continue;
            }
            out.add(change(entry.getKey(), labelOf(entry.getValue()), "", "整行", "原有", "删除"));
        }
        return out;
    }

    private static Map<String, Object> change(
            String rowId,
            String rowLabel,
            String field,
            String fieldLabel,
            String before,
            String after
    ) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("rowId", rowId);
        item.put("rowLabel", rowLabel);
        item.put("field", field);
        item.put("fieldLabel", fieldLabel);
        item.put("before", before);
        item.put("after", after);
        return item;
    }

    private static boolean tracked(Map<String, Object> row) {
        Object kind = row.get("kind");
        if (kind == null) {
            return true;
        }
        String value = String.valueOf(kind);
        return "DATA".equals(value) || "UNIT".equals(value);
    }

    private static Map<String, Map<String, Object>> index(List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            if (!tracked(row)) {
                continue;
            }
            Object id = row.get("id");
            if (id != null) {
                map.put(String.valueOf(id), row);
            }
        }
        return map;
    }

    private static String labelOf(Map<String, Object> row) {
        Object party = row.get("partyA");
        if (!blank(party)) {
            return clip(party);
        }
        Object project = row.get("projectName");
        if (!blank(project)) {
            return clip(project);
        }
        return "未命名行";
    }

    private static boolean same(Object left, Object right) {
        if (blank(left)) {
            return blank(right);
        }
        if (blank(right)) {
            return false;
        }
        BigDecimal leftNumber = asNumber(left);
        BigDecimal rightNumber = asNumber(right);
        if (leftNumber != null && rightNumber != null) {
            return leftNumber.compareTo(rightNumber) == 0;
        }
        return String.valueOf(left).equals(String.valueOf(right));
    }

    private static boolean blank(Object value) {
        return value == null || String.valueOf(value).isBlank();
    }

    private static BigDecimal asNumber(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value).trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String text(Object value) {
        if (blank(value)) {
            return "";
        }
        BigDecimal number = asNumber(value);
        if (number != null) {
            return number.stripTrailingZeros().toPlainString();
        }
        return clip(value);
    }

    private static String clip(Object value) {
        String raw = String.valueOf(value).trim();
        return raw.length() <= 24 ? raw : raw.substring(0, 24);
    }
}
