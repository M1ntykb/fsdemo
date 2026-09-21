package com.fsdemo.auth;

import com.fsdemo.system.SysMenuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PermissionService {

    private final SysMenuMapper menuMapper;

    /**
     * Resolve permission codes from sys_role_menu / sys_menu.
     * fullAccess still drives data-scope elsewhere; it no longer short-circuits to "*".
     */
    public List<String> resolvePermissions(Long userId, boolean fullAccess) {
        if (userId == null) {
            return List.of();
        }
        List<String> raw = menuMapper.selectPermsByUserId(userId);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        Set<String> set = new LinkedHashSet<>();
        for (String p : raw) {
            if (p == null || p.isBlank()) {
                continue;
            }
            String code = p.trim();
            if ("*".equals(code)) {
                continue;
            }
            set.add(code);
        }
        return new ArrayList<>(set);
    }
}
