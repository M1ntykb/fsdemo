<template>
  <section class="sys-page">
    <form class="search-panel" @submit.prevent="load">
      <el-form :inline="true">
        <el-form-item label="登录地址">
          <el-input v-model="ipaddr" clearable />
        </el-form-item>
        <el-form-item label="用户名称">
          <el-input v-model="userName" clearable />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit">搜索</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </form>
    <div class="sys-table-card">
      <el-table v-loading="loading" :data="rows" height="100%" empty-text="当前没有在线用户">
        <el-table-column prop="displayName" label="用户名称" width="140" />
        <el-table-column prop="username" label="账号" width="140" />
        <el-table-column prop="deptName" label="部门" min-width="160" />
        <el-table-column prop="loginIp" label="登录地址" width="140" />
        <el-table-column prop="loginTime" label="登录时间" width="180">
          <template #default="{ row }">{{ formatTime(row.loginTime) }}</template>
        </el-table-column>
        <el-table-column label="会话" width="120">
          <template #default="{ row }">{{ shortSession(row.token) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-tooltip content="强退">
              <el-button v-hasPermi="['monitor:online:forceLogout']" link type="danger" @click="onKick(row)">强退</el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { forceLogout, listOnline, type OnlineUser } from "../../systemApi";

const loading = ref(false);
const rows = ref<OnlineUser[]>([]);
const ipaddr = ref("");
const userName = ref("");

onMounted(() => {
  void load();
});

async function load(): Promise<void> {
  loading.value = true;
  try {
    const data = await listOnline({ ipaddr: ipaddr.value || undefined, userName: userName.value || undefined });
    rows.value = data.rows;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "查询失败");
  } finally {
    loading.value = false;
  }
}

function reset(): void {
  ipaddr.value = "";
  userName.value = "";
  void load();
}

function formatTime(value?: string): string {
  return value ? value.replace("T", " ").slice(0, 19) : "—";
}

function shortSession(token: string): string {
  if (!token) {
    return "—";
  }
  return token.slice(0, 6) + "…";
}

async function onKick(row: OnlineUser): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认强退 ${row.displayName}？`, "强退");
    await forceLogout(row.token);
    ElMessage.success("已强退");
    const me = sessionStorage.getItem("token");
    if (me && me === row.token) {
      sessionStorage.clear();
      location.href = "/login";
      return;
    }
    await load();
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}
</script>
