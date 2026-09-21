package com.fsdemo.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fsdemo.common.ApiResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/dept")
@RequiredArgsConstructor
public class SysDeptController {

    private final SysDeptService deptService;

    @SaCheckPermission("system:dept:list")
    @GetMapping("/list")
    public ApiResult<List<SysDept>> list(
            @RequestParam(required = false) String deptName,
            @RequestParam(required = false) String status
    ) {
        return ApiResult.ok(deptService.list(deptName, status));
    }

    @GetMapping("/treeselect")
    public ApiResult<List<SysDept>> tree() {
        return ApiResult.ok(deptService.tree());
    }

    @GetMapping("/{deptId}")
    public ApiResult<SysDept> get(@PathVariable Long deptId) {
        return ApiResult.ok(deptService.get(deptId));
    }

    @SaCheckPermission("system:dept:add")
    @PostMapping
    public ApiResult<Void> add(@RequestBody SysDept dept) {
        deptService.add(dept);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:dept:edit")
    @PutMapping
    public ApiResult<Void> edit(@RequestBody SysDept dept) {
        deptService.edit(dept);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:dept:remove")
    @DeleteMapping("/{deptId}")
    public ApiResult<Void> remove(@PathVariable Long deptId) {
        deptService.remove(deptId);
        return ApiResult.ok(null);
    }
}
