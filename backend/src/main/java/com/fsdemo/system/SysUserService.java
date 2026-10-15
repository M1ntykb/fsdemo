package com.fsdemo.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.PasswordService;
import com.fsdemo.auth.RoleCode;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysUserService {

    private final SysUserMapper userMapper;
    private final SysDeptMapper deptMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final AuthService authService;
    private final PasswordService passwordService;

    public Map<String, Object> list(String userName, String nickName, Long deptId, String status) {
        authService.requireFullAccess();
        LambdaQueryWrapper<SysUser> q = new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getUserId);
        if (userName != null && !userName.isBlank()) {
            q.like(SysUser::getUserName, userName.trim());
        }
        if (nickName != null && !nickName.isBlank()) {
            q.like(SysUser::getNickName, nickName.trim());
        }
        if (deptId != null) {
            q.eq(SysUser::getDeptId, deptId);
        }
        if (status != null && !status.isBlank()) {
            q.eq(SysUser::getStatus, status);
        }
        List<SysUser> users = userMapper.selectList(q);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysUser user : users) {
            rows.add(toView(user));
        }
        return Map.of("rows", rows, "total", rows.size());
    }

    public Map<String, Object> get(Long userId) {
        authService.requireFullAccess();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("roles", roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getRoleSort)));
        if (userId != null && userId > 0) {
            SysUser user = userMapper.selectById(userId);
            if (user == null) {
                throw new IllegalArgumentException("用户不存在");
            }
            view.put("user", toView(user));
        }
        return view;
    }

    @Transactional
    public void add(UserWrite incoming) {
        authService.requireFullAccess();
        validate(incoming, true);
        SysUser user = new SysUser();
        user.setUserId(nextId());
        apply(user, incoming);
        userMapper.insert(user);
        bindRole(user.getUserId(), incoming.getRoleId());
    }

    @Transactional
    public void edit(UserWrite incoming) {
        authService.requireFullAccess();
        if (incoming.getUserId() == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        SysUser user = userMapper.selectById(incoming.getUserId());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        validate(incoming, false);
        apply(user, incoming);
        if (incoming.getPassword() != null && !incoming.getPassword().isBlank()) {
            passwordService.requireStrong(incoming.getPassword());
            user.setPassword(passwordService.encode(incoming.getPassword()));
        }
        userMapper.updateById(user);
        bindRole(user.getUserId(), incoming.getRoleId());
        if ("1".equals(user.getStatus())) {
            authService.evictUser(user.getUserId());
        }
    }

    @Transactional
    public void remove(Long userId) {
        authService.requireFullAccess();
        if (userId == 1L) {
            throw new IllegalArgumentException("不允许删除默认会计账号");
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        userMapper.deleteById(userId);
        authService.evictUser(userId);
    }

    @Transactional
    public void resetPwd(Long userId, String password) {
        authService.requireFullAccess();
        passwordService.requireStrong(password);
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        user.setPassword(passwordService.encode(password));
        userMapper.updateById(user);
        authService.evictUser(userId);
    }

    private void apply(SysUser user, UserWrite incoming) {
        user.setDeptId(incoming.getDeptId());
        user.setUserName(incoming.getUserName().trim());
        user.setNickName(incoming.getNickName().trim());
        if (user.getPassword() == null) {
            passwordService.requireStrong(incoming.getPassword());
            user.setPassword(passwordService.encode(incoming.getPassword()));
        }
        user.setStatus(incoming.getStatus() == null ? "0" : incoming.getStatus());
        user.setRemark(incoming.getRemark());
    }

    private void validate(UserWrite incoming, boolean creating) {
        if (incoming.getUserName() == null || incoming.getUserName().isBlank()) {
            throw new IllegalArgumentException("账号不能为空");
        }
        if (incoming.getNickName() == null || incoming.getNickName().isBlank()) {
            throw new IllegalArgumentException("姓名不能为空");
        }
        if (incoming.getDeptId() == null) {
            throw new IllegalArgumentException("请选择部门");
        }
        if (deptMapper.selectById(incoming.getDeptId()) == null) {
            throw new IllegalArgumentException("部门不存在");
        }
        if (incoming.getRoleId() == null) {
            throw new IllegalArgumentException("请选择角色");
        }
        SysRole role = roleMapper.selectById(incoming.getRoleId());
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        try {
            RoleCode.valueOf(role.getRoleKey());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("未知角色");
        }
        if (creating) {
            passwordService.requireStrong(incoming.getPassword());
        }
        LambdaQueryWrapper<SysUser> q = new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, incoming.getUserName().trim());
        if (!creating) {
            q.ne(SysUser::getUserId, incoming.getUserId());
        }
        if (userMapper.selectCount(q) > 0) {
            throw new IllegalArgumentException("账号已存在");
        }
        if (RoleCode.valueOf(role.getRoleKey()).isOrgScoped()) {
            SysDept dept = deptMapper.selectById(incoming.getDeptId());
            if (dept.getFillable() == null || dept.getFillable() != 1) {
                throw new IllegalArgumentException("本单位角色必须挂到可填报的叶子部门");
            }
        }
    }

    private void bindRole(Long userId, Long roleId) {
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        SysUserRole link = new SysUserRole();
        link.setUserId(userId);
        link.setRoleId(roleId);
        userRoleMapper.insert(link);
    }

    private Map<String, Object> toView(SysUser user) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("userId", user.getUserId());
        row.put("deptId", user.getDeptId());
        SysDept dept = deptMapper.selectById(user.getDeptId());
        row.put("deptName", dept == null ? null : dept.getDeptName());
        row.put("userName", user.getUserName());
        row.put("nickName", user.getNickName());
        row.put("status", user.getStatus());
        row.put("loginIp", user.getLoginIp());
        row.put("loginDate", user.getLoginDate());
        row.put("remark", user.getRemark());
        SysRole role = authService.primaryRole(user.getUserId());
        row.put("roleId", role == null ? null : role.getRoleId());
        row.put("roleName", role == null ? null : role.getRoleName());
        row.put("roleKey", role == null ? null : role.getRoleKey());
        return row;
    }

    private long nextId() {
        List<SysUser> all = userMapper.selectList(null);
        return all.stream().mapToLong(SysUser::getUserId).max().orElse(0L) + 1;
    }

    @Data
    public static class UserWrite {
        private Long userId;
        private Long deptId;
        private String userName;
        private String nickName;
        private String password;
        private String status;
        private String remark;
        private Long roleId;
    }
}
