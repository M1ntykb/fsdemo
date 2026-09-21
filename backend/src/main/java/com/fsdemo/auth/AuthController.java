package com.fsdemo.auth;

import com.fsdemo.common.ApiResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@RequestBody LoginRequest req) {
        return authService.login(req.getUsername(), req.getPassword());
    }

    
    @GetMapping("/getInfo")
    public ApiResult<Map<String, Object>> getInfo() {
        return ApiResult.ok(authService.getInfo());
    }

    @PutMapping("/password")
    public ApiResult<Void> changePassword(@RequestBody ChangePasswordRequest req) {
        authService.changePassword(req.getOldPassword(), req.getNewPassword());
        return ApiResult.ok(null);
    }

    @Data
    public static class LoginRequest {
        private String username;
        private String password;
    }

    @Data
    public static class ChangePasswordRequest {
        private String oldPassword;
        private String newPassword;
    }
}
