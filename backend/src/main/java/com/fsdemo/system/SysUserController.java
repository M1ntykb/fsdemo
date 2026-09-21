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
@RequestMapping("/api/system/user")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService userService;

    @SaCheckPermission("system:user:list")
    @GetMapping("/list")
    public ApiResult<Map<String, Object>> list(
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String nickName,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) String status
    ) {
        return ApiResult.ok(userService.list(userName, nickName, deptId, status));
    }

    @GetMapping("/{userId}")
    public ApiResult<Map<String, Object>> get(@PathVariable Long userId) {
        return ApiResult.ok(userService.get(userId));
    }

    @SaCheckPermission("system:user:add")
    @PostMapping
    public ApiResult<Void> add(@RequestBody SysUserService.UserWrite user) {
        userService.add(user);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:user:edit")
    @PutMapping
    public ApiResult<Void> edit(@RequestBody SysUserService.UserWrite user) {
        userService.edit(user);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/{userId}")
    public ApiResult<Void> remove(@PathVariable Long userId) {
        userService.remove(userId);
        return ApiResult.ok(null);
    }

    @SaCheckPermission("system:user:resetPwd")
    @PutMapping("/resetPwd")
    public ApiResult<Void> resetPwd(@RequestBody SysUserService.UserWrite user) {
        userService.resetPwd(user.getUserId(), user.getPassword());
        return ApiResult.ok(null);
    }
}
