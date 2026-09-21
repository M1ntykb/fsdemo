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

import java.util.Map;

@RestController
@RequestMapping("/api/system/role")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @SaCheckPermission("system:role:list")
    @GetMapping("/list")
    public ApiResult<Map<String, Object>> list(
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) String roleKey,
            @RequestParam(required = false) String status
    ) {
        return ApiResult.ok(roleService.list(roleName, roleKey, status));
    }

    @GetMapping("/{roleId}")
    public ApiResult<SysRole> get(@PathVariable Long roleId) {
        return ApiResult.ok(roleService.get(roleId));
    }

    @SaCheckPermission("system:role:add")
    @PostMapping
    public ApiResult<Void> add(@RequestBody SysRole role) {
        roleService.add(role);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:role:edit")
    @PutMapping
    public ApiResult<Void> edit(@RequestBody SysRole role) {
        roleService.edit(role);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:role:remove")
    @DeleteMapping("/{roleId}")
    public ApiResult<Void> remove(@PathVariable Long roleId) {
        roleService.remove(roleId);
        return ApiResult.ok(null);
    }
}
