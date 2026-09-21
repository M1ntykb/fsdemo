package com.fsdemo.system;

import com.fsdemo.common.ApiResult;
import com.fsdemo.system.vo.RouterVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system/menu")
@RequiredArgsConstructor
public class SysMenuController {

    private final SysMenuService menuService;

    @GetMapping("/getRouters")
    public ApiResult<List<RouterVo>> getRouters() {
        return ApiResult.ok(menuService.buildRoutersForCurrentUser());
    }
}