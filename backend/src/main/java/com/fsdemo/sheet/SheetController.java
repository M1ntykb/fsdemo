package com.fsdemo.sheet;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ApiResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sheets")
@RequiredArgsConstructor
public class SheetController {

    private final SheetService sheetService;
    private final AuthService authService;

    @GetMapping
    public ApiResult<Map<String, Object>> get(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam Long orgId,
            @RequestParam String kind) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.getSheet(user, year, month, orgId, kind));
    }

    @PostMapping
    public ApiResult<Map<String, Object>> save(@RequestBody SaveRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.saveSheet(user, req.getYear(), req.getMonth(), req.getOrgId(), req.getKind(), req.getRows(), req.getExtraColumns()));
    }

    @PostMapping("/calculate")
    public ApiResult<Map<String, Object>> calculate(@RequestBody SaveRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.calculate(user, req.getYear(), req.getMonth(), req.getOrgId(), req.getKind(), req.getRows(), req.getExtraColumns()));
    }

    @GetMapping("/overview")
    public ApiResult<List<Map<String, Object>>> overview(@RequestParam int year, @RequestParam int month) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.overview(user, year, month));
    }

    @SaCheckPermission("workbench:sheet:newMonth")
    @PostMapping("/new-month")
    public ApiResult<Map<String, Object>> newMonth(@RequestBody PeriodRequest req) {
        LoginUser user = authService.requireUser();
        int copied = sheetService.openNewMonth(user, req.getYear(), req.getMonth());
        return ApiResult.ok(Map.of("copied", copied));
    }

    @PostMapping("/pull-projects")
    public ApiResult<Map<String, Object>> pullProjects(@RequestBody SaveRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.pullProjects(user, req.getYear(), req.getMonth(), req.getOrgId()));
    }

    @PostMapping("/import-prev")
    public ApiResult<Map<String, Object>> importPrev(@RequestBody SaveRequest req) {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.importPrevMonth(user, req.getYear(), req.getMonth(), req.getOrgId(), req.getKind()));
    }

    @GetMapping("/archives")
    public ApiResult<List<Map<String, Object>>> archives() {
        LoginUser user = authService.requireUser();
        return ApiResult.ok(sheetService.listArchives(user));
    }

    @PostMapping(value = "/archive-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<Map<String, Object>> archivePreview(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam("file") MultipartFile file
    ) {
        LoginUser user = authService.requireUser();
        try {
            return ApiResult.ok(sheetService.previewArchive(user, year, month, readXlsx(file)));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("预览失败");
        }
    }

    @SaCheckPermission("workbench:archive:import")
    @PostMapping(value = "/archive-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<Map<String, Object>> archiveImport(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam("file") MultipartFile file
    ) {
        LoginUser user = authService.requireUser();
        try {
            return ApiResult.ok(sheetService.importArchive(user, year, month, readXlsx(file)));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("归档失败");
        }
    }

    @PostMapping(value = "/import-xlsx", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResult<Map<String, Object>> importXlsx(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam Long orgId,
            @RequestParam("file") MultipartFile file
    ) {
        LoginUser user = authService.requireUser();
        try {
            return ApiResult.ok(sheetService.importXlsx(user, year, month, orgId, readXlsx(file)));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("导入失败");
        }
    }

    @GetMapping("/import-template")
    public ResponseEntity<byte[]> importTemplate() {
        authService.requireUser();
        try {
            byte[] body = XlsxDetailParser.templateBytes();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=unsettled-template.xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(body);
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法生成模板");
        }
    }

    private InputStream readXlsx(MultipartFile file) throws IOException {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx")) {
            throw new IllegalArgumentException("只接受 xlsx");
        }
        if (file.getSize() > 15_000_000) {
            throw new IllegalArgumentException("文件不能超过 15MB");
        }
        return file.getInputStream();
    }

    @Data
    public static class SaveRequest {
        private int year;
        private int month;
        private Long orgId;
        private String kind;
        private List<Map<String, Object>> rows;
        private List<Map<String, Object>> extraColumns;
    }

    @Data
    public static class PeriodRequest {
        private int year;
        private int month;
    }
}
