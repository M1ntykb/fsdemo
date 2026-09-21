package com.fsdemo.form;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ApiResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/forms")
@RequiredArgsConstructor
public class FormController {

    private static final long MAX_BYTES = 15_000_000;

    private final FormService formService;
    private final AuthService authService;

    @SaCheckPermission("form:template:add")
    @PostMapping(value = "/templates/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<Map<String, Object>> preview(@RequestParam("file") MultipartFile file) {
        LoginUser user = authService.requireUser();
        authService.requireFullAccess();
        try {
            return ApiResult.ok(formService.preview(user, new ByteArrayInputStream(readFile(file))));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("预览失败");
        }
    }

    @GetMapping("/templates")
    public ApiResult<List<Map<String, Object>>> listTemplates() {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.listTemplates(user));
    }

    @GetMapping("/templates/by-code/{code}")
    public ApiResult<Map<String, Object>> getTemplateByCode(@PathVariable String code) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.getTemplateByCode(user, code));
    }

    @GetMapping("/templates/{id}")
    public ApiResult<Map<String, Object>> getTemplate(@PathVariable Long id) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.getTemplate(user, id));
    }

    @SaCheckPermission("form:template:add")
    @PostMapping("/templates")
    public ApiResult<Map<String, Object>> createTemplate(@RequestBody TemplateRequest req) {
        LoginUser user = authService.requireUser();
        authService.requireFullAccess();
        return ApiResult.ok(formService.createTemplate(user, req.getName(), req.getSourceSheet(), req.getSchema()));
    }

    @SaCheckPermission("form:template:edit")
    @PutMapping("/templates/{id}")
    public ApiResult<Map<String, Object>> updateTemplate(@PathVariable Long id, @RequestBody TemplateRequest req) {
        LoginUser user = authService.requireUser();
        authService.requireFullAccess();
        return ApiResult.ok(formService.updateTemplate(user, id, req.getName(), req.getSchema()));
    }

    @SaCheckPermission("form:template:remove")
    @DeleteMapping("/templates/{id}")
    public ApiResult<Void> deleteTemplate(@PathVariable Long id) {
        LoginUser user = authService.requireUser();
        authService.requireFullAccess();
        formService.deleteTemplate(user, id);
        return ApiResult.ok(null);
    }

    @GetMapping("/sheets")
    public ApiResult<Map<String, Object>> getSheet(
            @RequestParam Long templateId,
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam Long orgId
    ) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.getSheet(user, templateId, year, month, orgId));
    }

    @PostMapping("/sheets")
    public ApiResult<Map<String, Object>> saveSheet(@RequestBody SheetRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.saveSheet(
                user, req.getTemplateId(), req.getYear(), req.getMonth(), req.getOrgId(), req.getRows(), req.getMeta()));
    }

    @PostMapping("/sheets/calculate")
    public ApiResult<Map<String, Object>> calculate(@RequestBody SheetRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.calculate(
                user, req.getTemplateId(), req.getYear(), req.getMonth(), req.getOrgId(), req.getRows(), req.getMeta()));
    }

    @PostMapping("/sheets/pull-projects")
    public ApiResult<Map<String, Object>> pullProjects(@RequestBody PullRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.pullFromProjects(
                user, req.getBizCode(), req.getYear(), req.getMonth(), req.getOrgId()));
    }


    @PostMapping("/sheets/new-month")
    public ApiResult<Map<String, Object>> newMonth(@RequestBody SheetRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.newMonthFromPrev(
                user, req.getTemplateId(), req.getYear(), req.getMonth(), req.getOrgId()));
    }

    @GetMapping("/sheets/periods")
    public ApiResult<List<Map<String, Object>>> listPeriods(
            @RequestParam Long templateId,
            @RequestParam Long orgId
    ) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(formService.listPeriods(user, templateId, orgId));
    }

    @PostMapping(value = "/sheets/import-xlsx", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<Map<String, Object>> importXlsx(
            @RequestParam Long templateId,
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam Long orgId,
            @RequestParam("file") MultipartFile file
    ) {
        LoginUser user = authService.requireUser();
        try {
            return ApiResult.ok(formService.importXls(
                    user, templateId, year, month, orgId, new ByteArrayInputStream(readFile(file))));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("导入失败");
        }
    }

    @GetMapping("/sheets/export")
    public ResponseEntity<byte[]> export(
            @RequestParam Long templateId,
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam Long orgId
    ) {
        LoginUser user = authService.requireUser();
        byte[] body = formService.exportXlsx(user, templateId, year, month, orgId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=dynamic-form.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }

    private static byte[] readFile(MultipartFile file) throws IOException {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx") && !name.endsWith(".xls")) {
            throw new IllegalArgumentException("只接受 xls 或 xlsx");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("文件不能超过 15MB");
        }
        return file.getBytes();
    }

    @Data
    public static class TemplateRequest {
        private String name;
        private String sourceSheet;
        private FormSchema schema;
    }

    @Data
    public static class SheetRequest {
        private Long templateId;
        private int year;
        private int month;
        private Long orgId;
        private List<Map<String, Object>> rows;
        private Map<String, Object> meta;
    }

    @Data
    public static class PullRequest {
        private String bizCode;
        private int year;
        private int month;
        private Long orgId;
    }
}
