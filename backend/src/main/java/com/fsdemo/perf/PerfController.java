package com.fsdemo.perf;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.fsdemo.approval.ApprovalAction;
import com.fsdemo.approval.ApprovalCoordinator;
import com.fsdemo.approval.ApprovalRef;
import com.fsdemo.approval.ApprovalView;
import com.fsdemo.approval.FlowService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/perf")
@RequiredArgsConstructor
public class PerfController {

    private final PerfService perfService;
    private final PerfPeopleService peopleService;
    private final PerfHrService hrService;
    private final AuthService authService;
    private final ApprovalCoordinator approvals;
    private final FlowService flowService;

    @GetMapping("/assess")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> assess(@RequestParam int year, @RequestParam long orgId) {
        return ApiResult.ok(perfService.assess(authService.requireUser(), year, orgId));
    }

    @PostMapping("/assess/pull")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> pull(@RequestBody YearOrg body) {
        return ApiResult.ok(perfService.pull(authService.requireUser(), body.year, body.orgId));
    }

    @PostMapping("/assess/lines")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveLines(@RequestBody SaveLines body) {
        return ApiResult.ok(perfService.saveLines(authService.requireUser(), body.year, body.orgId, body.lines));
    }

    @PostMapping("/assess/calculate")
    @SaCheckPermission("perf:line:calc")
    public ApiResult<Map<String, Object>> calculate(@RequestBody YearOrg body) {
        return ApiResult.ok(perfService.calculate(authService.requireUser(), body.year, body.orgId));
    }

    @GetMapping("/cleanup-rate")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> cleanup(@RequestParam int year, @RequestParam long orgId) {
        return ApiResult.ok(perfService.cleanupRate(authService.requireUser(), year, orgId));
    }

    @GetMapping("/adjust")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> adjusts(@RequestParam int year, @RequestParam long orgId) {
        return ApiResult.ok(perfService.adjusts(authService.requireUser(), year, orgId));
    }

    @PostMapping("/adjust")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveAdjusts(@RequestBody SaveAdjusts body) {
        return ApiResult.ok(perfService.saveAdjusts(authService.requireUser(), body.year, body.orgId, body.rows));
    }

    @GetMapping("/year-param")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> yearParam(@RequestParam int year) {
        return ApiResult.ok(perfService.yearParam(authService.requireUser(), year));
    }

    @PostMapping("/year-param")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveYearParam(@RequestBody PerfService.YearParamForm body) {
        return ApiResult.ok(perfService.saveYearParam(authService.requireUser(), body));
    }

    @GetMapping("/rollup")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> rollup(@RequestParam int year) {
        return ApiResult.ok(perfService.rollup(authService.requireUser(), year));
    }

    @PostMapping("/rollup-note")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Void> saveRollupNote(@RequestBody RollupNote body) {
        perfService.saveRollupNote(authService.requireUser(), body.year, body.orgId, body.note);
        return ApiResult.ok(null);
    }

    @GetMapping("/rollup-candidates")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<List<Map<String, Object>>> rollupCandidates(@RequestParam int year) {
        return ApiResult.ok(perfService.rollupCandidates(authService.requireUser(), year));
    }

    @PostMapping("/rollup-row")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Void> saveRollupRow(@RequestBody PerfService.RollupRowForm body) {
        perfService.saveRollupRow(authService.requireUser(), body);
        return ApiResult.ok(null);
    }

    @DeleteMapping("/rollup-row")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Void> deleteRollupRow(@RequestParam int year, @RequestParam long orgId) {
        perfService.deleteRollupRow(authService.requireUser(), year, orgId);
        return ApiResult.ok(null);
    }

    @GetMapping("/annex")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> annex(
            @RequestParam int year,
            @RequestParam long orgId,
            @RequestParam String sheet) {
        return ApiResult.ok(perfService.annex(authService.requireUser(), year, orgId, sheet));
    }

    @PostMapping("/annex")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveAnnex(@RequestBody SaveAnnex body) {
        return ApiResult.ok(perfService.saveAnnex(
                authService.requireUser(), body.year, body.orgId, body.sheet, body.rows));
    }

    @PostMapping("/org")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveOrg(@RequestBody SaveOrg body) {
        return ApiResult.ok(perfService.saveOrg(authService.requireUser(), body.year, body.orgId, body.org));
    }

    @PostMapping("/operators")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveOperators(@RequestBody SaveOperators body) {
        return ApiResult.ok(perfService.saveOperators(authService.requireUser(), body.year, body.orgId, body.rows));
    }

    @GetMapping("/duty")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> duty(@RequestParam int year, @RequestParam int month, @RequestParam long orgId) {
        return ApiResult.ok(peopleService.duty(authService.requireUser(), year, month, orgId));
    }

    @PostMapping("/duty")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> saveDuty(@RequestBody PerfPeopleService.DutySave body) {
        return ApiResult.ok(perfService.saveDuty(authService.requireUser(), body));
    }

    @PostMapping(value = "/hr/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> previewHr(@RequestParam int year, @RequestParam("file") MultipartFile file) {
        return ApiResult.ok(hrService.preview(authService.requireUser(), year, file.getOriginalFilename(), readUpload(file)));
    }

    @PostMapping(value = "/hr/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> commitHr(
            @RequestParam("file") MultipartFile file,
            @RequestParam("confirm") String confirm
    ) {
        return ApiResult.ok(hrService.commit(authService.requireUser(), file.getOriginalFilename(), readUpload(file), confirm));
    }

    @GetMapping("/hr/batches")
    @SaCheckPermission("perf:line:list")
    public ApiResult<List<Map<String, Object>>> hrBatches(@RequestParam int year) {
        return ApiResult.ok(hrService.batches(authService.requireUser(), year));
    }

    @GetMapping("/hr/batches/{id}")
    @SaCheckPermission("perf:line:list")
    public ApiResult<Map<String, Object>> hrBatch(@PathVariable long id) {
        return ApiResult.ok(hrService.detail(authService.requireUser(), id));
    }

    @GetMapping("/hr/batches/{id}/file")
    @SaCheckPermission("perf:line:list")
    public ResponseEntity<byte[]> hrFile(@PathVariable long id) throws java.io.IOException {
        LoginUser user = authService.requireUser();
        var batch = hrService.detail(user, id);
        String name = String.valueOf(batch.get("fileName"));
        byte[] body = Files.readAllBytes(hrService.storedFile(hrService.requireBatch(id)));
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"hr-batch.xlsx\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(body);
    }

    @GetMapping("/awards")
    @SaCheckPermission("perf:award:list")
    public ApiResult<Map<String, Object>> awards(@RequestParam int year, @RequestParam long orgId) {
        return ApiResult.ok(perfService.awards(authService.requireUser(), year, orgId));
    }

    @PostMapping("/awards")
    @SaCheckPermission("perf:award:edit")
    public ApiResult<Map<String, Object>> saveAward(@RequestBody PerfService.AwardForm body) {
        return ApiResult.ok(perfService.saveAward(authService.requireUser(), body));
    }

    @DeleteMapping("/awards/{id}")
    @SaCheckPermission("perf:award:edit")
    public ApiResult<Map<String, Object>> deleteAward(@PathVariable long id) {
        return ApiResult.ok(perfService.deleteAward(authService.requireUser(), id));
    }

    @PostMapping("/year/submit")
    @SaCheckPermission("perf:line:edit")
    public ApiResult<Map<String, Object>> submitYear(@RequestBody YearOnly body) {
        return ApiResult.ok(perfService.submitYear(authService.requireUser(), body.year));
    }

    @PostMapping("/year/agree")
    @SaCheckPermission("workbench:period:agree")
    public ApiResult<Map<String, Object>> agreeYear(@RequestBody YearOnly body) {
        return ApiResult.ok(expectedYearAction(body, ApprovalAction.AGREE));
    }

    @PostMapping("/year/return")
    @SaCheckPermission("workbench:period:return")
    public ApiResult<Map<String, Object>> returnYear(@RequestBody YearOnly body) {
        return ApiResult.ok(expectedYearAction(body, ApprovalAction.RETURN));
    }

    @PostMapping("/year/lock")
    @SaCheckPermission("perf:year:lock")
    public ApiResult<Map<String, Object>> lock(@RequestBody YearOnly body) {
        return ApiResult.ok(expectedYearAction(body, ApprovalAction.COMPLETE));
    }

    @PostMapping("/year/withdraw")
    @SaCheckPermission(value = {"approval:withdraw", "perf:line:edit", "workbench:period:agree", "workbench:period:return"}, mode = SaMode.OR)
    public ApiResult<Map<String, Object>> withdrawYear(@RequestBody YearOnly body) {
        ApprovalView.Summary summary = approvals.compatibilityWithdrawExpected(authService.requireUser(),
                new ApprovalRef("YEAR", body.year, 0, 0), body.instanceId, body.taskId, body.version, body.comment);
        return ApiResult.ok(yearFlow(summary));
    }

    private Map<String, Object> expectedYearAction(YearOnly body, ApprovalAction action) {
        ApprovalView.Summary summary = approvals.compatibilityExpected(authService.requireUser(),
                new ApprovalRef("YEAR", body.year, 0, 0), body.instanceId, body.taskId, body.version,
                action, body.comment, null, null);
        return yearFlow(summary);
    }

    private Map<String, Object> yearFlow(ApprovalView.Summary summary) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", summary.year());
        view.put("status", summary.businessStatus());
        view.put("node", summary.currentNode());
        view.put("returnComment", flowService.latestReturn(FlowService.YEAR_LOCK, summary.year(), 0, 0L));
        return view;
    }

    private static byte[] readUpload(MultipartFile file) {
        try {
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("请上传 xls 或 xlsx");
            }
            if (file.getSize() > 15_000_000) {
                throw new IllegalArgumentException("文件不能超过 15MB");
            }
            return file.getBytes();
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法读取上传文件");
        }
    }

    @Data
    public static class YearOrg {
        private int year;
        private long orgId;
    }

    @Data
    public static class RollupNote {
        private int year;
        private long orgId;
        private String note;
    }

    @Data
    public static class YearOnly {
        private int year;
        private Long instanceId;
        private Long taskId;
        private Integer version;
        private String comment;
    }

    @Data
    public static class SaveLines {
        private int year;
        private long orgId;
        private List<PerfService.LineForm> lines;
    }

    @Data
    public static class SaveAnnex {
        private int year;
        private long orgId;
        private String sheet;
        private List<Map<String, Object>> rows;
    }

    @Data
    public static class SaveOrg {
        private int year;
        private long orgId;
        private PerfService.OrgForm org;
    }

    @Data
    public static class SaveOperators {
        private int year;
        private long orgId;
        private List<PerfPeopleService.OperatorForm> rows;
    }

    @Data
    public static class SaveAdjusts {
        private int year;
        private long orgId;
        private List<PerfService.AdjustForm> rows;
    }
}
