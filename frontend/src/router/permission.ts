import type { RouteRecordRaw } from "vue-router";
import type { Router } from "vue-router";
import { fetchRouters, type RouterVo } from "../menuApi";
import { resolveView } from "./componentMap";

const MENUS_KEY = "menus";
let dynamicNames: string[] = [];
let loaded = false;

export function menusLoaded(): boolean {
  return loaded;
}

export function resetDynamicRoutes(router: Router): void {
  for (const name of dynamicNames) {
    if (name && router.hasRoute(name)) {
      router.removeRoute(name);
    }
  }
  dynamicNames = [];
  loaded = false;
  sessionStorage.removeItem(MENUS_KEY);
}

export function readCachedMenus(): RouterVo[] {
  try {
    const raw = sessionStorage.getItem(MENUS_KEY);
    if (!raw) return [];
    return JSON.parse(raw) as RouterVo[];
  } catch {
    return [];
  }
}

function ensureName(route: RouterVo, fallback: string): string {
  return route.name || fallback;
}

function normalizePath(path: string): string {
  if (!path) return "";
  return path.startsWith("/") ? path : `/${path}`;
}

/** Convert backend RouterVo tree into vue-router records (Layout at root). */
export function voToRecords(vos: RouterVo[], namePrefix = "dyn"): RouteRecordRaw[] {
  const out: RouteRecordRaw[] = [];
  vos.forEach((vo, i) => {
    const baseName = ensureName(vo, `${namePrefix}_${i}`);
    const compKey = vo.component || "";
    if (compKey === "Layout") {
      const children = (vo.children || []).map((ch, j) => childToRecord(ch, `${baseName}_${j}`, normalizePath(vo.path)));
      const record: RouteRecordRaw = {
        path: normalizePath(vo.path),
        name: baseName,
        component: resolveView("Layout") as any,
        redirect: vo.redirect === "noRedirect" ? undefined : vo.redirect,
        meta: { ...(vo.meta || {}), hidden: !!vo.hidden } as Record<string, unknown>,
        children: (children.length
          ? children
          : [{ path: "", name: `${baseName}_index`, component: resolveView("ParentView") as any, meta: { ...(vo.meta || {}) } }]) as RouteRecordRaw[],
      };
      if (!record.redirect && children.length === 1) {
      const only = children[0];
      const childPath = typeof only.path === "string" ? only.path : "";
      // empty child path means index route under parent — do not redirect to self
      if (childPath) {
        record.redirect = `${normalizePath(vo.path).replace(/\/$/, "")}/${childPath}`.replace(/\/+/g, "/");
      }
    }
      out.push(record);
      return;
    }
    // Top-level page wrapped in Layout for shell chrome
    const view = resolveView(compKey);
    if (!view) return;
    const layoutName = `${baseName}_layout`;
    out.push({
      path: normalizePath(vo.path),
      name: layoutName,
      component: resolveView("Layout") as any,
      meta: { ...(vo.meta || {}), hidden: !!vo.hidden } as Record<string, unknown>,
      children: [
        {
          path: "",
          name: baseName,
          component: view as any,
          meta: { ...(vo.meta || {}) } as Record<string, unknown>,
        },
      ],
    });
  });
  return out;
}

function childToRecord(ch: RouterVo, name: string, parentPath: string): any {
  const key = ch.component || "";
  if (key === "ParentView") {
    const kids = (ch.children || []).map((g, k) => childToRecord(g, `${name}_${k}`, `${parentPath}/${ch.path}`));
    return {
      path: ch.path || "",
      name: ensureName(ch, name),
      component: resolveView("ParentView") as any,
      meta: { ...(ch.meta || {}), hidden: !!ch.hidden } as Record<string, unknown>,
      children: kids as RouteRecordRaw[],
      redirect: ch.redirect === "noRedirect" ? undefined : ch.redirect,
    };
  }
  return {
    path: ch.path || "",
    name: ensureName(ch, name),
    component: resolveView(key) as any || resolveView("ParentView"),
    meta: { ...(ch.meta || {}), hidden: !!ch.hidden } as Record<string, unknown>,
  };
}

export async function setupDynamicRoutes(router: Router): Promise<RouterVo[]> {
  if (loaded) {
    return readCachedMenus();
  }
  const menus = await fetchRouters();
  sessionStorage.setItem(MENUS_KEY, JSON.stringify(menus));
  const records = voToRecords(menus);
  for (const rec of records) {
    const n = String(rec.name || "");
    if (n && router.hasRoute(n)) {
      router.removeRoute(n);
    }
    router.addRoute(rec);
    if (n) dynamicNames.push(n);
    // also track nested names for cleanup
    const kids = rec.children || [];
    for (const c of kids) {
      if (c.name) dynamicNames.push(String(c.name));
    }
  }
  // home redirect
  if (!router.hasRoute("RootRedirect")) {
    const first = firstLeafPath(menus);
    router.addRoute({
      path: "/",
      name: "RootRedirect",
      redirect: first || "/month/workbench",
    });
    dynamicNames.push("RootRedirect");
  }
  loaded = true;
  return menus;
}

export function firstLeafPath(menus: RouterVo[], parent = ""): string | null {
  for (const m of menus) {
    if (m.hidden) continue;
    const self = m.path?.startsWith("/") ? m.path : `${parent}/${m.path || ""}`.replace(/\/+/g, "/");
    const kids = (m.children || []).filter((c) => !c.hidden);
    if (!kids.length) {
      if (m.component && m.component !== "Layout" && m.component !== "ParentView") {
        return self.startsWith("/") ? self : `/${self}`;
      }
      if (m.component === "Layout" && !kids.length) {
        return self.startsWith("/") ? self : `/${self}`;
      }
    }
    // Layout with children: prefer first child full path
    if (m.component === "Layout" || m.component === "ParentView" || kids.length) {
      if (kids.length) {
        const base = self.startsWith("/") ? self : `/${self}`;
        const child = kids[0];
        if (!child.path) return base;
        const joined = `${base.replace(/\/$/, "")}/${child.path}`.replace(/\/+/g, "/");
        return joined;
      }
    }
    const nested = firstLeafPath(kids, self);
    if (nested) return nested;
  }
  return null;
}

/** Absolute path for el-menu index */
export function menuIndex(parentPath: string, node: RouterVo): string {
  if (node.path?.startsWith("/")) return node.path;
  if (!node.path) return parentPath || "/";
  const base = parentPath.replace(/\/$/, "");
  return `${base}/${node.path}`.replace(/\/+/g, "/");
}
