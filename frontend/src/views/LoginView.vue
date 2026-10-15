<template>
  <div class="login-page">
    <div class="login-layout">
      <section class="login-brand">
        <span class="badge">机关财务 · 经营单位</span>
        <h1>项目台账管理<span>与绩效考核系统</span></h1>
        <ul class="login-points">
          <li>维护各经营单位的项目台账，月度明细按月归档。</li>
          <li>年度考核取该单位 12 月已归档明细。金额单位：万元。</li>
        </ul>
      </section>
      <section class="login-form">
        <h2>欢迎登录</h2>
        <p class="sub">请使用本单位账号登录</p>
        <el-form label-position="top" @submit.prevent="onSubmit">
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
