import type { Component } from "vue";

type Loader = () => Promise<Component | { default: Component }>;

const map: Record<string, Loader> = {
  Layout: () => import("../views/MainLayout.vue"),
  ParentView: () => import("../views/ParentView.vue"),
  "workbench/index": () => import("../views/WorkbenchView.vue"),
  "approval/index": () => import("../views/approval/ApprovalCenterView.vue"),
  "home/index": () => import("../views/HomeView.vue"),
  "archive/index": () => import("../views/ArchiveView.vue"),
  "cleanup/index": () => import("../views/form/CleanupFillView.vue"),
  "cleanup/tickets": () => import("../views/form/CleanupTicketView.vue"),
  "forms/index": () => import("../views/form/FormFillView.vue"),
  "forms/templates": () => import("../views/form/TemplateView.vue"),
  "system/dept/index": () => import("../views/system/DeptView.vue"),
  "system/user/index": () => import("../views/system/UserView.vue"),
  "system/role/index": () => import("../views/system/RoleView.vue"),
  "monitor/online/index": () => import("../views/monitor/OnlineView.vue"),
  "perf/index": () => import("../views/perf/PerfAssessView.vue"),
  "perf/rollup": () => import("../views/perf/PerfRollupView.vue"),
  "perf/award": () => import("../views/perf/PerfAwardView.vue"),
  "perf/annex": () => import("../views/perf/PerfAnnexView.vue"),
  "perf/snapshot": () => import("../views/perf/SnapshotView.vue"),
  "perf/hr": () => import("../views/perf/PerfHrView.vue"),
};

export function resolveView(component?: string): Loader | undefined {
  if (!component) return undefined;
  return map[component];
}
