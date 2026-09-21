import { createRouter, createWebHistory } from "vue-router";
import LoginView from "./views/LoginView.vue";
import MainLayout from "./views/MainLayout.vue";
import WorkbenchView from "./views/WorkbenchView.vue";
import ArchiveView from "./views/ArchiveView.vue";
import DeptView from "./views/system/DeptView.vue";
import UserView from "./views/system/UserView.vue";
import RoleView from "./views/system/RoleView.vue";
import OnlineView from "./views/monitor/OnlineView.vue";
import FormFillView from "./views/form/FormFillView.vue";
import TemplateView from "./views/form/TemplateView.vue";
import CleanupFillView from "./views/form/CleanupFillView.vue";
import CleanupTicketView from "./views/form/CleanupTicketView.vue";
import AppleFluidProto from "./views/prototypes/apple-fluid/AppleFluidProto.vue";
import type { LoginUser } from "./types";

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/login", component: LoginView },
    {
      path: "/",
      component: MainLayout,
      children: [
        { path: "", component: WorkbenchView, meta: { title: "填报工作台" } },
        { path: "archive", component: ArchiveView, meta: { title: "历史归档" } },
        { path: "cleanup", component: CleanupFillView, meta: { title: "收入清理" } },
        { path: "cleanup/tickets", component: CleanupTicketView, meta: { title: "清理工单" } },
        { path: "forms", component: FormFillView, meta: { title: "动态表单" } },
        { path: "forms/templates", component: TemplateView, meta: { title: "表单模板", admin: true } },
        { path: "system/dept", component: DeptView, meta: { title: "部门管理", admin: true } },
        { path: "system/user", component: UserView, meta: { title: "用户管理", admin: true } },
        { path: "system/role", component: RoleView, meta: { title: "角色管理", admin: true } },
        { path: "monitor/online", component: OnlineView, meta: { title: "在线用户", admin: true } },
      ],
    },
    // 美化方案原型：顶层路由、不进侧栏、选定前不影响现网
    { path: "/prototypes/apple-fluid", component: AppleFluidProto, meta: { title: "原型 · Apple 流体风" } },
  ],
});

router.beforeEach((to) => {
  if (to.path.startsWith("/prototypes/")) {
    return true;
  }
  const token = sessionStorage.getItem("token");
  if (to.path !== "/login" && !token) {
    return "/login";
  }
  if (to.meta.admin) {
    const raw = sessionStorage.getItem("user");
    const user = raw ? (JSON.parse(raw) as LoginUser) : null;
    if (!user?.fullAccess) {
      return "/";
    }
  }
  return true;
});
