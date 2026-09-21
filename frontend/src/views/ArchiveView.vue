<template>
  <section class="sys-page">
    <form class="search-panel" @submit.prevent="onPreview">
      <p class="page-lead">
        明细列与工作台相同。选择历史账期后，上传系统模板或既有测算表（可含多个单位工作表）；按工作表名称匹配子公司，写入该月明细。历史文件没有的合同三列导入后为空，可在工作台补录。机关财务归档后会按明细重算该月汇总。不会改当前项目台账。
      </p>
      <el-form :inline="true">
        <el-form-item label="账期">
          <el-date-picker
            v-model="period"
            type="month"
            format="YYYY年MM月"
            value-format="YYYY-MM"
            placeholder="选择年月"
          />
        </el-form-item>
        <el-form-item>
          <el-button @click="onTemplate">下载模板</el-button>
          <el-button @click="pickFile">选择 xlsx</el-button>
          <el-button type="primary" native-type="submit" :disabled="!file" :loading="previewing">预览匹配</el-button>
          <el-button v-hasPermi="['workbench:archive:import']" type="primary" :disabled="!canImport" :loading="importing" @click="onImport">导入归档</el-button>
        </el-form-item>
      </el-form>
      <p class="file-name">{{ file ? file.name : "未选择文件" }}</p>
      <input ref="fileRef" class="file-hidden" type="file" accept=".xlsx" @change="onFile" />
    </form>

    <div class="sys-table-card">
      <h3 class="card-title">工作表匹配</h3>
      <el-table v-loading="previewing" :data="preview?.sheets ?? []" empty-text="选择文件后预览匹配结果">
        <el-table-column prop="sheetName" label="工作表" min-width="140" />
        <el-table-column prop="resolvedName" label="解析单位" min-width="160" />
        <el-table-column prop="orgName" label="系统单位" min-width="160" />
        <el-table-column prop="rowCount" label="明细行" width="90" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="覆盖" width="80">
          <template #default="{ row }">{{ row.overwrite ? "是" : "—" }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="说明" min-width="200" />
      </el-table>
    </div>

    <div class="sys-table-card">
      <h3 class="card-title">已归档账期</h3>
      <el-table v-loading="loadingList" :data="periods" empty-text="尚无已归档账期">
        <el-table-column label="账期" width="140">
          <template #default="{ row }">{{ row.year }}年{{ String(row.month).padStart(2, "0") }}月</template>
        </el-table-column>
        <el-table-column prop="orgCount" label="单位数" width="100" />
        <el-table-column prop="rowCount" label="明细行" width="100" />
        <el-table-column prop="updatedAt" label="最近更新" min-width="180" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openPeriod(row.year, row.month)">打开工作台</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  downloadImportTemplate,
  fetchArchives,
  importArchive,
  previewArchive,
  type ArchivePeriod,
  type ArchivePreview,
  type ArchiveSheetStatus,
} from "../api";

const router = useRouter();
const fileRef = ref<HTMLInputElement | null>(null);
const period = ref("2026-08");
const file = ref<File | null>(null);
const previewing = ref(false);
const importing = ref(false);
const loadingList = ref(false);
const preview = ref<ArchivePreview | null>(null);
const periods = ref<ArchivePeriod[]>([]);

const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));
const canImport = computed(() => !!file.value && (preview.value?.matchedCount ?? 0) > 0);

onMounted(() => {
  void loadPeriods();
});

function pickFile(): void {
  fileRef.value?.click();
}

function onFile(ev: Event): void {
  const input = ev.target as HTMLInputElement;
  const picked = input.files?.[0] ?? null;
  input.value = "";
  file.value = picked;
  preview.value = null;
  if (picked) {
    void onPreview();
  }
}

async function loadPeriods(): Promise<void> {
  loadingList.value = true;
  try {
    periods.value = await fetchArchives();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法读取归档账期");
  } finally {
    loadingList.value = false;
  }
}

async function onTemplate(): Promise<void> {
  try {
    await downloadImportTemplate();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "下载失败");
  }
}

async function onPreview(): Promise<void> {
  if (!file.value) {
    ElMessage.warning("请先选择 xlsx 文件");
    return;
  }
  previewing.value = true;
  try {
    preview.value = await previewArchive(year.value, month.value, file.value);
    ElMessage.success(`可导入 ${preview.value.matchedCount} 家单位、${preview.value.matchedRows} 行`);
  } catch (e) {
    preview.value = null;
    ElMessage.error(e instanceof Error ? e.message : "预览失败");
  } finally {
    previewing.value = false;
  }
}

async function onImport(): Promise<void> {
  if (!file.value || !preview.value) {
    return;
  }
  const overwrite = preview.value.sheets.some((row) => row.overwrite);
  const tip = overwrite
    ? `将覆盖 ${year.value}年${month.value}月 已有明细（${preview.value.matchedCount} 家单位）。继续？`
    : `把 ${preview.value.matchedCount} 家单位写入 ${year.value}年${month.value}月？`;
  try {
    await ElMessageBox.confirm(tip, "导入归档");
  } catch {
    return;
  }
  importing.value = true;
  try {
    const result = await importArchive(year.value, month.value, file.value);
    preview.value = {
      year: result.year,
      month: result.month,
      matchedCount: result.importedCount,
      matchedRows: result.importedRows,
      sheets: result.sheets,
    };
    ElMessage.success(`已归档 ${result.importedCount} 家单位、${result.importedRows} 行`);
    await loadPeriods();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "归档失败");
  } finally {
    importing.value = false;
  }
}

function openPeriod(y: number, m: number): void {
  const value = `${y}-${String(m).padStart(2, "0")}`;
  void router.push({ path: "/", query: { period: value } });
}

function statusLabel(status: ArchiveSheetStatus): string {
  switch (status) {
    case "MATCHED":
      return "可导入";
    case "UNMATCHED":
      return "未匹配";
    case "SKIPPED":
      return "跳过";
    case "FORBIDDEN":
      return "无权限";
    default: {
      const _never: never = status;
      return _never;
    }
  }
}

function statusType(status: ArchiveSheetStatus): "success" | "warning" | "info" | "danger" {
  switch (status) {
    case "MATCHED":
      return "success";
    case "UNMATCHED":
      return "warning";
    case "SKIPPED":
      return "info";
    case "FORBIDDEN":
      return "danger";
    default: {
      const _never: never = status;
      return _never;
    }
  }
}
</script>
