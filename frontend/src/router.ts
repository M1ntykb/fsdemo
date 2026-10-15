import { createRouter, createWebHistory } from "vue-router";
import LoginView from "./views/LoginView.vue";
import AppleFluidProto from "./views/prototypes/apple-fluid/AppleFluidProto.vue";
import { firstLeafPath, menusLoaded, readCachedMenus, resetDynamicRoutes, setupDynamicRoutes } from "./router/permission";
import type { RouterVo } from "./menuApi";

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/login", name: "Login", component: LoginView },
    // 视觉探索原型：独立路由，不进侧栏
    { path: "/prototypes/apple-fluid", component: AppleFluidProto, meta: { title: "原型 · Apple 流体" } },
  ],
});


function collectPaths(menus: RouterVo[], parent = ""): Set<string> {
  const set = new Set<string>();
  for (const m of menus) {
    if (m.hidden) continue;
    const self = m.path?.startsWith("/") ? m.path : `${parent}/${m.path || ""}`.replace(/\/+/g, "/");
    const norm = self.startsWith("/") ? self : `/${self}`;
    set.add(norm);
    set.add(norm.replace(/\/$/, "") || "/");
    for (const c of m.children || []) {
      if (c.hidden) continue;
      if (!c.path) {
        set.add(norm);
        continue;
      }
      const child = `${norm.replace(/\/$/, "")}/${c.path}`.replace(/\/+/g, "/");
      set.add(child);
    }
  }
  set.add("/");
  set.add("/month/workbench");
  return set;
}

router.beforeEach(async (to) => {
  if (to.path.startsWith("/prototypes/")) {
    return true;
  }
  const token = sessionStorage.getItem("token");
  if (to.path !== "/login" && !token) {
    return "/login";
  }
  if (to.path === "/login") {
    if (token) {
      if (!menusLoaded()) {
        try {
          await setupDynamicRoutes(router);
        } catch {
          sessionStorage.clear();
          resetDynamicRoutes(router);
          return true;
        }
      }
      return "/";
    }
    return true;
  }
  if (token && !menusLoaded()) {
    try {
      await setupDynamicRoutes(router);
      return { ...to, replace: true };
    } catch (e) {
      sessionStorage.clear();
      resetDynamicRoutes(router);
      return "/login";
    }
  }
  if (token && menusLoaded() && to.path !== "/login" && !to.path.startsWith("/prototypes/")) {
    const allowed = collectPaths(readCachedMenus());
    if (!allowed.has(to.path) && !allowed.has(to.path.replace(/\/$/, ""))) {
      const fallback = firstLeafPath(readCachedMenus()) || "/month/workbench";
      if (to.path !== fallback) return fallback;
    }
  }
  return true;
});

