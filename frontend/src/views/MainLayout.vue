<template>
  <div class="app-shell">
    <aside class="app-aside" :class="{ 'is-collapsed': collapsed }">
      <div class="logo">
        <span class="logo-mark" aria-hidden="true">517</span>
        <span class="logo-text">五一七大队填报</span>
      </div>
      <el-menu :default-active="active" :collapse="collapsed" :collapse-transition="false" router>
        <el-menu-item index="/">
          <el-icon><Document /></el-icon>
          <span>填报工作台</span>
        </el-menu-item>
        <el-menu-item index="/archive">
          <el-icon><FolderOpened /></el-icon>
          <span>历史归档</span>
        </el-menu-item>
        <el-menu-item index="/cleanup">
          <el-icon><Collection /></el-icon>
          <span>收入清理</span>
        </el-menu-item>
        <el-menu-item index="/cleanup/tickets">
          <el-icon><Memo /></el-icon>
          <span>清理工单</span>
        </el-menu-item>
        <el-menu-item index="/forms">
          <el-icon><Tickets /></el-icon>
          <span>动态表单</span>
        </el-menu-item>
        <el-menu-item v-if="user?.fullAccess" index="/forms/templates">
          <el-icon><Upload /></el-icon>
          <span>表单模板</span>
        </el-menu-item>
        <el-sub-menu v-if="user?.fullAccess" index="system">
          <template #title>
            <el-icon><OfficeBuilding /></el-icon>
            <span>系统管理</span>
          </template>
          <el-menu-item index="/system/dept">
            <el-icon><OfficeBuilding /></el-icon>
            <span>部门管理</span>
          </el-menu-item>
          <el-menu-item index="/system/user">
            <el-icon><User /></el-icon>
            <span>用户管理</span>
          </el-menu-item>
          <el-menu-item index="/system/role">
            <el-icon><UserFilled /></el-icon>
            <span>角色管理</span>
          </el-menu-item>
        </el-sub-menu>
        <el-sub-menu v-if="user?.fullAccess" index="monitor">
          <template #title>
            <el-icon><Monitor /></el-icon>
            <span>系统监控</span>
          </template>
          <el-menu-item index="/monitor/online">
            <el-icon><Monitor /></el-icon>
            <span>在线用户</span>
          </el-menu-item>
        </el-sub-menu>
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
    await router.push("/login");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "修改失败");
  } finally {
    pwdLoading.value = false;
  }
}

function logout(): void {
  sessionStorage.clear();
  void router.push("/login");
}
</script>
