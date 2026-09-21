package com.fsdemo.form;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class CleanupTemplateSeeder implements ApplicationRunner {

    private final FsFormTemplateMapper templateMapper;
    private final ObjectMapper objectMapper;

    @Override
    public void run(ApplicationArguments args) {
        ensure(CleanupCodes.SELF, "未结算收入清理表（自营）", "未结算收入清理表（自营）", CleanupSchemas.monthlySelf());
        ensure(CleanupCodes.COOP, "未结算收入清理表（合作）", "未结算收入清理表（合作）", CleanupSchemas.monthlyCoop());
        ensure(CleanupCodes.TICKET, "未结算收入清理工单", "清理工单", CleanupSchemas.ticket());
    }

    private void ensure(String code, String name, String sourceSheet, FormSchema schema) {
        Long count = templateMapper.selectCount(new LambdaQueryWrapper<FsFormTemplate>()
                .eq(FsFormTemplate::getBizCode, code));
        if (count != null && count > 0) {
            return;
        }
        FormTemplateParser.sanitizeSchema(schema);
        FsFormTemplate row = new FsFormTemplate();
        row.setName(name);
        row.setSourceSheet(sourceSheet);
        row.setBizCode(code);
        try {
            row.setSchemaJson(objectMapper.writeValueAsString(schema));
        } catch (Exception ex) {
            throw new IllegalStateException("无法写入内置清理表模板");
        }
        row.setCreatedBy("system");
        row.setCreatedAt(LocalDateTime.now());
        row.setDelFlag(0);
        templateMapper.insert(row);
    }
}
