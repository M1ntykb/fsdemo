package com.fsdemo.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysRoleService {

    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final AuthService authService;

    public Map<String, Object> list(String roleName, String roleKey, String status) {
        authService.requireFullAccess();
        LambdaQueryWrapper<SysRole> q = new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getRoleSort);
        if (roleName != null && !roleName.isBlank()) {
            q.like(SysRole::getRoleName, roleName.trim());
        }
        if (roleKey != null && !roleKey.isBlank()) {
            q.eq(SysRole::getRoleKey, roleKey.trim());
        }
        if (status != null && !status.isBlank()) {
            q.eq(SysRole::getStatus, status);
        }
        List<SysRole> rows = roleMapper.selectList(q);
        return Map.of("rows", rows, "total", rows.size());
    }

    public SysRole get(Long roleId) {
        authService.requireFullAccess();
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        return role;
    }

    @Transactional
    public void add(SysRole incoming) {
        authService.requireFullAccess();
        validate(incoming, null);
        incoming.setRoleId(nextId());
        incoming.setStatus(incoming.getStatus() == null ? "0" : incoming.getStatus());
        incoming.setDataScope(normalizeScope(incoming.getRoleKey(), incoming.getDataScope()));
        if (incoming.getRoleSort() == null) {
            incoming.setRoleSort(99);
        }
        roleMapper.insert(incoming);
    }

    @Transactional
    public void edit(SysRole incoming) {
        authService.requireFullAccess();
        SysRole current = get(incoming.getRoleId());
        validate(incoming, incoming.getRoleId());
        current.setRoleName(incoming.getRoleName().trim());
        current.setRoleKey(incoming.getRoleKey().trim());
        current.setRoleSort(incoming.getRoleSort());
        current.setDataScope(normalizeScope(incoming.getRoleKey(), incoming.getDataScope()));
        current.setStatus(incoming.getStatus());
        current.setRemark(incoming.getRemark());
        roleMapper.updateById(current);
    }

    @Transactional
    public void remove(Long roleId) {
        authService.requireFullAccess();
        if (roleId != null && roleId <= 9) {
            throw new IllegalArgumentException("预置角色不允许删除");
        }
        Long used = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, roleId));
        if (used != null && used > 0) {
            throw new IllegalArgumentException("角色已分配用户，不允许删除");
        }
        roleMapper.deleteById(roleId);
    }

    private void validate(SysRole incoming, Long excludeId) {
        if (incoming.getRoleName() == null || incoming.getRoleName().isBlank()) {
            throw new IllegalArgumentException("角色名称不能为空");
        }
        if (incoming.getRoleKey() == null || incoming.getRoleKey().isBlank()) {
            throw new IllegalArgumentException("权限字符不能为空");
        }
        try {
            RoleCode.valueOf(incoming.getRoleKey().trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("权限字符须为系统角色编码");
        }
        LambdaQueryWrapper<SysRole> q = new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleKey, incoming.getRoleKey().trim());
        if (excludeId != null) {
            q.ne(SysRole::getRoleId, excludeId);
        }
        if (roleMapper.selectCount(q) > 0) {
            throw new IllegalArgumentException("权限字符已存在");
        }
    }

    private static String normalizeScope(String roleKey, String dataScope) {
        RoleCode code = RoleCode.valueOf(roleKey.trim());
        if (code.isOrgScoped()) {
            return "3";
        }
        return dataScope == null || dataScope.isBlank() ? "1" : dataScope;
    }

    private long nextId() {
        List<SysRole> all = roleMapper.selectList(null);
        return all.stream().mapToLong(SysRole::getRoleId).max().orElse(0L) + 1;
    }
}
