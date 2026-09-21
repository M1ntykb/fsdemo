<template>
  <div class="workbench">
    <nav class="sheet-tabs print-hide" aria-label="填报页签">
      <button type="button" class="tab" :class="{ on: page === 'sheet' && kind === 'PROJECT' }" @click="openProjectTab">项目信息</button>
      <button type="button" class="tab" :class="{ on: page === 'sheet' && (kind === 'DETAIL' || kind === 'OVERVIEW') }" @click="openDetailTab">明细</button>
      <button
        v-if="user?.fullAccess"
        type="button"
        class="tab"
        :class="{ on: page === 'sheet' && kind === 'SUMMARY' }"
        @click="page = 'sheet'; openSummary()"
      >
        汇总
      </button>
      <button type="button" class="tab" :class="{ on: page === 'trail' }" @click="openTrail">过程流痕</button>
    </nav>
    <div v-if="page === 'sheet'" class="meta print-hide">
      <el-tag type="primary">{{ sheetTag }}</el-tag>
      <el-date-picker
        v-model="period"
        type="month"
        format="YYYY年MM月"
        value-format="YYYY-MM"
        :disabled="kind === 'PROJECT'"
        @change="reloadAll"
      />
      <span class="unit">单位：万元</span>
      <span v-if="kind === 'PROJECT'" class="catalog-hint">项目台账不随账期；按项目卡片维护，合同情况供收入明细引用</span>
      <span v-else-if="kind === 'DETAIL'" class="catalog-hint">合同情况来自项目信息；结算与成本等月度列在本表填写</span>
    </div>
    <div v-if="page === 'sheet'" class="toolbar print-hide">
      <div class="tool-group">
        <el-button @click="reloadAll">刷新</el-button>
        <el-button type="primary" :disabled="kind === 'OVERVIEW' || !canEditCurrent" @click="onSave">保存</el-button>
        <el-button :disabled="kind === 'OVERVIEW'" @click="onCalc">计算</el-button>
      </div>
      <div class="tool-group">
        <el-button :disabled="!canEditCurrent || !canEditRows" @click="addRow">增行</el-button>
        <el-button :disabled="!canEditCurrent || kind === 'OVERVIEW'" @click="addColumn">增列</el-button>
        <el-button :disabled="!canEditCurrent || !canEditRows" @click="clearRow">清行</el-button>
        <el-button :disabled="!canEditCurrent || !canEditRows" @click="removeRow">删行</el-button>
        <el-button :disabled="!canEditCurrent || extraColumns.length === 0 || kind === 'OVERVIEW'" @click="removeColumn">删列</el-button>
      </div>
      <div class="tool-group">
        <el-button :disabled="kind === 'OVERVIEW' || kind === 'PROJECT' || !canEditCurrent" @click="onImportPrev">导入上月</el-button>
        <el-button :disabled="kind !== 'DETAIL' || !canEditCurrent" @click="onPickXlsx">导入xlsx</el-button>
        <el-button :disabled="kind !== 'DETAIL'" @click="onTemplate">下载模板</el-button>
        <el-button :disabled="kind !== 'DETAIL' || !canEditCurrent" @click="onPullProjects">从项目信息生成明细</el-button>
        <el-button :disabled="kind === 'OVERVIEW'" @click="onExport">导出</el-button>
        <el-button :disabled="kind === 'OVERVIEW'" @click="onPrint">打印</el-button>
      </div>
      <div class="tool-group">
        <el-button v-hasPermi="['workbench:sheet:newMonth']" @click="onNewMonth">开新月并带上月</el-button>
        <el-button @click="showOverview = true; kind = 'OVERVIEW'">各公司总览</el-button>
        <el-button v-if="user?.fullAccess" @click="openSummary">汇总大表</el-button>
      </div>
      <input ref="xlsxRef" class="file-hidden" type="file" accept=".xlsx" @change="onXlsx" />
    </div>
    <div v-if="page === 'sheet'" class="body">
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
        <div v-if="showOverview" class="overview">
          <h3>各公司小表总览 {{ year }}年{{ month }}月</h3>
          <el-table :data="overview" height="100%" @row-click="onOverviewRow">
            <el-table-column prop="orgName" label="单位" min-width="180" />
            <el-table-column prop="branch" label="分院" width="120">
              <template #default="{ row }">{{ branchLabel(row.branch) }}</template>
            </el-table-column>
            <el-table-column prop="rowCount" label="明细行数" width="100" />
            <el-table-column prop="exists" label="本月已建表" width="110">
              <template #default="{ row }">{{ row.exists ? "是" : "否" }}</template>
            </el-table-column>
            <el-table-column label="操作" width="200">
              <template #default="{ row }">
                <el-button type="primary" link @click.stop="openOrg(row, 'PROJECT')">项目信息</el-button>
                <el-button type="primary" link @click.stop="openOrg(row, 'DETAIL')">收入明细</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <div v-else class="sheet-pane">
          <div class="sheet-title">{{ title }}</div>
          <ProjectCatalog
            v-if="kind === 'PROJECT'"
            v-model:rows="rows"
            v-model:selected-index="selectedIndex"
            :extra-columns="extraColumns"
            :readonly="!canEditCurrent"
            :org-name="currentName"
          />
          <SheetGrid
            v-else
            v-model:rows="rows"
            v-model:selected-index="selectedIndex"
            :extra-columns="extraColumns"
            :readonly="!canEditCurrent"
            :schema="gridSchema"
            :projects="projects"
          />
        </div>
      </main>
    </div>
    <TrailPanel v-else-if="user" ref="trailRef" :user="user" />
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage, ElMessageBox, ElTree } from "element-plus";
import SheetGrid from "../components/SheetGrid.vue";
import ProjectCatalog from "../components/ProjectCatalog.vue";
import TrailPanel from "../components/TrailPanel.vue";
import {
  calculateSheet,
  downloadImportTemplate,
  fetchOrgTree,
  fetchOverview,
  fetchSheet,
  importPrevMonth,
  importXlsxFile,
  openNewMonth,
  pullProjects,
  recordTrail,
  saveSheet,
  type OverviewItem,
} from "../api";
import type { ExtraColumn, LoginUser, OrgNode, ProjectOption, SheetRow, SheetView } from "../types";
import { DETAIL_COLUMNS, PROJECT_COLUMNS, PROJECT_PICKER_COLUMN } from "../sheetColumns";

type WorkbenchKind = "OVERVIEW" | "DETAIL" | "SUMMARY" | "PROJECT";
type CompanyKind = "DETAIL" | "PROJECT";

function parsePeriod(raw: string): string | null {
  return /^\d{4}-\d{2}$/.test(raw) ? raw : null;
}

const router = useRouter();
const route = useRoute();
const user = ref<LoginUser | null>(null);
const tree = ref<OrgNode[]>([]);
const treeRef = ref<InstanceType<typeof ElTree>>();
const trailRef = ref<{ search: () => Promise<void> } | null>(null);
const xlsxRef = ref<HTMLInputElement | null>(null);
const filter = ref("");
const queryPeriod = route.query.period;
const period = ref(typeof queryPeriod === "string" && parsePeriod(queryPeriod) ? queryPeriod : "2026-08");
const overview = ref<OverviewItem[]>([]);
const rows = ref<SheetRow[]>([]);
const extraColumns = ref<ExtraColumn[]>([]);
const projects = ref<ProjectOption[]>([]);
const selectedIndex = ref(-1);
const showOverview = ref(true);
const kind = ref<WorkbenchKind>("OVERVIEW");
const preferredKind = ref<CompanyKind>("PROJECT");
const currentFillable = ref(false);
const page = ref<"sheet" | "trail">("sheet");
const currentOrgId = ref<number>(1);
const currentName = ref("各公司总览");

const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));

const canEditRows = computed(() => kind.value === "DETAIL" || kind.value === "PROJECT");

const canEditCurrent = computed(() => {
  if (!user.value) {
    return false;
  }
  if (kind.value === "OVERVIEW") {
    return false;
  }
  if (user.value.fullAccess) {
    return true;
  }
  return canEditRows.value && currentOrgId.value === user.value.orgId;
});

const gridSchema = computed<"detail" | "project" | "summary">(() => {
  if (kind.value === "PROJECT") {
    return "project";
  }
  if (kind.value === "SUMMARY") {
    return "summary";
  }
  return "detail";
});

const sheetTag = computed(() => {
  switch (kind.value) {
    case "PROJECT":
      return "项目信息子表";
    case "SUMMARY":
      return "汇总大表";
    case "DETAIL":
      return "未结算收入明细表";
    case "OVERVIEW":
      return "各公司总览";
    default: {
      const _never: never = kind.value;
      return _never;
    }
  }
});

const title = computed(() => {
  switch (kind.value) {
    case "SUMMARY":
      return `未结算收入明细表 · 汇总 · ${year.value}年${month.value}月`;
    case "PROJECT":
      return `项目信息 · ${currentName.value}（合同情况台账）`;
    case "DETAIL":
      return `未结算收入明细表 · ${currentName.value} · ${year.value}年${month.value}月`;
    case "OVERVIEW":
      return `各公司小表总览 ${year.value}年${month.value}月`;
    default: {
      const _never: never = kind.value;
      return _never;
    }
  }
});

function apiKind(): "DETAIL" | "SUMMARY" | "PROJECT" {
  if (kind.value === "SUMMARY") {
    return "SUMMARY";
  }
  if (kind.value === "PROJECT") {
    return "PROJECT";
  }
  return "DETAIL";
}

function applyPayload(data: SheetView): void {
  const keepId = selectedIndex.value >= 0 ? rows.value[selectedIndex.value]?.id : undefined;
  rows.value = data.rows;
  extraColumns.value = data.extraColumns ?? extraColumns.value;
  if (data.projects) {
    projects.value = data.projects;
  }
  const kept = keepId ? data.rows.findIndex((row) => row.id === keepId) : -1;
  if (kept >= 0) {
    selectedIndex.value = kept;
    return;
  }
  selectedIndex.value = data.rows.findIndex((row) => row.kind === "DATA" || !row.kind);
}

function branchLabel(code: string): string {
  switch (code) {
    case "WATER":
      return "水文地质分院";
    case "ENG":
      return "工程勘察分院";
    case "ENV":
      return "环境地质分院";
    case "NONE":
      return "—";
    default: {
      return code;
    }
  }
}

function filterNode(value: string, data: { name?: string }): boolean {
  if (!value) {
    return true;
  }
  return (data.name ?? "").includes(value);
}

watch(filter, (value) => {
  treeRef.value?.filter(value);
});

watch(
  () => route.query.period,
  (value) => {
    const next = typeof value === "string" ? parsePeriod(value) : null;
    if (next && next !== period.value) {
      period.value = next;
      void reloadAll();
    }
  },
);

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (!raw) {
    await router.push("/login");
    return;
  }
  user.value = JSON.parse(raw) as LoginUser;
  tree.value = await fetchOrgTree();
  await reloadAll();
});

async function reloadAll(): Promise<void> {
  overview.value = await fetchOverview(year.value, month.value);
  if (kind.value === "DETAIL" || kind.value === "SUMMARY" || kind.value === "PROJECT") {
    await loadSheet();
  }
}

async function loadSheet(): Promise<void> {
  const data = await fetchSheet(year.value, month.value, currentOrgId.value, apiKind());
  applyPayload(data);
}

function openCompanySheet(orgId: number, name: string, nextKind: CompanyKind, actionDetail: string): void {
  showOverview.value = false;
  currentFillable.value = true;
  preferredKind.value = nextKind;
  kind.value = nextKind;
  currentOrgId.value = orgId;
  currentName.value = name;
  void loadSheet().then(() => note("OPEN", actionDetail));
}

function onNode(node: OrgNode): void {
  if (!node.fillable && node.nodeType === "LEAF") {
    ElMessage.info("该节点非独立填报单位，请选择上级可填报单位。");
    return;
  }
  if (node.fillable) {
    const nextKind: CompanyKind = preferredKind.value === "DETAIL" ? "DETAIL" : "PROJECT";
    openCompanySheet(node.id, node.name, nextKind, nextKind === "PROJECT" ? "打开项目信息" : "打开明细");
    return;
  }
  if (node.nodeType === "HQ" || node.name.includes("机关")) {
    return;
  }
  showOverview.value = true;
  currentFillable.value = false;
  kind.value = "OVERVIEW";
}

function openOrg(row: OverviewItem, nextKind: CompanyKind = "DETAIL"): void {
  openCompanySheet(row.orgId, row.orgName, nextKind, nextKind === "PROJECT" ? "打开项目信息" : "打开明细");
}

function onOverviewRow(row: OverviewItem): void {
  openOrg(row, preferredKind.value);
}

function openDetailTab(): void {
  page.value = "sheet";
  preferredKind.value = "DETAIL";
  if (currentFillable.value) {
    kind.value = "DETAIL";
    showOverview.value = false;
    void loadSheet().then(() => note("OPEN", "打开明细"));
    return;
  }
  showOverview.value = true;
  kind.value = "OVERVIEW";
}

function openProjectTab(): void {
  page.value = "sheet";
  preferredKind.value = "PROJECT";
  if (currentFillable.value) {
    kind.value = "PROJECT";
    showOverview.value = false;
    void loadSheet().then(() => note("OPEN", "打开项目信息"));
    return;
  }
  showOverview.value = true;
  kind.value = "OVERVIEW";
  ElMessage.info("请选择左侧单位维护项目信息");
}

function openSummary(): void {
  showOverview.value = false;
  currentFillable.value = false;
  kind.value = "SUMMARY";
  currentOrgId.value = 1;
  currentName.value = "汇总";
  void loadSheet().then(() => note("OPEN", "打开汇总"));
}

function openTrail(): void {
  page.value = "trail";
  void nextTick(() => {
    void trailRef.value?.search();
  });
}

function addRow(): void {
  const next: SheetRow = {
    id: crypto.randomUUID(),
    kind: "DATA",
    seq: rows.value.filter((r) => r.kind === "DATA" || !r.kind).length + 1,
  };
  const copy = [...rows.value];
  const totalIdx = copy.findIndex((r) => r.kind === "TOTAL");
  if (totalIdx >= 0) {
    copy.splice(totalIdx, 0, next);
    selectedIndex.value = totalIdx;
  } else {
    copy.push(next);
    selectedIndex.value = copy.length - 1;
  }
  rows.value = copy;
  void note("ADD_ROW", "增行");
}

function selectedDataIndex(): number {
  if (selectedIndex.value >= 0) {
    const row = rows.value[selectedIndex.value];
    if (row && (row.kind === "DATA" || !row.kind)) {
      return selectedIndex.value;
    }
  }
  return rows.value.map((r, i) => ({ r, i })).filter((x) => x.r.kind === "DATA" || !x.r.kind).at(-1)?.i ?? -1;
}

function removeRow(): void {
  const index = selectedDataIndex();
  if (index < 0) {
    return;
  }
  rows.value = rows.value.filter((_, i) => i !== index);
  selectedIndex.value = -1;
  void note("DELETE_ROW", "删行");
}

function clearRow(): void {
  const index = selectedDataIndex();
  if (index < 0) {
    ElMessage.warning(kind.value === "PROJECT" ? "请先点选要清空的项目" : "请先点选要清空的明细行");
    return;
  }
  const keep = new Set(["id", "kind", "seq", "orgId", "projectId"]);
  const next = rows.value.map((row, i) => {
    if (i !== index) {
      return row;
    }
    const cleared: SheetRow = { id: row.id, kind: row.kind, seq: row.seq };
    for (const key of Object.keys(row)) {
      if (!keep.has(key)) {
        cleared[key] = null;
      }
    }
    return cleared;
  });
  rows.value = next;
  void note("CLEAR_ROW", "清行");
}

async function addColumn(): Promise<void> {
  if (extraColumns.value.length >= 12) {
    ElMessage.warning("自增列最多 12 列");
    return;
  }
  try {
    const { value } = await ElMessageBox.prompt("列名用于自行写小计等，计算时不会覆盖。最多 30 字。", "增列", {
      inputPattern: /\S+/,
      inputErrorMessage: "请填写列名",
      confirmButtonText: "添加数字列",
    });
    const label = String(value).trim().slice(0, 30);
    extraColumns.value = [
      ...extraColumns.value,
      { key: `extra_${crypto.randomUUID().replaceAll("-", "").slice(0, 8)}`, label, input: "number" },
    ];
    void note("ADD_COL", label);
  } catch {
    /* cancel */
  }
}

async function removeColumn(): Promise<void> {
  const last = extraColumns.value.at(-1);
  if (!last) {
    return;
  }
  try {
    await ElMessageBox.confirm(`删除自增列「${last.label}」？标准测算列不会删除。`, "删列");
    extraColumns.value = extraColumns.value.slice(0, -1);
    rows.value = rows.value.map((row) => {
      const next = { ...row };
      delete next[last.key];
      return next;
    });
    void note("DELETE_COL", last.label);
  } catch {
    /* cancel */
  }
}


function findDuplicateProjectId(list: SheetRow[]): string | null {
  const seen = new Set<string>();
  for (const row of list) {
    const kind = String(row.kind ?? "DATA");
    if (kind === "TOTAL" || kind === "SUBTOTAL" || kind === "UNIT") {
      continue;
    }
    const pid = row.projectId != null && String(row.projectId).trim() !== "" ? String(row.projectId) : "";
    if (!pid) {
      continue;
    }
    if (seen.has(pid)) {
      return pid;
    }
    seen.add(pid);
  }
  return null;
}

async function onSave(): Promise<void> {
  try {
    if (kind.value === "DETAIL" || apiKind() === "DETAIL") {
      const dup = findDuplicateProjectId(rows.value);
      if (dup) {
        ElMessage.error("同一单位同一账期下，同一项目只能有一行明细");
        return;
      }
    }
    const data = await saveSheet(year.value, month.value, currentOrgId.value, apiKind(), rows.value, extraColumns.value);
    applyPayload(data);
    ElMessage.success("已保存");
    overview.value = await fetchOverview(year.value, month.value);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function onCalc(): Promise<void> {
  try {
    const data = await calculateSheet(year.value, month.value, currentOrgId.value, apiKind(), rows.value, extraColumns.value);
    applyPayload(data);
    ElMessage.success("已计算");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "计算失败");
  }
}

async function onImportPrev(): Promise<void> {
  try {
    await ElMessageBox.confirm("用上月同一张表覆盖本月当前表？", "导入上月");
    const data = await importPrevMonth(year.value, month.value, currentOrgId.value, apiKind());
    applyPayload(data);
    ElMessage.success("已导入上月");
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}

function onPickXlsx(): void {
  xlsxRef.value?.click();
}

async function onXlsx(ev: Event): Promise<void> {
  const input = ev.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = "";
  if (!file) {
    return;
  }
  try {
    const data = await importXlsxFile(year.value, month.value, currentOrgId.value, file);
    applyPayload(data);
    ElMessage.success("已导入脱敏模板数据");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "导入失败");
  }
}

async function onTemplate(): Promise<void> {
  try {
    await downloadImportTemplate();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "下载失败");
  }
}

async function onPullProjects(): Promise<void> {
  try {
    await ElMessageBox.confirm(
      "按该单位项目信息台账生成本月收入明细：每个项目一行。已关联同一项目的结算、成本等月度列会保留；未关联项目的明细行会被丢掉。",
      "从项目信息生成明细",
    );
    const data = await pullProjects(year.value, month.value, currentOrgId.value);
    applyPayload(data);
    ElMessage.success("已按项目信息生成明细");
  } catch (e) {
    if (e === "cancel" || e === "close") {
      return;
    }
    ElMessage.error(e instanceof Error ? e.message : "从项目信息生成失败");
  }
}

async function onNewMonth(): Promise<void> {
  try {
    await ElMessageBox.confirm(`将创建 ${year.value}年${month.value}月 的表，并带入上一月数据（若有）。`, "开新月");
    const res = await openNewMonth(year.value, month.value);
    ElMessage.success(`已复制 ${res.copied} 张上月表`);
    await reloadAll();
  } catch {
    /* cancel */
  }
}

async function onExport(): Promise<void> {
  const baseCols =
    kind.value === "PROJECT"
      ? PROJECT_COLUMNS
      : kind.value === "DETAIL"
        ? [DETAIL_COLUMNS[0], PROJECT_PICKER_COLUMN, ...DETAIL_COLUMNS.slice(1)]
        : DETAIL_COLUMNS;
  const cols = [...baseCols, ...extraColumns.value.map((c) => ({ key: c.key, label: c.label }))];
  const lines = [
    cols.map((c) => csvCell(c.label)).join(","),
    ...rows.value.map((row) => cols.map((c) => csvCell(row[c.key])).join(",")),
  ];
  const blob = new Blob(["\uFEFF" + lines.join("\n")], { type: "text/csv;charset=utf-8" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download =
    kind.value === "PROJECT"
      ? `项目信息-${currentName.value}.csv`
      : `${currentName.value}-${year.value}${String(month.value).padStart(2, "0")}.csv`;
  a.click();
  URL.revokeObjectURL(a.href);
  void note("EXPORT", "导出当前表");
}

function onPrint(): void {
  void note("PRINT", "打印当前表");
  window.print();
}

function csvCell(value: unknown): string {
  const text = value == null ? "" : String(value);
  return `"${text.replaceAll('"', '""')}"`;
}

async function note(action: string, detail?: string): Promise<void> {
  try {
    await recordTrail({
      action,
      year: year.value,
      month: month.value,
      orgId: currentOrgId.value,
      target: kind.value === "SUMMARY" ? "汇总" : kind.value === "PROJECT" ? `项目信息·${currentName.value}` : currentName.value,
      detail,
    });
  } catch {
    /* 流痕失败不阻断填报 */
  }
}

</script>
