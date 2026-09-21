package com.fsdemo.form;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class CleanupSchemas {

    static final List<String> IDENTITY_KEYS = List.of(
            "col_02", "col_03", "col_04", "col_05", "col_06", "col_07", "col_08"
    );
    static final List<String> TICKET_KEYS = List.of(
            "col_10", "col_11", "col_12", "col_13", "col_14", "col_15", "col_39", "col_40", "col_47"
    );

    private static final Set<String> TICKET_KEEP = ticketKeep();

    private CleanupSchemas() {
    }

    static FormSchema monthlySelf() {
        FormSchema schema = parseZiying();
        schema.setTitle("未结算收入清理表（自营）");
        lockIdentity(schema);
        return schema;
    }

    static FormSchema monthlyCoop() {
        FormSchema schema = parseZiying();
        schema.setTitle("未结算收入清理表（合作）");
        lockIdentity(schema);
        return schema;
    }

    static FormSchema ticket() {
        FormSchema source = parseZiying();
        FormSchema schema = new FormSchema();
        schema.setTitle("未结算收入清理工单");
        schema.setUnit(source.getUnit());
        schema.setMeta(source.getMeta());
        List<FormColumn> columns = new ArrayList<>();
        for (FormColumn col : source.getColumns()) {
            if (TICKET_KEEP.contains(col.getKey())) {
                if (IDENTITY_KEYS.contains(col.getKey()) || "col_01".equals(col.getKey())) {
                    col.setEditable(false);
                }
                columns.add(col);
            }
        }
        schema.setColumns(columns);
        return schema;
    }

    private static FormSchema parseZiying() {
        try {
            List<FormTemplateParser.ParsedSheet> sheets = FormTemplateParser.parseWorkbook(
                    new ByteArrayInputStream(FormSampleWorkbooks.ziyingBytes()));
            for (FormTemplateParser.ParsedSheet sheet : sheets) {
                if (!sheet.skipped() && sheet.schema() != null) {
                    FormTemplateParser.sanitizeSchema(sheet.schema());
                    return sheet.schema();
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("无法生成清理表结构", ex);
        }
        throw new IllegalStateException("虚构自营样例未识别到表头");
    }

    private static void lockIdentity(FormSchema schema) {
        for (FormColumn col : schema.getColumns()) {
            if ("col_01".equals(col.getKey()) || IDENTITY_KEYS.contains(col.getKey())) {
                col.setEditable(false);
            }
        }
    }

    private static Set<String> ticketKeep() {
        LinkedHashSet<String> keys = new LinkedHashSet<>();
        keys.add("col_01");
        keys.addAll(IDENTITY_KEYS);
        keys.add("col_09");
        keys.addAll(TICKET_KEYS);
        return keys;
    }
}
