<template>
  <div class="workbench">
    <div v-if="page === 'sheet'" class="sheet-command print-hide">
      <nav class="sheet-tabs" aria-label="填报页签">
        <button type="button" class="tab" :class="{ on: kind === 'PROJECT' }" @click="openProjectTab">项目信息</button>
        <button type="button" class="tab" :class="{ on: kind === 'DETAIL' || kind === 'OVERVIEW' }" @click="openDetailTab">明细</button>
        <button
          v-if="user?.fullAccess"
          type="button"
          class="tab"
          :class="{ on: kind === 'SUMMARY' }"
          @click="openSummary()"
        >
          汇总
        </button>
        <button type="button" class="tab" @click="openTrail">过程流痕</button>
      </nav>
      <div class="meta">
        <el-tag type="primary">{{ sheetTag }}</el-tag>
        <el-date-picker
          v-model="period"
          type="month"
          format="YYYY年MM月"
          value-format="YYYY-MM"
          :disabled="kind === 'PROJECT'"
          @change="reloadAll"
        />
        <el-tooltip v-if="sheetHint" :content="sheetHint" placement="bottom">
          <span class="catalog-hint" tabindex="0">说明</span>
        </el-tooltip>
        <div class="approval-meta">
          <ApprovalEntry
            v-if="periodApplies && !showOverview && currentOrgId > 0"
            ref="approvalEntry"
            :context="approvalContext"
            :loading="approvalLoading || submittingApproval"
            :disabled="saving || sheetLoading"
            @submit="onSubmitApproval"
            @done="onApprovalDone"
          />

        </div>
        <span class="unit">单位：万元</span>
      </div>
    </div>
    <nav v-else class="sheet-tabs print-hide" aria-label="填报页签">
      <button type="button" class="tab" @click="openProjectTab">项目信息</button>
      <button type="button" class="tab" @click="openDetailTab">明细</button>
      <button v-if="user?.fullAccess" type="button" class="tab" @click="openSummary()">汇总</button>
      <button type="button" class="tab on" @click="openTrail">过程流痕</button>
    </nav>
    <div v-if="page === 'sheet'" class="toolbar toolbar-scroll print-hide">
      <div class="tool-group">
        <el-button @click="reloadAll">刷新</el-button>
        <el-button type="primary" :loading="saving" :disabled="kind === 'OVERVIEW' || !canEditCurrent" @click="onSave">保存</el-button>
        <el-button :disabled="kind === 'OVERVIEW' || !canEditCurrent" @click="onCalc">计算</el-button>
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
      <aside class="sider print-hide" :class="{ 'is-collapsed': orgCollapsed }">
        <button type="button" class="sider-toggle" :aria-expanded="!orgCollapsed" @click="orgCollapsed = !orgCollapsed">
          {{ orgCollapsed ? "单位" : "收起" }}
        </button>
        <el-input v-show="!orgCollapsed" v-model="filter" placeholder="搜索单位" size="small" />
        <el-tree
          v-show="!orgCollapsed"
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
          <el-table :data="overview" height="100%" @row-click="onOverviewRow">
            <el-table-column prop="orgName" label="单位" min-width="180" />
            <el-table-column prop="branch" label="分院" width="120">
              <template #default="{ row }">{{ branchLabel(row.branch) }}</template>
            </el-table-column>
            <el-table-column prop="rowCount" label="明细行数" width="100" />
            <el-table-column prop="periodStatus" label="账期" width="100">
              <template #default="{ row }">{{ periodLabel(row.periodStatus) }}</template>
            </el-table-column>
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
          <div class="sheet-title screen-hide">{{ title }}</div>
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
            :changes="periodStatus.changes ?? []"
            :schema="gridSchema"
            :period-year="year"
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
import { ElMessage, ElMessageBox, ElTree, ElTooltip } from "element-plus";
import SheetGrid from "../components/SheetGrid.vue";
import ApprovalEntry from "../approval/ApprovalEntry.vue";
import { fetchApprovalContext, submitApproval } from "../approval/api";
import type { ApprovalSummary } from "../approval/types";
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
import type { ExtraColumn, LoginUser, OrgNode, PeriodStatus, ProjectOption, SheetRow, SheetView } from "../types";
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
const orgCollapsed = ref(true);
const kind = ref<WorkbenchKind>("OVERVIEW");
const preferredKind = ref<CompanyKind>("PROJECT");
const currentFillable = ref(false);
const page = ref<"sheet" | "trail">("sheet");
const currentOrgId = ref<number>(1);
const currentName = ref("各公司总览");

const sheetHint = computed(() => {
  switch (kind.value) {
    case "PROJECT":
      return "项目台账不随账期。按项目卡片维护，合同情况供收入明细引用。";
    case "DETAIL":
      return "合同情况来自项目信息。结算与成本等月度列在本表填写。";
    case "SUMMARY":
    case "OVERVIEW":
      return "";
    default: {
      const _never: never = kind.value;
      return _never;
    }
  }
});

const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));

const canEditRows = computed(() => kind.value === "DETAIL" || kind.value === "PROJECT");

const saving = ref(false);
const sheetLoading = ref(false);
const submittingApproval = ref(false);
const savedSnapshot = ref("");
const approvalContext = ref<ApprovalSummary | null>(null);
const approvalLoading = ref(false);
const approvalEntry = ref<InstanceType<typeof ApprovalEntry> | null>(null);
let sheetRequest = 0;
let openedApproval = "";
const sheetKey = computed(() => `${year.value}:${month.value}:${currentOrgId.value}:${kind.value}:${showOverview.value}`);
const dirty = computed(() => JSON.stringify({ rows: rows.value, extraColumns: extraColumns.value }) !== savedSnapshot.value);
const periodStatus = ref<PeriodStatus>({
  status: "DRAFT",
  returned: false,
  editable: true,
  applies: false,
  hint: "",
});

const periodApplies = computed(() => kind.value === "DETAIL" || kind.value === "SUMMARY");

const canEditCurrent = computed(() => {
  if (!user.value) {
    return false;
  }
  if (saving.value || sheetLoading.value || submittingApproval.value) return false;
  if (kind.value === "OVERVIEW") {
    return false;
  }
  if (periodApplies.value && periodStatus.value.applies && !periodStatus.value.editable) {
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
      return `项目信息 · ${currentName.value}`;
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
  periodStatus.value = data.periodStatus ?? {
    status: "DRAFT",
    returned: false,
    editable: true,
    applies: false,
    hint: "",
  };
  if (data.projects) {
    projects.value = data.projects;
  }
  savedSnapshot.value = JSON.stringify({ rows: rows.value, extraColumns: extraColumns.value });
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

watch(sheetKey, () => {
  ++sheetRequest;
  approvalContext.value = null;
  approvalLoading.value = false;
  sheetLoading.value = false;
  savedSnapshot.value = "";
}, { flush: "sync" });

watch(() => [route.query.period, route.query.orgId, route.query.kind, route.query.approval], () => {
  if (!user.value) return;
  applyRouteSelection();
  void reloadAll();
});

function applyRouteSelection(): void {
  const next = typeof route.query.period === "string" ? parsePeriod(route.query.period) : null;
  if (next) period.value = next;
  const orgId = Number(route.query.orgId);
  const node = Number.isFinite(orgId) ? findOrgNode(tree.value, orgId) : null;
  if (node?.fillable) {
    currentOrgId.value = node.id;
    currentName.value = node.name;
    currentFillable.value = true;
    showOverview.value = false;
    kind.value = route.query.kind === "PROJECT" ? "PROJECT" : "DETAIL";
    page.value = "sheet";
  }
}

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (!raw) {
    await router.push("/login");
    return;
  }
  user.value = JSON.parse(raw) as LoginUser;
  tree.value = await fetchOrgTree();
  applyRouteSelection();
  await reloadAll();
});

async function reloadAll(): Promise<void> {
  overview.value = await fetchOverview(year.value, month.value);
  if (kind.value === "DETAIL" || kind.value === "SUMMARY" || kind.value === "PROJECT") {
    await loadSheet();
  }
}

async function loadSheet(): Promise<void> {
  const request = ++sheetRequest;
  const key = sheetKey.value;
  const ref = { flow: "MONTH" as const, year: year.value, month: month.value, orgId: currentOrgId.value };
  const sheetKind = apiKind();
  sheetLoading.value = true;
  approvalLoading.value = periodApplies.value && ref.orgId > 0;
  approvalContext.value = null;
  try {
    const data = await fetchSheet(ref.year, ref.month, ref.orgId, sheetKind);
    if (request !== sheetRequest || key !== sheetKey.value) return;
    applyPayload(data);
    if (periodApplies.value && ref.orgId > 0) {
      const context = await fetchApprovalContext(ref);
      if (request !== sheetRequest || key !== sheetKey.value) return;
      approvalContext.value = context;
      approvalLoading.value = false;
      sheetLoading.value = false;
      await nextTick();
      const requested = typeof route.query.approval === "string" ? route.query.approval : "";
      if (requested && String(context.instanceId) === requested && openedApproval !== key + ":" + requested) {
        openedApproval = key + ":" + requested;
        approvalEntry.value?.open();
      }
    }
  } catch (e) {
    if (request === sheetRequest && key === sheetKey.value) ElMessage.error(e instanceof Error ? e.message : "加载失败");
  } finally {
    if (request === sheetRequest && key === sheetKey.value) {
      sheetLoading.value = false;
      approvalLoading.value = false;
    }
  }
}

async function onApprovalDone(): Promise<void> {
  await loadSheet();
  overview.value = await fetchOverview(year.value, month.value);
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
  orgCollapsed.value = false;
  ElMessage.info("请在左侧选择要维护的单位");
}

function openSummary(): void {
  page.value = "sheet";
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

async function saveCurrentSheet(): Promise<void> {
  if (saving.value) throw new Error("正在保存，请稍候");
  const key = sheetKey.value;
  if (kind.value === "DETAIL" && findDuplicateProjectId(rows.value)) throw new Error("同一单位同一账期下，同一项目只能有一行明细");
  saving.value = true;
  try {
    const payload = JSON.parse(JSON.stringify({ rows: rows.value, extraColumns: extraColumns.value })) as { rows: SheetRow[]; extraColumns: ExtraColumn[] };
    const data = await saveSheet(year.value, month.value, currentOrgId.value, apiKind(), payload.rows, payload.extraColumns);
    if (key !== sheetKey.value) throw new Error("当前表已切换，请在原表重新提交");
    applyPayload(data);
  } finally {
    saving.value = false;
  }
}

async function onSave(): Promise<void> {
  try {
    await saveCurrentSheet();
    ElMessage.success("已保存");
    overview.value = await fetchOverview(year.value, month.value);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function onSubmitApproval(): Promise<void> {
  if (submittingApproval.value || !approvalContext.value?.availableActions.includes("SUBMIT")) return;
  const key = sheetKey.value;
  const ref = { flow: "MONTH" as const, year: year.value, month: month.value, orgId: currentOrgId.value };
  submittingApproval.value = true;
  try {
    if (dirty.value) await ElMessageBox.confirm("当前表有未保存修改，保存成功后提交本版申请。", "保存并提交", { confirmButtonText: "保存并提交", cancelButtonText: "取消" });
    else await ElMessageBox.confirm("提交当前已保存的数据，审批期间本版数据只读。", "提交申请", { confirmButtonText: "提交申请", cancelButtonText: "取消" });
    if (key !== sheetKey.value) throw new Error("当前表已切换，请重新提交");
    if (dirty.value) await saveCurrentSheet();
    if (key !== sheetKey.value) throw new Error("当前表已切换，请重新提交");
    await submitApproval(ref);
    ElMessage.success("已提交申请");
    if (key === sheetKey.value) await onApprovalDone();
  } catch (e) {
    if (e !== "cancel" && e !== "close") ElMessage.error(e instanceof Error ? e.message : "提交失败");
  } finally {
    submittingApproval.value = false;
  }
}

function periodLabel(status?: string): string {
  switch (status) {
    case "SUBMITTED":
      return "初审中";
    case "LOCKED":
      return "初稿已通过";
    case "DRAFT":
      return "草稿";
    default:
      return "草稿";
  }
}

function findOrgNode(nodes: OrgNode[], id: number): OrgNode | null {
  for (const node of nodes) {
    if (node.id === id) {
      return node;
    }
    const child = findOrgNode(node.children || [], id);
    if (child) {
      return child;
    }
  }
  return null;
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

<style scoped>
.approval-meta { flex: 0 0 auto; min-width: 0; }
</style>
