<template>
  <div class="workbench fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">人力资源数据</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" @change="reload" />
      <YearApprovalEntry v-model:context="approvalContext" :year="Number(yearText)" :prepare="prepareYearSubmit" @changed="reload" />
      <input ref="fileRef" class="file-hidden" type="file" accept=".xls,.xlsx" @change="onFile" />
      <el-button @click="fileRef?.click()">选择表格</el-button>
      <el-button type="primary" :disabled="!file || !preview || preview.locked || preview.duplicate || yearClosed" @click="onCommit">确认导入</el-button>
      <span class="unit">只接受 xls / xlsx</span>
    </div>
    <el-alert v-for="(warning, index) in preview?.warnings || []" :key="index" class="print-hide" type="warning" :closable="false" show-icon :title="warning" />
    <el-alert v-if="preview?.duplicate" class="print-hide" type="warning" :closable="false" show-icon title="该文件已在该年度导入过" />
    <el-alert v-if="preview?.locked" class="print-hide" type="warning" :closable="false" show-icon title="该考核年度已锁定" />
    <section class="perf-pane">
      <el-table :data="rows" border size="small" height="100%" empty-text="还没有预览">
        <el-table-column prop="sheetName" label="工作表" min-width="180" />
        <el-table-column prop="normalizedName" label="整理后的名称" min-width="140" />
        <el-table-column label="经营单位" min-width="200">
          <template #default="{ row }">
            <el-select v-model="row.orgId" clearable filterable placeholder="未匹配">
              <el-option v-for="org in preview?.orgOptions || []" :key="org.orgId" :label="org.orgName" :value="org.orgId" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="形态" width="90">
          <template #default="{ row }">{{ kindLabel(row.kind) }}</template>
        </el-table-column>
        <el-table-column label="经营者" width="100" align="right"><template #default="{ row }">{{ show(row.operatorCount) }}</template></el-table-column>
        <el-table-column label="员工" width="100" align="right"><template #default="{ row }">{{ show(row.employeeCount) }}</template></el-table-column>
        <el-table-column label="合计" width="100" align="right"><template #default="{ row }">{{ show(row.total) }}</template></el-table-column>
        <el-table-column label="提示" min-width="180">
          <template #default="{ row }">{{ (row.warnings || []).join("；") }}</template>
        </el-table-column>
      </el-table>
    </section>
    <section class="perf-pane">
      <h2 class="batch-title">导入批次</h2>
      <el-table :data="batches" border size="small" empty-text="这一年还没有导入">
        <el-table-column prop="fileName" label="文件" min-width="180" />
        <el-table-column prop="uploadedBy" label="导入人" width="120" />
        <el-table-column label="时间" min-width="160"><template #default="{ row }">{{ when(row.uploadedAt) }}</template></el-table-column>
        <el-table-column prop="matchedCount" label="写入" width="80" />
        <el-table-column prop="unmatchedCount" label="未写入" width="90" />
        <el-table-column label="" width="100">
          <template #default="{ row }"><el-button link @click="downloadHrBatch(row.id, row.fileName)">下载原件</el-button></template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import type { ApprovalSummary } from "../../approval/types";
import { commitHr, downloadHrBatch, fetchHrBatches, previewHr, type PerfHrBatch, type PerfHrPreview, type PerfHrSheet } from "../../perfApi";

type HrKind = PerfHrSheet["kind"];

const yearText = ref(String(new Date().getFullYear()));
const fileRef = ref<HTMLInputElement | null>(null);
const file = ref<File | null>(null);
const preview = ref<PerfHrPreview | null>(null);
const rows = ref<PerfHrSheet[]>([]);
const batches = ref<PerfHrBatch[]>([]);
const approvalContext = ref<ApprovalSummary | null>(null);
const yearClosed = computed(() => {
  const status = approvalContext.value?.status;
  return status === "RUNNING" || status === "APPROVED" || status === "ARCHIVED";
});

async function prepareYearSubmit(): Promise<void> {
  if (file.value && preview.value) {
    throw new Error("还有未确认的人力预览，请先导入或取消后再提交");
  }
}

function show(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(value)) {
    return "—";
  }
  return String(value);
}

function kindLabel(kind: HrKind): string {
  switch (kind) {
    case "SPLIT":
      return "两段";
    case "SINGLE":
      return "单值";
    case "NONE":
      return "未识别";
    default: {
      const unexpected: never = kind;
      return unexpected;
    }
  }
}

function when(value?: string | null): string {
  if (!value) {
    return "—";
  }
  return value.replace("T", " ").slice(0, 16);
}

async function reload(): Promise<void> {
  const year = Number(yearText.value);
  if (!Number.isFinite(year)) {
    return;
  }
  try {
    batches.value = await fetchHrBatches(year);
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "加载失败");
  }
}

async function onFile(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const picked = input.files?.[0] ?? null;
  input.value = "";
  file.value = picked;
  preview.value = null;
  rows.value = [];
  if (!picked) {
    return;
  }
  try {
    const view = await previewHr(Number(yearText.value), picked);
    preview.value = view;
    rows.value = view.sheets.map((sheet) => ({ ...sheet }));
  } catch (error) {
    file.value = null;
    ElMessage.error(error instanceof Error ? error.message : "预览失败");
  }
}

async function onCommit(): Promise<void> {
  if (!file.value || !preview.value) {
    return;
  }
  const chosen = rows.value
    .filter((row) => row.orgId != null && (row.kind === "SPLIT" || row.kind === "SINGLE"))
    .map((row) => ({ sheetName: row.sheetName, orgId: row.orgId as number }));
  try {
    await commitHr(file.value, { year: Number(yearText.value), rows: chosen });
    ElMessage.success("已导入");
    file.value = null;
    preview.value = null;
    rows.value = [];
    await reload();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "导入失败");
  }
}

onMounted(() => {
  void reload();
});
</script>

<style scoped>
.batch-title {
  margin: 16px 0 8px;
  font-size: 15px;
}
</style>
