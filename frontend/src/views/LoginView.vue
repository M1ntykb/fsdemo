<template>
  <div class="login-page">
    <div class="login-layout">
      <section class="login-brand">
        <span class="badge">五一七大队财务部</span>
        <h1>未结算收入明细填报</h1>
        <p>各子公司维护项目合同情况与月度测算明细，机关财务汇总审核。内部测算台账，单位：万元。</p>
      </section>
      <section class="login-form">
        <h2>欢迎登录</h2>
        <p class="sub">请使用本单位账号进入填报工作台</p>
        <el-form @submit.prevent="onSubmit">
          <el-form-item label="账号">
            <el-input v-model="username" autocomplete="username" placeholder="请输入账号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="password" type="password" show-password autocomplete="current-password" placeholder="请输入密码" />
          </el-form-item>
          <el-button class="login-submit" type="primary" native-type="submit" :loading="loading">登录</el-button>
        </el-form>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { withNormalizedPermissions, fetchGetInfo } from "../utils/permission";
import { ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { loginApi } from "../api";

const router = useRouter();
const username = ref("");
const password = ref("");
const loading = ref(false);

async function onSubmit(): Promise<void> {
  if (!username.value.trim() || !password.value) {
    ElMessage.warning("请输入账号和密码");
    return;
  }
  loading.value = true;
  try {
    const data = await loginApi(username.value.trim(), password.value);
    sessionStorage.setItem("token", data.token);
    let user = withNormalizedPermissions(data.user);
    try {
      const info = await fetchGetInfo();
      if (info) {
        const merged: typeof user = { ...user, ...info };
        const perms = (info as { permissions?: string[] }).permissions;
        if (Array.isArray(perms)) merged.permissions = perms;
        user = withNormalizedPermissions(merged);
      }
    } catch {
      /* optional getInfo */
    }
    sessionStorage.setItem("user", JSON.stringify(user));
    await router.push("/");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "登录失败");
  } finally {
    loading.value = false;
  }
}
</script>
