<template>
  <div class="workbench fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">专项奖</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" @change="reload" />
      <el-select v-model="orgId" filterable :disabled="!fullAccess" placeholder="经营单位" style="width: 220px" @change="reload">
        <el-option v-for="org in orgs" :key="org.id" :label="org.name" :value="org.id" />
      </el-select>
      <YearApprovalEntry :year="year" :prepare="prepareYearSubmit" @changed="reload" />
      <span class="unit">单位：万元</span>
    </div>
    <PeriodBar mode="year" :status="campaignStatus" :hint="yearHint" />
    <el-alert
      v-if="eligible === 0"
      type="warning"
      :closable="false"
      show-icon
      title="应收账款较年初降幅未达到10%，本单位不参与专项奖核定"
    />
    <div class="toolbar print-hide">
      <el-button v-hasPermi="['perf:award:edit']" type="primary" :disabled="!canEdit" @click="addRow">申报一行</el-button>
    </div>
    <div class="perf-pane">
    <el-table :data="rows" border size="small" height="100%" empty-text="还没有专项奖申报">
      <el-table-column label="类型" min-width="180">
        <template #default="{ row }">
          <el-select v-model="row.awardCode" :disabled="!canEdit || row.status === 'APPROVED'">
            <el-option v-for="item in types" :key="item.code" :label="item.label" :value="item.code" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="申报额" width="140" align="right">
        <template #default="{ row }">
          <el-input-number v-model="row.declaredAmt" :controls="false" :precision="2" :disabled="!canEdit || row.status === 'APPROVED'" />
        </template>
      </el-table-column>
      <el-table-column label="核定额" width="140" align="right">
        <template #default="{ row }">
          <el-input-number v-model="row.approvedAmt" :controls="false" :precision="2" :disabled="!canApprove || row.status === 'APPROVED'" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="说明" min-width="180">
        <template #default="{ row }">
          <el-input v-model="row.remark" :disabled="!canEdit || row.status === 'APPROVED'" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="{ row, $index }">
          <el-button v-if="row.status !== 'APPROVED'" v-hasPermi="['perf:award:edit']" link :disabled="!canEdit" @click="save(row, 'DRAFT')">暂存</el-button>
          <el-button v-if="row.status !== 'APPROVED'" v-hasPermi="['perf:award:edit']" link :disabled="!canEdit" @click="save(row, 'SUBMITTED')">提交</el-button>
          <el-button v-if="row.status === 'SUBMITTED'" v-hasPermi="['perf:award:approve']" link type="primary" @click="save(row, 'APPROVED')">核定</el-button>
          <el-button v-if="row.status !== 'APPROVED'" v-hasPermi="['perf:award:edit']" link :disabled="!canEdit" @click="removeAward(row, $index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { fetchOrgTree } from "../../api";
import { fetchAwards, saveAward, deleteAward, type PerfAwardRow } from "../../perfApi";
import PeriodBar from "../../components/PeriodBar.vue";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import type { OrgNode } from "../../types";
import { hasPermi } from "../../utils/permission";

const yearText = ref(String(new Date().getFullYear()));
const orgId = ref<number | undefined>(undefined);
const orgs = ref<OrgNode[]>([]);
const rows = ref<PerfAwardRow[]>([]);
const types = ref<{ code: string; label: string }[]>([]);
const eligible = ref<number | null>(1);
const campaignStatus = ref("OPEN");
const node = ref<string | null>(null);
const fullAccess = ref(false);
const selfOrgId = ref<number | undefined>(undefined);
const year = computed(() => Number(yearText.value));
const canEdit = computed(() => hasPermi("perf:award:edit") && orgId.value != null && campaignStatus.value !== "LOCKED" && !node.value);
const yearHint = computed(() => {
  if (campaignStatus.value === "LOCKED") {
    return "该考核年度已锁定，不能修改";
  }
  if (node.value) {
    return "考核年已提交，退回后才能修改";
  }
  return "该考核年度未锁定，可以修改";
});
const canApprove = computed(() => hasPermi("perf:award:approve"));

function statusText(status: string): string {
  switch (status) {
    case "DRAFT":
      return "草稿";
    case "SUBMITTED":
      return "已提交";
    case "APPROVED":
      return "已核定";
    default: {
      const _never: never = status as never;
      return _never;
    }
  }
}

function statusTag(status: string): "info" | "warning" | "success" {
  switch (status) {
    case "DRAFT":
      return "info";
    case "SUBMITTED":
      return "warning";
    case "APPROVED":
      return "success";
    default: {
      const _never: never = status as never;
      return _never;
    }
  }
}

function addRow(): void {
  rows.value.push({ awardCode: "CLEANUP", declaredAmt: null, status: "DRAFT", remark: "" });
}

async function reload(): Promise<void> {
  if (orgId.value == null || !Number.isFinite(year.value)) {
    return;
  }
  try {
    const view = await fetchAwards(year.value, orgId.value);
    rows.value = view.rows.map((row) => ({ ...row }));
    types.value = view.types;
    eligible.value = view.awardEligible ?? 1;
    campaignStatus.value = view.campaignStatus || "OPEN";
    node.value = view.node ?? null;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "加载失败");
  }
}

async function prepareYearSubmit(): Promise<void> {
  if (rows.value.some((row) => row.id == null)) {
    throw new Error("有未暂存的专项奖，请先暂存或删除后再提交");
  }
}

async function removeAward(row: PerfAwardRow, index: number): Promise<void> {
  if (row.id == null) {
    rows.value.splice(index, 1);
    return;
  }
  try {
    const view = await deleteAward(row.id);
    rows.value = view.rows.map((item) => ({ ...item }));
    eligible.value = view.awardEligible ?? 1;
    campaignStatus.value = view.campaignStatus || "OPEN";
    node.value = view.node ?? null;
    ElMessage.success("已删除");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "删除失败");
  }
}

async function save(row: PerfAwardRow, status: string): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    const view = await saveAward({
      id: row.id,
      year: year.value,
      orgId: orgId.value,
      awardCode: row.awardCode,
      declaredAmt: row.declaredAmt,
      approvedAmt: row.approvedAmt,
      status,
      remark: row.remark,
    });
    rows.value = view.rows.map((item) => ({ ...item }));
    eligible.value = view.awardEligible ?? 1;
    campaignStatus.value = view.campaignStatus || "OPEN";
    node.value = view.node ?? null;
    ElMessage.success(status === "APPROVED" ? "已核定" : "已保存");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

function flatten(nodes: OrgNode[], into: OrgNode[]): void {
  for (const node of nodes) {
    if (node.fillable) {
      into.push(node);
    }
    if (node.children?.length) {
      flatten(node.children, into);
    }
  }
}

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (raw) {
    const user = JSON.parse(raw) as { fullAccess?: boolean; orgId?: number };
    fullAccess.value = !!user.fullAccess;
    selfOrgId.value = user.orgId;
  }
  const list: OrgNode[] = [];
  flatten(await fetchOrgTree(), list);
  orgs.value = list;
  orgId.value = fullAccess.value ? list[0]?.id : selfOrgId.value;
  await reload();
});
</script>
