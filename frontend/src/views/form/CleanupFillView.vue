<template>
  <div class="workbench">
    <nav class="sheet-tabs print-hide" aria-label="清理表页签">
      <button type="button" class="tab" :class="{ on: tab === 'CLEANUP_SELF' }" @click="setTab('CLEANUP_SELF')">自营</button>
      <button type="button" class="tab" :class="{ on: tab === 'CLEANUP_COOP' }" @click="setTab('CLEANUP_COOP')">合作</button>
    </nav>
    <div class="meta print-hide">
      <el-date-picker
        v-model="period"
        type="month"
        format="YYYY年MM月"
        value-format="YYYY-MM"
        @change="reloadSheet"
      />
      <span class="unit">{{ schema?.unit || "单位：万元" }}</span>
    </div>
    <PeriodBar v-if="periodStatus.applies" :status="periodStatus.status" :hint="periodStatus.hint" />
    <div class="toolbar print-hide">
      <div class="tool-group">
        <el-button @click="reloadSheet">刷新</el-button>
        <el-button type="primary" :disabled="!canEdit" @click="onSave">保存</el-button>
        <el-button :disabled="!canEdit" @click="onCalc">计算</el-button>
        <el-button :disabled="!canEdit" @click="onPull">从项目信息生成</el-button>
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
        <el-input v-model="formMeta[field.key]" :disabled="!canEdit" />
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
          <div class="sheet-title screen-hide">{{ title }}</div>
          <p v-if="!templateId" class="catalog-hint sheet-empty">正在加载内置清理表模板…</p>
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
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElTree } from "element-plus";
import SheetGrid from "../../components/SheetGrid.vue";
import PeriodBar from "../../components/PeriodBar.vue";
import { fetchOrgTree } from "../../api";
import {
  calculateFormSheet,
  exportFormXlsx,
  fetchFormSheet,
  fetchTemplateByCode,
  importFormXlsx,
  pullCleanupProjects,
  saveFormSheet,
  schemaToGridColumns,
  type FormSchema,
} from "../../formApi";
import type { LoginUser, OrgNode, PeriodStatus, SheetRow } from "../../types";

type CleanupTab = "CLEANUP_SELF" | "CLEANUP_COOP";

const route = useRoute();
const router = useRouter();
const user = ref<LoginUser | null>(null);
const tree = ref<OrgNode[]>([]);
const treeRef = ref<InstanceType<typeof ElTree>>();
const filter = ref("");
const tab = ref<CleanupTab>("CLEANUP_SELF");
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
const periodStatus = ref<PeriodStatus>({
  status: "DRAFT",
  returned: false,
  editable: true,
  applies: false,
  hint: "",
});

const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));
const gridColumns = computed(() => (schema.value ? schemaToGridColumns(schema.value) : []));
const canEdit = computed(() => {
  if (!user.value || !templateId.value || !currentFillable.value) {
    return false;
  }
  if (periodStatus.value.applies && !periodStatus.value.editable) {
    return false;
  }
  return user.value.fullAccess || currentOrgId.value === user.value.orgId;
});
const title = computed(() => `${tabLabel(tab.value)} · ${currentName.value} · ${year.value}年${month.value}月`);

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (!raw) {
    await router.push("/login");
    return;
  }
  user.value = JSON.parse(raw) as LoginUser;
  tree.value = await fetchOrgTree();
  const q = route.query.tab;
  if (q === "CLEANUP_COOP" || q === "CLEANUP_SELF") {
    tab.value = q;
  }
  const first = findFillable(tree.value, user.value);
  if (first) {
    currentOrgId.value = first.id;
    currentName.value = first.name;
    currentFillable.value = first.fillable;
  }
  await loadTemplate();
  await reloadSheet();
});

watch(filter, (value) => {
  treeRef.value?.filter(value);
});

function tabLabel(code: CleanupTab): string {
  switch (code) {
    case "CLEANUP_SELF":
      return "未结算收入清理表（自营）";
    case "CLEANUP_COOP":
      return "未结算收入清理表（合作）";
    default: {
      const neverTab: never = code;
      return neverTab;
    }
  }
}

function setTab(next: CleanupTab): void {
  tab.value = next;
  void loadTemplate().then(() => reloadSheet());
}

async function loadTemplate(): Promise<void> {
  try {
    const tpl = await fetchTemplateByCode(tab.value);
    templateId.value = tpl.id;
    schema.value = tpl.schema;
  } catch (e) {
    templateId.value = undefined;
    ElMessage.error(e instanceof Error ? e.message : "无法打开内置清理表");
  }
}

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
    periodStatus.value = data.periodStatus ?? {
      status: "DRAFT",
      returned: false,
      editable: true,
      applies: false,
      hint: "",
    };
    Object.keys(formMeta).forEach((k) => {
      delete formMeta[k];
    });
    const meta = (data.meta ?? {}) as Record<string, string>;
    for (const field of data.schema.meta ?? []) {
      formMeta[field.key] = String(meta[field.key] ?? "");
    }
    selectedIndex.value = rows.value.findIndex((row) => row.kind === "DATA" || !row.kind);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法打开清理表");
  }
}

async function onPull(): Promise<void> {
  try {
    const data = await pullCleanupProjects({
      bizCode: tab.value,
      year: year.value,
      month: month.value,
      orgId: currentOrgId.value,
    });
    schema.value = data.schema;
    rows.value = data.rows ?? [];
    ElMessage.success("已按项目信息生成，已有本年/本月清理金额会保留");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "生成失败");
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
  const keepId = rows.value[i].id;
  const keepProject = rows.value[i].projectId;
  rows.value = rows.value.map((row, idx) => {
    if (idx !== i) {
      return row;
    }
    return { id: keepId, kind: "DATA", projectId: keepProject } as SheetRow;
  });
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
