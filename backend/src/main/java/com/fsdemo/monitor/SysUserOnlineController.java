package com.fsdemo.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ApiResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/monitor/online")
@RequiredArgsConstructor
public class SysUserOnlineController {

    private final AuthService authService;

    @SaCheckPermission("monitor:online:list")
    @GetMapping("/list")
    public ApiResult<Map<String, Object>> list(
            @RequestParam(required = false) String ipaddr,
            @RequestParam(required = false) String userName
    ) {
        List<LoginUser> rows = authService.listOnline(ipaddr, userName);
        return ApiResult.ok(Map.of("rows", rows, "total", rows.size()));
    }

    @SaCheckPermission("monitor:online:forceLogout")
    @DeleteMapping("/{tokenId}")
    public ApiResult<Void> forceLogout(@PathVariable String tokenId) {
        authService.forceLogout(tokenId);
        return ApiResult.ok(null);
    }
}
