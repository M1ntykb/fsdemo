<template>
  <div class="workbench">
    <div class="meta print-hide">
      <el-select v-model="templateId" placeholder="选择表单模板" style="width: 280px" @change="reloadSheet">
        <el-option v-for="tpl in templates" :key="tpl.id" :label="tpl.name" :value="tpl.id" />
      </el-select>
      <el-date-picker
        v-model="period"
        type="month"
        format="YYYY年MM月"
        value-format="YYYY-MM"
        @change="reloadSheet"
      />
      <span class="unit">{{ schema?.unit || "单位：万元" }}</span>
      <span class="catalog-hint">按模板 + 部门 + 账期填报；出纳仅本公司。</span>
    </div>
    <div class="toolbar print-hide">
      <div class="tool-group">
        <el-button @click="reloadSheet">刷新</el-button>
        <el-button type="primary" :disabled="!canEdit" @click="onSave">保存</el-button>
        <el-button :disabled="!canEdit" @click="onCalc">计算</el-button>
        <el-button v-hasPermi="['workbench:sheet:newMonth']" :disabled="!canEdit || !templateId" @click="onNewMonth">开新月并带上月</el-button>
        <el-button :disabled="!templateId" @click="openHistory">历史账期</el-button>
      </div>
      <div class="tool-group">
        <el-button :disabled="!canEdit" @click="addRow">增行</el-button>
        <el-button :disabled="!canEdit" @click="clearRow">清行</el-button>
        <el-button :disabled="!canEdit" @click="removeRow">删行</el-button>
      </div>
      <div class="tool-group">
        <el-button :disabled="!canEdit" @click="pickFile">导入表格</el-button>
        <el-button :disabled="!templateId" @click="onExport">导出</el-button>
      </div>
      <input ref="fileRef" class="file-hidden" type="file" accept=".xls,.xlsx" @change="onImport" />
    </div>
    <div v-if="schema?.meta?.length" class="meta print-hide">
      <label v-for="field in schema.meta" :key="field.key" class="form-meta-field">
        {{ field.label }}
        <el-input v-model="formMeta[field.key]" :disabled="!canEdit" style="width: 200px" />
      </label>
    </div>
    <div class="body">
      <aside class="sider print-hide">
        <el-input v-model="filter" placeholder="搜索单位" size="small" />
        <el-tree
          ref="treeRef"
          :data="tree"
          :props="{ label: 'name', children: 'children' }"
          :filter-node-method="filterNode"
          highlight-current
          default-expand-all
          node-key="id"
          @node-click="onNode"
        />
      </aside>
      <main class="main">
        <div class="sheet-pane">
          <div class="sheet-title">{{ title }}</div>
          <p v-if="!templateId" class="catalog-hint" style="padding: 16px">请先在「表单模板」上传表格生成模板，或在上方选择已有模板。</p>
          <SheetGrid
            v-else
            v-model:rows="rows"
            v-model:selected-index="selectedIndex"
            :extra-columns="[]"
            :readonly="!canEdit"
            :columns-override="gridColumns"
          />
        </div>
      </main>
    </div>
  </div>

    <el-dialog v-model="historyVisible" title="历史账期" width="480px">
      <el-table :data="periodList" size="small" highlight-current-row @row-click="onPickPeriod">
        <el-table-column prop="year" label="年" width="80" />
        <el-table-column prop="month" label="月" width="80" />
        <el-table-column prop="updatedBy" label="更新人" />
        <el-table-column prop="updatedAt" label="更新时间" min-width="160" />
      </el-table>
      <template #footer>
        <el-button @click="historyVisible = false">关闭</el-button>
      </template>
    </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox, ElTree } from "element-plus";
import SheetGrid from "../../components/SheetGrid.vue";
import { fetchOrgTree } from "../../api";
import {
  calculateFormSheet,
  exportFormXlsx,
  fetchFormPeriods,
  fetchFormSheet,
  fetchFormTemplates,
  importFormXlsx,
  openFormNewMonth,
  saveFormSheet,
  schemaToGridColumns,
  type FormPeriodItem,
  type FormSchema,
  type FormTemplate,
} from "../../formApi";
import type { LoginUser, OrgNode, SheetRow } from "../../types";

const route = useRoute();
const router = useRouter();
const user = ref<LoginUser | null>(null);
const tree = ref<OrgNode[]>([]);
const treeRef = ref<InstanceType<typeof ElTree>>();
const filter = ref("");
const templates = ref<FormTemplate[]>([]);
const templateId = ref<number>();
const period = ref("2026-08");
const currentOrgId = ref<number>(1);
const currentName = ref("请选择单位");
const currentFillable = ref(false);
const rows = ref<SheetRow[]>([]);
const selectedIndex = ref(0);
const schema = ref<FormSchema | null>(null);
const formMeta = reactive<Record<string, string>>({});
const fileRef = ref<HTMLInputElement | null>(null);
const historyVisible = ref(false);
const periodList = ref<FormPeriodItem[]>([]);


const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));
const gridColumns = computed(() => (schema.value ? schemaToGridColumns(schema.value) : []));
const canEdit = computed(() => {
  if (!user.value || !templateId.value || !currentFillable.value) {
    return false;
  }
  return user.value.fullAccess || currentOrgId.value === user.value.orgId;
});
const title = computed(() => {
  const name = schema.value?.title || templates.value.find((t) => t.id === templateId.value)?.name || "动态表单";
  return `${name} · ${currentName.value} · ${year.value}年${month.value}月`;
});


async function onNewMonth(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    await ElMessageBox.confirm(
      `将创建 ${year.value}年${month.value}月 实例，若有上期数据则带入。`,
      "开新月",
    );
    const data = await openFormNewMonth(templateId.value, year.value, month.value, currentOrgId.value);
    schema.value = data.schema;
    rows.value = data.rows ?? [];
    Object.keys(formMeta).forEach((k) => {
      delete formMeta[k];
    });
    const meta = (data.meta ?? {}) as Record<string, string>;
    for (const field of data.schema.meta ?? []) {
      formMeta[field.key] = String(meta[field.key] ?? "");
    }
    ElMessage.success("已开新月");
  } catch (e) {
    if (e === "cancel" || e === "close") {
      return;
    }
    ElMessage.error(e instanceof Error ? e.message : "开新月失败");
  }
}

async function openHistory(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    periodList.value = await fetchFormPeriods(templateId.value, currentOrgId.value);
    historyVisible.value = true;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法加载历史账期");
  }
}

async function onPickPeriod(row: FormPeriodItem): Promise<void> {
  const m = String(row.month).padStart(2, "0");
  period.value = `${row.year}-${m}`;
  historyVisible.value = false;
  await reloadSheet();
}

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (!raw) {
    await router.push("/login");
    return;
  }
  user.value = JSON.parse(raw) as LoginUser;
  tree.value = await fetchOrgTree();
  templates.value = (await fetchFormTemplates()).filter((tpl) => !tpl.bizCode);
  const q = route.query.templateId;
  if (typeof q === "string") {
    templateId.value = Number(q);
  } else if (templates.value.length > 0) {
    templateId.value = templates.value[0].id;
  }
  const first = findFillable(tree.value, user.value);
  if (first) {
    currentOrgId.value = first.id;
    currentName.value = first.name;
    currentFillable.value = first.fillable;
  }
  await reloadSheet();
});

watch(filter, (value) => {
  treeRef.value?.filter(value);
});

function filterNode(value: string, data: { name?: string }): boolean {
  if (!value) {
    return true;
  }
  return (data.name ?? "").includes(value);
}

function findFillable(nodes: OrgNode[], login: LoginUser): OrgNode | null {
  for (const node of nodes) {
    if (node.fillable && (login.fullAccess || node.id === login.orgId)) {
      return node;
    }
    const child = findFillable(node.children ?? [], login);
    if (child) {
      return child;
    }
  }
  return null;
}

function onNode(data: OrgNode): void {
  if (!data.fillable) {
    if (data.nodeType === "LEAF") {
      ElMessage.info("该节点非独立填报单位，请选择上级可填报单位。");
    }
    return;
  }
  currentOrgId.value = data.id;
  currentName.value = data.name;
  currentFillable.value = true;
  void reloadSheet();
}

async function reloadSheet(): Promise<void> {
  if (!templateId.value || !currentOrgId.value) {
    return;
  }
  try {
    const data = await fetchFormSheet(templateId.value, year.value, month.value, currentOrgId.value);
    schema.value = data.schema;
    rows.value = data.rows ?? [];
    Object.keys(formMeta).forEach((k) => {
      delete formMeta[k];
    });
    const meta = (data.meta ?? {}) as Record<string, string>;
    for (const field of data.schema.meta ?? []) {
      formMeta[field.key] = String(meta[field.key] ?? "");
    }
    selectedIndex.value = rows.value.findIndex((row) => row.kind === "DATA" || !row.kind);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法打开表单");
  }
}

async function onSave(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    const data = await saveFormSheet({
      templateId: templateId.value,
      year: year.value,
      month: month.value,
      orgId: currentOrgId.value,
      rows: rows.value,
      meta: { ...formMeta },
    });
    rows.value = data.rows;
    ElMessage.success("已保存");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function onCalc(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    const data = await calculateFormSheet({
      templateId: templateId.value,
      year: year.value,
      month: month.value,
      orgId: currentOrgId.value,
      rows: rows.value,
      meta: { ...formMeta },
    });
    rows.value = data.rows;
    ElMessage.success("已按模板公式计算");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "计算失败");
  }
}

function addRow(): void {
  const blank: SheetRow = { id: crypto.randomUUID(), kind: "DATA" };
  const idx = rows.value.findIndex((row) => row.kind === "TOTAL");
  if (idx >= 0) {
    rows.value = [...rows.value.slice(0, idx), blank, ...rows.value.slice(idx)];
    selectedIndex.value = idx;
    return;
  }
  rows.value = [...rows.value, blank];
  selectedIndex.value = rows.value.length - 1;
}

function clearRow(): void {
  const i = selectedIndex.value;
  if (i < 0 || !rows.value[i] || rows.value[i].kind === "TOTAL") {
    return;
  }
  const next = rows.value.map((row, idx) => {
    if (idx !== i) {
      return row;
    }
    return { id: row.id, kind: "DATA" } as SheetRow;
  });
  rows.value = next;
}

function removeRow(): void {
  const i = selectedIndex.value;
  if (i < 0 || !rows.value[i] || rows.value[i].kind === "TOTAL") {
    return;
  }
  rows.value = rows.value.filter((_, idx) => idx !== i);
  selectedIndex.value = Math.min(i, rows.value.length - 1);
}

function pickFile(): void {
  fileRef.value?.click();
}

async function onImport(ev: Event): Promise<void> {
  const input = ev.target as HTMLInputElement;
  const picked = input.files?.[0];
  input.value = "";
  if (!picked || !templateId.value) {
    return;
  }
  try {
    const data = await importFormXlsx(templateId.value, year.value, month.value, currentOrgId.value, picked);
    schema.value = data.schema;
    rows.value = data.rows;
    ElMessage.success("已导入");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "导入失败");
  }
}

async function onExport(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    await exportFormXlsx(templateId.value, year.value, month.value, currentOrgId.value);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "导出失败");
  }
}
</script>
