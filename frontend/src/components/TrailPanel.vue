<template>
  <section class="trail-page" aria-labelledby="trail-title">
    <div class="trail-head">
      <h2 id="trail-title">过程流痕</h2>
    </div>
    <form class="trail-filters" @submit.prevent="search">
      <el-select v-if="user.fullAccess" v-model="roleCode" clearable placeholder="角色" style="width: 140px">
        <el-option v-for="opt in roleOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-input
        v-if="user.fullAccess"
        v-model="username"
        clearable
        placeholder="账号"
        style="width: 140px"
      />
      <el-select v-if="user.fullAccess" v-model="orgId" clearable placeholder="部门" style="width: 180px">
        <el-option v-for="org in orgs" :key="org.id" :label="org.name" :value="org.id" />
      </el-select>
      <el-select v-model="action" clearable placeholder="动作" style="width: 140px">
        <el-option v-for="opt in actionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-date-picker
        v-model="period"
        type="month"
        format="YYYY年MM月"
        value-format="YYYY-MM"
        placeholder="账期"
        clearable
      />
      <el-date-picker
        v-model="range"
        type="datetimerange"
        start-placeholder="开始时间"
        end-placeholder="结束时间"
        value-format="YYYY-MM-DDTHH:mm:ss"
      />
      <el-button type="primary" native-type="submit" :loading="loading">查询</el-button>
      <el-button v-hasPermi="['trail:export']" @click="onExport">导出清单</el-button>
    </form>
    <el-table v-loading="loading" :data="rows" stripe height="100%" empty-text="暂无流痕">
      <el-table-column prop="createdAt" label="时间" width="180">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column prop="displayName" label="操作人" width="140">
        <template #default="{ row }">{{ row.displayName || row.username }}</template>
      </el-table-column>
      <el-table-column label="角色" width="100">
        <template #default="{ row }">{{ roleText(row.roleCode) }}</template>
      </el-table-column>
      <el-table-column label="账期" width="100">
        <template #default="{ row }">{{ periodText(row) }}</template>
      </el-table-column>
      <el-table-column prop="target" label="对象" min-width="160" />
      <el-table-column label="动作" width="90">
        <template #default="{ row }">{{ actionLabel(row.action) }}</template>
      </el-table-column>
      <el-table-column prop="detail" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column prop="result" label="结果" width="80">
        <template #default="{ row }">{{ row.result === "FAIL" ? "失败" : "成功" }}</template>
      </el-table-column>
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { exportTrails, fetchOrgTree, fetchTrails } from "../api";
import { actionLabel, roleLabel, type LoginUser, type OrgNode, type RoleCode, type TrailItem } from "../types";

const props = defineProps<{
  user: LoginUser;
}>();

const loading = ref(false);
const rows = ref<TrailItem[]>([]);
const roleCode = ref("");
const username = ref("");
const action = ref("");
const orgId = ref<number | undefined>(undefined);
const orgs = ref<{ id: number; name: string }[]>([]);
const period = ref<string>("");
const range = ref<[string, string] | "">("");

const roleOptions: { value: RoleCode; label: string }[] = [
  { value: "CASHIER", label: "出纳" },
  { value: "COMPREHENSIVE", label: "综合员" },
  { value: "OPS_SPECIALIST", label: "项目运营中心专员" },
  { value: "DEPT_MANAGER", label: "部门经理" },
  { value: "ACCOUNTANT", label: "会计" },
  { value: "DIRECTOR_ASSISTANT", label: "主任助理" },
  { value: "DEPUTY_DIRECTOR", label: "副主任" },
  { value: "DIRECTOR", label: "主任" },
];

const actionOptions = [
  "LOGIN",
  "OPEN",
  "SAVE",
  "ADD_ROW",
  "DELETE_ROW",
  "CLEAR_ROW",
  "ADD_COL",
  "DELETE_COL",
  "CALC",
  "NEW_MONTH",
  "IMPORT_PREV",
  "IMPORT_XLSX",
  "ADJUST",
  "PRINT",
  "EXPORT",
  "PULL_PROJECTS",
  "CHANGE_PASSWORD",
].map((value) => ({ value, label: actionLabel(value) }));

onMounted(() => {
  void loadOrgs();
  void search();
});

function flattenOrgs(nodes: OrgNode[]): { id: number; name: string }[] {
  const out: { id: number; name: string }[] = [];
  for (const node of nodes) {
    out.push({ id: node.id, name: node.name });
    if (node.children?.length) {
      out.push(...flattenOrgs(node.children));
    }
  }
  return out;
}

async function loadOrgs(): Promise<void> {
  if (!props.user.fullAccess) {
    return;
  }
  try {
    orgs.value = flattenOrgs(await fetchOrgTree());
  } catch {
    orgs.value = [];
  }
}

async function onExport(): Promise<void> {
  try {
    const year = period.value ? Number(period.value.slice(0, 4)) : undefined;
    const month = period.value ? Number(period.value.slice(5, 7)) : undefined;
    await exportTrails({
      roleCode: props.user.fullAccess ? roleCode.value || undefined : undefined,
      username: props.user.fullAccess ? username.value || undefined : undefined,
      action: action.value || undefined,
      year,
      month,
      orgId: props.user.fullAccess ? orgId.value : undefined,
      from: range.value ? range.value[0] : undefined,
      to: range.value ? range.value[1] : undefined,
    });
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "导出失败");
  }
}

async function search(): Promise<void> {
  loading.value = true;
  try {
    const year = period.value ? Number(period.value.slice(0, 4)) : undefined;
    const month = period.value ? Number(period.value.slice(5, 7)) : undefined;
    rows.value = await fetchTrails({
      roleCode: props.user.fullAccess ? roleCode.value || undefined : undefined,
      username: props.user.fullAccess ? username.value || undefined : undefined,
      action: action.value || undefined,
      year,
      month,
      orgId: props.user.fullAccess ? orgId.value : undefined,
      from: range.value ? range.value[0] : undefined,
      to: range.value ? range.value[1] : undefined,
    });
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "流痕查询失败");
  } finally {
    loading.value = false;
  }
}

function roleText(code: string): string {
  const known: RoleCode[] = ["CASHIER", "COMPREHENSIVE", "OPS_SPECIALIST", "DEPT_MANAGER", "ACCOUNTANT", "DIRECTOR_ASSISTANT", "DEPUTY_DIRECTOR", "DIRECTOR"];
  if ((known as string[]).includes(code)) {
    return roleLabel(code as RoleCode);
  }
  return code;
}

function periodText(row: TrailItem): string {
  if (row.periodYear === 0 && row.periodMonth === 0) {
    return "台账";
  }
  if (row.periodYear == null || row.periodMonth == null) {
    return "—";
  }
  return `${row.periodYear}-${String(row.periodMonth).padStart(2, "0")}`;
}

function formatTime(value: string): string {
  return value.replace("T", " ").slice(0, 19);
}

defineExpose({ search });
</script>
