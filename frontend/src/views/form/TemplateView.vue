<template>
  <section class="sys-page">
    <form class="search-panel" @submit.prevent="onPreview">
      <p class="page-lead">
        上传任意 xls / xlsx。系统按「序号」定位表头，识别合并列、同行公式后生成填报模板。默认只保存表结构，不写入附件里的业务行。样例请用虚构数据；不要上传含真实合同、客户、金额的文件到仓库。
      </p>
      <el-form :inline="true">
        <el-form-item>
          <el-button @click="pickFile">选择表格</el-button>
          <el-button type="primary" native-type="submit" :disabled="!file" :loading="previewing">识别表头</el-button>
        </el-form-item>
      </el-form>
      <p class="file-name">{{ file ? file.name : "未选择文件" }}</p>
      <input ref="fileRef" class="file-hidden" type="file" accept=".xls,.xlsx" @change="onFile" />
    </form>

    <div v-if="previewSheets.length" class="sys-table-card">
      <h3 class="card-title">工作表</h3>
      <el-table :data="previewSheets" empty-text="没有可识别的工作表">
        <el-table-column label="生成" width="70">
          <template #default="{ row }">
            <el-checkbox v-model="row.selected" :disabled="!!row.skipReason" @change="onPreviewSelectChange" />
          </template>
        </el-table-column>
        <el-table-column prop="sheetName" label="工作表" min-width="180" />
        <el-table-column prop="title" label="识别标题" min-width="180" />
        <el-table-column prop="rowCount" label="数据行" width="90" />
        <el-table-column label="字段" width="80">
          <template #default="{ row }">{{ row.columns?.length ?? 0 }}</template>
        </el-table-column>
        <el-table-column prop="skipReason" label="说明" min-width="160" />
      </el-table>
    </div>

    <div v-if="selectedPreviewSheets.length" class="sys-table-card">
      <h3 class="card-title">字段确认</h3>
      <el-radio-group
        v-if="selectedPreviewSheets.length > 1"
        v-model="confirmSheetName"
        class="sheet-switch"
        size="small"
      >
        <el-radio-button v-for="s in selectedPreviewSheets" :key="s.sheetName" :label="s.sheetName">
          {{ s.sheetName }}
          <span class="sheet-switch-meta">({{ s.columns?.length ?? 0 }}列)</span>
        </el-radio-button>
      </el-radio-group>
      <p v-if="activeSheet" class="confirm-sheet-hint">
        当前：{{ activeSheet.sheetName }}
        <span v-if="selectedPreviewSheets.length > 1"> · 共勾选 {{ selectedPreviewSheets.length }} 张，切换上方页签可改各表字段</span>
      </p>
      <el-form v-if="activeSheet" :inline="true" class="form-confirm-meta">
        <el-form-item label="模板名称">
          <el-input v-model="templateName" style="width: 260px" :placeholder="activeSheet.title || activeSheet.sheetName" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="importData">同时导入数据行</el-checkbox>
        </el-form-item>
        <el-form-item v-if="importData" label="账期">
          <el-date-picker v-model="period" type="month" format="YYYY年MM月" value-format="YYYY-MM" />
        </el-form-item>
        <el-form-item v-if="importData" label="部门">
          <el-tree-select
            v-model="importOrgId"
            :data="orgTree"
            :props="{ value: 'id', label: 'name', children: 'children' }"
            check-strictly
            filterable
            style="width: 220px"
          />
        </el-form-item>
        <el-form-item>
          <el-button v-hasPermi="['form:template:add']" type="primary" :loading="saving" @click="onSave">保存模板</el-button>
        </el-form-item>
      </el-form>
      <el-table v-if="activeSheet?.columns?.length" :data="activeSheet.columns" max-height="420">
        <el-table-column prop="key" label="标识" width="90" />
        <el-table-column label="分组" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.group" placeholder="分组名" />
          </template>
        </el-table-column>
        <el-table-column label="列名" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.label" />
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <el-select v-model="row.input" style="width: 100%">
              <el-option label="文本" value="text" />
              <el-option label="数值" value="number" />
              <el-option label="日期" value="date" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="公式" min-width="200">
          <template #default="{ row }">
            <el-input
              :model-value="row.formula ?? ''"
              @update:model-value="(v: string) => (row.formula = v)"
              placeholder="同行公式，可空"
            />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-if="editing" class="sys-table-card">
      <h3 class="card-title">编辑模板 · {{ editing.name }}</h3>
      <el-form :inline="true" class="form-confirm-meta">
        <el-form-item label="模板名称">
          <el-input v-model="editName" style="width: 260px" />
        </el-form-item>
        <el-form-item>
          <el-button v-hasPermi="['form:template:edit']" type="primary" :loading="editSaving" @click="onEditSave">保存修改</el-button>
          <el-button @click="cancelEdit">取消</el-button>
        </el-form-item>
      </el-form>
      <el-table v-if="editColumns.length" :data="editColumns" max-height="420">
        <el-table-column prop="key" label="标识" width="90" />
        <el-table-column label="分组" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.group" placeholder="分组名" />
          </template>
        </el-table-column>
        <el-table-column label="列名" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.label" />
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <el-select v-model="row.input" style="width: 100%">
              <el-option label="文本" value="text" />
              <el-option label="数值" value="number" />
              <el-option label="日期" value="date" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="公式" min-width="200">
          <template #default="{ row }">
            <el-input
              :model-value="row.formula ?? ''"
              @update:model-value="(v: string) => (row.formula = v)"
              placeholder="同行公式，可空"
            />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="sys-table-card">
      <h3 class="card-title">已保存模板</h3>
      <el-table v-loading="loadingList" :data="templates" empty-text="尚未保存模板">
        <el-table-column prop="name" label="名称" min-width="180" />
        <el-table-column prop="sourceSheet" label="来源工作表" min-width="160" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ row.bizCode ? "内置" : "自定义" }}</template>
        </el-table-column>
        <el-table-column label="列数" width="80">
          <template #default="{ row }">{{ row.schema?.columns?.length ?? 0 }}</template>
        </el-table-column>
        <el-table-column prop="createdBy" label="创建人" width="100" />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button v-hasPermi="['form:template:edit']" link type="primary" @click="startEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="goFill(row)">去填报</el-button>
            <el-button v-hasPermi="['form:template:remove']" link type="danger" :disabled="!!row.bizCode" @click="onRemove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { fetchOrgTree } from "../../api";
import {
  createFormTemplate,
  deleteFormTemplate,
  fetchFormTemplates,
  importFormXlsx,
  previewFormTemplate,
  updateFormTemplate,
  type FormColumn,
  type FormPreviewSheet,
  type FormTemplate,
} from "../../formApi";
import type { OrgNode } from "../../types";

const router = useRouter();
const fileRef = ref<HTMLInputElement | null>(null);
const file = ref<File | null>(null);
const previewing = ref(false);
const saving = ref(false);
const loadingList = ref(false);
const previewSheets = ref<FormPreviewSheet[]>([]);
const templates = ref<FormTemplate[]>([]);
const templateName = ref("");
const importData = ref(false);
const period = ref("2026-08");
const importOrgId = ref<number>();
const orgTree = ref<OrgNode[]>([]);
const confirmSheetName = ref("");

const editing = ref<FormTemplate | null>(null);
const editName = ref("");
const editColumns = ref<FormColumn[]>([]);
const editSaving = ref(false);

const selectedPreviewSheets = computed(() =>
  previewSheets.value.filter((s) => s.selected && !s.skipReason && (s.columns?.length ?? 0) > 0),
);

const activeSheet = computed(
  () => selectedPreviewSheets.value.find((s) => s.sheetName === confirmSheetName.value) ?? selectedPreviewSheets.value[0] ?? null,
);

watch(selectedPreviewSheets, (list) => {
  if (!list.length) {
    confirmSheetName.value = "";
    return;
  }
  if (!list.some((s) => s.sheetName === confirmSheetName.value)) {
    confirmSheetName.value = list[0].sheetName;
    if (list.length === 1) {
      templateName.value = list[0].title || list[0].sheetName || templateName.value;
    }
  }
});

watch(confirmSheetName, (name) => {
  const sheet = selectedPreviewSheets.value.find((s) => s.sheetName === name);
  if (sheet && selectedPreviewSheets.value.length === 1) {
    templateName.value = sheet.title || sheet.sheetName || templateName.value;
  }
});

onMounted(() => {
  void loadTemplates();
  void fetchOrgTree().then((tree) => {
    orgTree.value = tree;
  });
});

function pickFile(): void {
  fileRef.value?.click();
}

function onFile(ev: Event): void {
  const input = ev.target as HTMLInputElement;
  file.value = input.files?.[0] ?? null;
  input.value = "";
  previewSheets.value = [];
  confirmSheetName.value = "";
  if (file.value) {
    void onPreview();
  }
}

function onPreviewSelectChange(): void {
  // watcher on selectedPreviewSheets handles confirmSheetName
}

async function onPreview(): Promise<void> {
  if (!file.value) {
    return;
  }
  previewing.value = true;
  try {
    const res = await previewFormTemplate(file.value);
    previewSheets.value = (res.sheets ?? []).map((s) => ({ ...s, selected: Boolean(s.selected && !s.skipReason) }));
    const first = previewSheets.value.find((s) => s.selected && !s.skipReason);
    confirmSheetName.value = first?.sheetName ?? "";
    templateName.value = first?.title || first?.sheetName || "";
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "识别失败");
  } finally {
    previewing.value = false;
  }
}

async function onSave(): Promise<void> {
  const targets = selectedPreviewSheets.value;
  if (targets.length === 0) {
    ElMessage.warning("请勾选要生成的工作表");
    return;
  }
  if (importData.value && (!importOrgId.value || !period.value)) {
    ElMessage.warning("导入数据需要选择账期和部门");
    return;
  }
  saving.value = true;
  try {
    for (const sheet of targets) {
      const name =
        targets.length === 1
          ? templateName.value || sheet.title || sheet.sheetName
          : sheet.title || sheet.sheetName;
      const created = await createFormTemplate({
        name,
        sourceSheet: sheet.sheetName,
        schema: {
          title: sheet.title || sheet.sheetName,
          unit: sheet.unit || "万元",
          meta: sheet.meta ?? [],
          columns: sheet.columns ?? [],
        },
      });
      if (importData.value && file.value && importOrgId.value) {
        const year = Number(period.value.slice(0, 4));
        const month = Number(period.value.slice(5, 7));
        await importFormXlsx(created.id, year, month, importOrgId.value, file.value);
      }
    }
    ElMessage.success(importData.value ? "模板已保存并导入数据" : "模板已保存");
    await loadTemplates();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  } finally {
    saving.value = false;
  }
}

async function loadTemplates(): Promise<void> {
  loadingList.value = true;
  try {
    templates.value = await fetchFormTemplates();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法读取模板");
  } finally {
    loadingList.value = false;
  }
}

function startEdit(row: FormTemplate): void {
  editing.value = row;
  editName.value = row.name;
  editColumns.value = (row.schema?.columns ?? []).map((c) => ({ ...c }));
  // scroll into view of edit card
  requestAnimationFrame(() => {
    document.querySelector(".sys-table-card:nth-last-child(2)")?.scrollIntoView({ behavior: "smooth", block: "start" });
  });
}

function cancelEdit(): void {
  editing.value = null;
  editName.value = "";
  editColumns.value = [];
}

async function onEditSave(): Promise<void> {
  if (!editing.value) {
    return;
  }
  if (!editName.value.trim()) {
    ElMessage.warning("请填写模板名称");
    return;
  }
  editSaving.value = true;
  try {
    const schema = {
      title: editing.value.schema?.title || editName.value.trim(),
      unit: editing.value.schema?.unit || "万元",
      meta: editing.value.schema?.meta ?? [],
      columns: editColumns.value,
    };
    await updateFormTemplate(editing.value.id, { name: editName.value.trim(), schema });
    ElMessage.success("模板已更新");
    cancelEdit();
    await loadTemplates();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  } finally {
    editSaving.value = false;
  }
}

function goFill(row: FormTemplate): void {
  if (row.bizCode === "CLEANUP_TICKET") {
    void router.push("/month/cleanup/tickets");
    return;
  }
  if (row.bizCode === "CLEANUP_SELF" || row.bizCode === "CLEANUP_COOP") {
    void router.push({ path: "/month/cleanup", query: { tab: row.bizCode } });
    return;
  }
  void router.push({ path: "/month/forms", query: { templateId: String(row.id) } });
}

async function onRemove(row: FormTemplate): Promise<void> {
  try {
    await ElMessageBox.confirm(`删除模板「${row.name}」？已有填报数据时无法删除。`, "删除模板");
    await deleteFormTemplate(row.id);
    ElMessage.success("已删除");
    if (editing.value?.id === row.id) {
      cancelEdit();
    }
    await loadTemplates();
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}
</script>

<style scoped>
.sheet-switch {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.sheet-switch-meta {
  opacity: 0.65;
  margin-left: 4px;
}
.confirm-sheet-hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.file-hidden {
  display: none;
}
</style>
