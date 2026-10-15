package com.fsdemo.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.audit.LoginGuardService;
import com.fsdemo.audit.OperLogService;
import com.fsdemo.common.ApiResult;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.common.satoken.LoginHelper;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import com.fsdemo.system.SysRole;
import com.fsdemo.system.SysRoleMapper;
import com.fsdemo.system.SysUser;
import com.fsdemo.system.SysUserMapper;
import com.fsdemo.system.SysUserRole;
import com.fsdemo.system.SysUserRoleMapper;
import com.fsdemo.trail.TrailService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysDeptMapper deptMapper;
    private final TrailService trailService;
    private final PasswordService passwordService;
    private final PermissionService permissionService;
    private final LoginGuardService loginGuardService;
    private final OperLogService operLogService;

    public ApiResult<Map<String, Object>> login(String username, String password) {
        String blocked = loginGuardService.rejection(username);
        if (blocked != null) {
            operLogService.recordRaw(username, null, null, "LOGIN_FAIL", "登录", null, null, null, blocked);
            return ApiResult.fail(401, blocked);
        }
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserName, username));
        if (user == null || !passwordService.matches(password, user.getPassword())) {
            String locked = loginGuardService.onFailure(username);
            String message = locked == null ? "用户名或密码错误" : locked;
            operLogService.recordRaw(username, null, null, "LOGIN_FAIL", "登录", null, null, null, message);
            return ApiResult.fail(401, message);
        }
        loginGuardService.onSuccess(username);
        if (!passwordService.isHashed(user.getPassword())) {
            user.setPassword(passwordService.encode(password));
            userMapper.updateById(user);
        }
        if ("1".equals(user.getStatus())) {
            return ApiResult.fail(403, "账号已停用");
        }
        SysRole role = primaryRole(user.getUserId());
        if (role == null) {
            return ApiResult.fail(403, "账号未分配角色");
        }
        RoleCode roleCode;
        try {
            roleCode = RoleCode.valueOf(role.getRoleKey());
        } catch (IllegalArgumentException ex) {
            return ApiResult.fail(403, "未知角色");
        }
        SysDept dept = deptMapper.selectById(user.getDeptId());
        String ip = clientIp();
        LocalDateTime now = LocalDateTime.now();
        user.setLoginIp(ip);
        user.setLoginDate(now);
        userMapper.updateById(user);

        LoginUser login = new LoginUser();
        login.setUserId(user.getUserId());
        login.setUsername(user.getUserName());
        login.setDisplayName(user.getNickName());
        login.setRoleCode(role.getRoleKey());
        login.setOrgId(user.getDeptId());
        login.setFullAccess(roleCode.isFullAccess());
        login.setLoginIp(ip);
        login.setLoginTime(now);
        login.setDeptName(dept == null ? null : dept.getDeptName());
        login.setPermissions(permissionService.resolvePermissions(user.getUserId(), login.isFullAccess()));
        LoginHelper.login(login);
        trailService.record(login, "LOGIN", null, null, login.getOrgId(), "登录", "登录成功", "SUCCESS");
        return ApiResult.ok(Map.of(
                "token", login.getToken(),
                "user", login
        ));
    }

    public LoginUser requireUser() {
        if (!StpUtil.isLogin()) {
            throw new UnauthorizedException();
        }
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null) {
            throw new UnauthorizedException();
        }
        return user;
    }

    
    public Map<String, Object> getInfo() {
        LoginUser user = requireUser();
        user.setPermissions(permissionService.resolvePermissions(user.getUserId(), user.isFullAccess()));
        cn.dev33.satoken.session.SaSession session = cn.dev33.satoken.stp.StpUtil.getTokenSession();
        if (session != null) {
            session.set(com.fsdemo.common.satoken.LoginHelper.LOGIN_USER_KEY, user);
        }
        return Map.of(
                "user", user,
                "roles", List.of(user.getRoleCode() == null ? "" : user.getRoleCode()),
                "permissions", user.getPermissions() == null ? List.of() : user.getPermissions()
        );
    }

    public void requireFullAccess() {
        if (!requireUser().isFullAccess()) {
            throw new ForbiddenException("仅机关财务可使用系统设置");
        }
    }

    public List<LoginUser> listOnline(String ipaddr, String userName) {
        requireFullAccess();
        List<String> keys = StpUtil.searchTokenValue("", 0, -1, false);
        List<LoginUser> out = new ArrayList<>();
        if (keys == null) {
            return out;
        }
        for (String key : keys) {
            String token = tokenFromSearchKey(key);
            if (StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) < -1) {
                continue;
            }
            LoginUser user = LoginHelper.getLoginUser(token);
            if (user == null) {
                continue;
            }
            if (ipaddr != null && !ipaddr.isBlank() && !ipaddr.equals(user.getLoginIp())) {
                continue;
            }
            if (userName != null && !userName.isBlank() && !userName.equals(user.getUsername())) {
                continue;
            }
            out.add(user);
        }
        out.sort((a, b) -> {
            if (a.getLoginTime() == null || b.getLoginTime() == null) {
                return 0;
            }
            return b.getLoginTime().compareTo(a.getLoginTime());
        });
        return out;
    }

    public void forceLogout(String tokenId) {
        requireFullAccess();
        try {
            StpUtil.kickoutByTokenValue(tokenId);
        } catch (NotLoginException ignored) {
            // 已失效的会话按成功处理
        }
    }

    public void evictUser(Long userId) {
        if (userId == null) {
            return;
        }
        StpUtil.logout(userId);
    }

    public void evictOtherSessions(Long userId, String keepToken) {
        List<String> tokens = StpUtil.getTokenValueListByLoginId(userId);
        if (tokens == null) {
            return;
        }
        for (String token : tokens) {
            if (keepToken != null && keepToken.equals(token)) {
                continue;
            }
            try {
                StpUtil.logoutByTokenValue(token);
            } catch (NotLoginException ignored) {
                // 并发下会话可能已失效
            }
        }
    }

    public void changePassword(String oldPassword, String newPassword) {
        LoginUser login = requireUser();
        passwordService.requireStrong(newPassword);
        SysUser user = userMapper.selectById(login.getUserId());
        if (user == null || !passwordService.matches(oldPassword, user.getPassword())) {
            throw new IllegalArgumentException("原密码不正确");
        }
        user.setPassword(passwordService.encode(newPassword));
        userMapper.updateById(user);
        evictOtherSessions(login.getUserId(), login.getToken());
        trailService.record(login, "CHANGE_PASSWORD", null, null, login.getOrgId(), "修改密码", "已修改登录密码", "SUCCESS");
    }

    public SysRole primaryRole(Long userId) {
        SysUserRole link = userRoleMapper.selectOne(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, userId)
                .last("LIMIT 1"));
        if (link == null) {
            return null;
        }
        return roleMapper.selectById(link.getRoleId());
    }

    private static String tokenFromSearchKey(String key) {
        int i = key.lastIndexOf(':');
        return i >= 0 ? key.substring(i + 1) : key;
    }

    private static String clientIp() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "";
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException() {
            super("未登录");
        }
    }
}
