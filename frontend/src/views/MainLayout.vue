<template>
  <div class="app-shell">
    <aside class="app-aside" :class="{ 'is-collapsed': collapsed }">
      <div class="logo">
        <span class="logo-mark" aria-hidden="true">517</span>
        <span class="logo-text">五一七大队填报</span>
      </div>
            <el-menu :default-active="active" :collapse="collapsed" :collapse-transition="false" router>
        <template v-for="item in visibleMenus" :key="item.path + (item.name || '')">
          <el-sub-menu v-if="item.children && filterVisible(item.children).length" :index="topIndex(item)">
            <template #title>
              <el-icon><component :is="iconOf(item.meta?.icon)" /></el-icon>
              <span>{{ item.meta?.title || item.name }}</span>
            </template>
            <el-menu-item
              v-for="child in subMenuChildren(item)"
              :key="child.path + (child.name || '')"
              :index="childIndex(item, child)"
            >
              <el-icon><component :is="iconOf(child.meta?.icon)" /></el-icon>
              <span>{{ child.meta?.title || child.name }}</span>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="leafIndex(item)">
            <el-icon><component :is="iconOf(item.meta?.icon)" /></el-icon>
            <span>{{ item.meta?.title || item.name }}</span>
          </el-menu-item>
        </template>
      </el-menu>
    </aside>
    <section class="app-main">
      <header class="app-header">
        <el-button text :aria-label="collapsed ? '展开菜单' : '收起菜单'" @click="collapsed = !collapsed">
          <el-icon>
            <Expand v-if="collapsed" />
            <Fold v-else />
          </el-icon>
        </el-button>
        <span class="crumb">{{ title }}</span>
        <el-dropdown class="user-trigger" trigger="click">
          <span class="user-trigger">
            {{ user?.displayName }} · {{ user ? roleLabel(user.roleCode) : "" }}
            <span v-if="user?.deptName" class="dept">（{{ user.deptName }}）</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="profileVisible = true">个人信息</el-dropdown-item>
              <el-dropdown-item @click="openPwd">修改密码</el-dropdown-item>
              <el-dropdown-item divided @click="logout">退出</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>
      <div class="app-body">
        <router-view />
      </div>
    </section>
    <el-dialog v-model="profileVisible" title="个人信息" width="420px">
      <p class="profile-line">姓名：{{ user?.displayName }}</p>
      <p class="profile-line">账号：{{ user?.username }}</p>
      <p class="profile-line">角色：{{ user ? roleLabel(user.roleCode) : "" }}</p>
      <p class="profile-line">部门：{{ user?.deptName || "—" }}</p>
    </el-dialog>
    <el-dialog v-model="pwdVisible" title="修改密码" width="420px" @closed="resetPwd">
      <el-form ref="pwdFormRef" :model="pwd" :rules="pwdRules" label-width="88px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwd.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwd.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirm">
          <el-input v-model="pwd.confirm" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="onChangePwd">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import type { FormInstance, FormRules } from "element-plus";
import { ElMessage } from "element-plus";
import { Collection, Document, Expand, Fold, FolderOpened, Memo, Monitor, OfficeBuilding, Tickets, Upload, User, UserFilled } from "@element-plus/icons-vue";
import { changePassword } from "../api";
import type { RouterVo } from "../menuApi";
import { menuIndex, readCachedMenus } from "../router/permission";
import { resetDynamicRoutes } from "../router/permission";
import { roleLabel, type LoginUser } from "../types";

const router = useRouter();
const route = useRoute();
const user = ref<LoginUser | null>(null);
const raw = sessionStorage.getItem("user");
if (raw) {
  user.value = JSON.parse(raw) as LoginUser;
}

const collapsed = ref(false);
const profileVisible = ref(false);
const pwdVisible = ref(false);
const pwdLoading = ref(false);
const pwdFormRef = ref<FormInstance>();
const pwd = reactive({
  oldPassword: "",
  newPassword: "",
  confirm: "",
});

const pwdRules: FormRules = {
  oldPassword: [{ required: true, message: "请输入原密码", trigger: "blur" }],
  newPassword: [
    { required: true, message: "请输入新密码", trigger: "blur" },
    { min: 8, message: "新密码至少 8 位", trigger: "blur" },
  ],
  confirm: [
    { required: true, message: "请再次输入新密码", trigger: "blur" },
    {
      validator: (_rule, value: string, callback) => {
        if (value !== pwd.newPassword) {
          callback(new Error("两次输入的新密码不一致"));
          return;
        }
        callback();
      },
      trigger: "blur",
    },
  ],
};


function filterVisible(list?: RouterVo[]): RouterVo[] {
  return (list || []).filter((c) => !c.hidden);
}

function hasSubMenu(item: RouterVo): boolean {
  const kids = subMenuChildren(item);
  return kids.length > 0;
}

function subMenuChildren(item: RouterVo): RouterVo[] {
  const kids = filterVisible(item.children);
  // Layout + single index child (path "") => show as leaf, not nested
  if (kids.length === 1 && !kids[0].path) return [];
  return kids;
}



const menus = ref<RouterVo[]>(readCachedMenus());
const visibleMenus = computed(() => menus.value.filter((m) => !m.hidden));

const iconMap: Record<string, object> = {
  dashboard: Document,
  documentation: FolderOpened,
  form: Collection,
  list: Memo,
  table: Tickets,
  build: Upload,
  system: OfficeBuilding,
  tree: OfficeBuilding,
  user: User,
  peoples: UserFilled,
  monitor: Monitor,
  online: Monitor,
};

function iconOf(name?: string) {
  if (!name || name === "#") return Document;
  return iconMap[name] || Document;
}

function topIndex(item: RouterVo): string {
  return item.path?.startsWith("/") ? item.path : `/${item.path || ""}`;
}

function leafIndex(item: RouterVo): string {
  const kids = filterVisible(item.children);
  if (item.component === "Layout" && kids.length === 1 && !kids[0].path) {
    return topIndex(item);
  }
  if (item.component === "Layout" && kids.length) {
    return childIndex(item, kids[0]);
  }
  return topIndex(item);
}

function childIndex(parent: RouterVo, child: RouterVo): string {
  return menuIndex(topIndex(parent), child);
}


const active = computed(() => route.path);
const title = computed(() => String(route.meta.title ?? "填报工作台"));

function openPwd(): void {
  resetPwd();
  pwdVisible.value = true;
}

function resetPwd(): void {
  pwd.oldPassword = "";
  pwd.newPassword = "";
  pwd.confirm = "";
  pwdFormRef.value?.clearValidate();
}

async function onChangePwd(): Promise<void> {
  if (!pwdFormRef.value) {
    return;
  }
  try {
    await pwdFormRef.value.validate();
  } catch {
    return;
  }
  pwdLoading.value = true;
  try {
    await changePassword(pwd.oldPassword, pwd.newPassword);
    ElMessage.success("密码已修改，请重新登录");
    sessionStorage.clear();
    resetDynamicRoutes(router);
    await router.push("/login");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "修改失败");
  } finally {
    pwdLoading.value = false;
  }
}

function logout(): void {
  sessionStorage.clear();
  resetDynamicRoutes(router);
  void router.push("/login");
}
</script>
