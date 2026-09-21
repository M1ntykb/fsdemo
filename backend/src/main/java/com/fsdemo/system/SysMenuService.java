package com.fsdemo.system;

import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.system.vo.MetaVo;
import com.fsdemo.system.vo.RouterVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class SysMenuService {

    private final SysMenuMapper menuMapper;
    private final AuthService authService;

    public List<RouterVo> buildRoutersForCurrentUser() {
        LoginUser user = authService.requireUser();
        List<SysMenu> all;
        if (user.isFullAccess() || (user.getPermissions() != null && user.getPermissions().contains("*"))) {
            all = menuMapper.selectAllMenus();
        } else {
            all = menuMapper.selectMenusByUserId(user.getUserId());
        }
        List<RouterVo> routers = new ArrayList<>();
        for (SysMenu menu : childrenOf(all, 0L)) {
            RouterVo router = toRouter(menu, all, true);
            if (router != null) {
                routers.add(router);
            }
        }
        return routers;
    }

    private List<SysMenu> childrenOf(List<SysMenu> all, Long parentId) {
        List<SysMenu> list = new ArrayList<>();
        for (SysMenu m : all) {
            Long pid = m.getParentId() == null ? 0L : m.getParentId();
            if (parentId.equals(pid)) {
                list.add(m);
            }
        }
        return list;
    }

    private RouterVo toRouter(SysMenu menu, List<SysMenu> all, boolean top) {
        boolean isDir = "M".equals(menu.getMenuType());
        boolean isMenu = "C".equals(menu.getMenuType());
        RouterVo vo = new RouterVo();
        vo.setHidden(!"0".equals(menu.getVisible()));
        vo.setName(routeName(menu));
        vo.setPath(routePath(menu, top));
        vo.setMeta(new MetaVo(menu.getMenuName(), blankToNull(menu.getIcon()), null));

        if (isDir) {
            vo.setComponent("Layout");
            vo.setRedirect("noRedirect");
            List<RouterVo> kids = new ArrayList<>();
            for (SysMenu child : childrenOf(all, menu.getMenuId())) {
                RouterVo c = toRouter(child, all, false);
                if (c != null) {
                    kids.add(c);
                }
            }
            vo.setChildren(kids);
            return vo;
        }

        if (isMenu && top) {
            vo.setComponent("Layout");
            RouterVo child = new RouterVo();
            child.setHidden(false);
            child.setName(routeName(menu) + "Index");
            child.setPath("");
            child.setComponent(StringUtils.hasText(menu.getComponent()) ? menu.getComponent() : menu.getPath() + "/index");
            child.setMeta(new MetaVo(menu.getMenuName(), blankToNull(menu.getIcon()), null));
            vo.setChildren(List.of(child));
            return vo;
        }

        if (isMenu) {
            vo.setComponent(StringUtils.hasText(menu.getComponent()) ? menu.getComponent() : menu.getPath());
            return vo;
        }
        return null;
    }

    private String routePath(SysMenu menu, boolean top) {
        String p = menu.getPath() == null ? "" : menu.getPath();
        if (top && !p.startsWith("/")) {
            return "/" + p;
        }
        return p;
    }

    private String routeName(SysMenu menu) {
        String base = StringUtils.hasText(menu.getPath()) ? menu.getPath() : ("Menu" + menu.getMenuId());
        base = base.replace('/', '-');
        StringBuilder sb = new StringBuilder();
        for (String part : base.split("-")) {
            if (part == null || part.isBlank()) {
                continue;
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.isEmpty() ? ("Menu" + menu.getMenuId()) : sb.toString();
    }

    private static String blankToNull(String s) {
        return StringUtils.hasText(s) ? s : null;
    }
}