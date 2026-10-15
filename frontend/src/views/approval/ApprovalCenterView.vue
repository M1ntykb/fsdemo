<template>
  <section class="sys-page approval-center" aria-label="审批中心">
    <header class="center-heading">
      <div><h1>审批中心</h1><p>待办办理、已办记录与我发起的审批</p></div>
      <el-button size="small" :loading="loading" @click="loadList">刷新列表</el-button>
    </header>

    <el-tabs v-model="tab" class="center-tabs" @tab-change="onTabChange">
      <el-tab-pane label="我的待办" name="todo" />
      <el-tab-pane label="我的已办" name="done" />
      <el-tab-pane label="我发起的" name="mine" />
    </el-tabs>

    <el-form class="approval-filters" label-position="top" size="small" @submit.prevent="search">
      <el-form-item label="审批类型">
        <el-select v-model="filters.flow" clearable placeholder="全部类型" aria-label="审批类型">
          <el-option label="月报" value="MONTH" /><el-option label="年度考核" value="YEAR" />
        </el-select>
      </el-form-item>
      <el-form-item label="填报单位">
        <el-select v-model="filters.orgId" :loading="orgsLoading" clearable filterable :disabled="filters.flow === 'YEAR'" :placeholder="filters.flow === 'YEAR' ? '年度不分单位' : '全部单位'" aria-label="填报单位" @clear="filters.orgId = undefined">
          <el-option v-for="org in orgOptions" :key="org.id" :label="org.name" :value="org.id" />
        </el-select>
        <el-button v-if="orgsError" link type="primary" size="small" @click="loadOrgs">单位加载失败，重试</el-button>
      </el-form-item>
      <el-form-item :label="filters.flow === 'YEAR' ? '考核年' : '账期'">
        <el-date-picker v-model="filters.period" :type="filters.flow === 'YEAR' ? 'year' : 'month'" :value-format="filters.flow === 'YEAR' ? 'YYYY' : 'YYYY-MM'" :placeholder="filters.flow === 'YEAR' ? '不限年度' : '不限账期'" clearable aria-label="账期或考核年" />
      </el-form-item>
      <el-form-item label="审批状态">
        <el-select v-model="filters.status" clearable placeholder="全部状态" aria-label="审批状态">
          <el-option v-for="status in statuses" :key="status" :value="status" :label="filterStatusLabel(status)" />
        </el-select>
      </el-form-item>
      <el-form-item class="filter-buttons"><el-button type="primary" native-type="submit">查询</el-button><el-button @click="resetFilters">重置</el-button></el-form-item>
    </el-form>

    <el-alert v-if="filterError || loadError" :title="filterError || loadError" type="error" :closable="false" show-icon />
    <div class="approval-list">
      <el-table v-loading="loading" :data="rows" :row-key="approvalContextKey" size="small" height="100%" :empty-text="emptyText" aria-label="审批列表">
        <el-table-column label="类型" width="88"><template #default="{ row }">{{ row.flow === 'YEAR' ? '年度考核' : '月报' }}</template></el-table-column>
        <el-table-column label="账期 / 年度" width="116"><template #default="{ row }">{{ approvalPeriodLabel(row) }}</template></el-table-column>
        <el-table-column label="单位" min-width="150" show-overflow-tooltip><template #default="{ row }">{{ row.flow === 'YEAR' ? '年度考核总表' : row.orgName || '单位 ' + row.orgId }}</template></el-table-column>
        <el-table-column label="状态" min-width="132"><template #default="{ row }"><el-tag size="small" :type="statusTag(row.status)" effect="plain">{{ approvalStatusLabel(row) }}</el-tag></template></el-table-column>
        <el-table-column label="当前节点" min-width="130" show-overflow-tooltip><template #default="{ row }">{{ approvalNodeLabel(row.flow, row.currentNode, row.currentNodeLabel, row.status === 'APPROVED') }}</template></el-table-column>
        <el-table-column label="办理人" min-width="112" show-overflow-tooltip><template #default="{ row }">{{ row.handlerName || '—' }}</template></el-table-column>
        <el-table-column label="发起人" min-width="112" show-overflow-tooltip><template #default="{ row }">{{ row.initiatorName || '—' }}</template></el-table-column>
        <el-table-column label="轮次" width="58" align="center" prop="round" />
        <el-table-column label="发起时间" width="165"><template #default="{ row }">{{ formatApprovalTime(row.startedAt) }}</template></el-table-column>
        <el-table-column label="操作" width="124" fixed="right"><template #default="{ row }"><div class="row-actions"><el-button v-if="approvalActions(row).length" link type="primary" @click="handleBusiness(row)">办理</el-button><el-button link type="primary" @click="viewDetail(row)">查看</el-button></div></template></el-table-column>
      </el-table>
    </div>
    <footer class="center-pagination">
      <el-pagination :current-page="page" :page-size="pageSize" :total="total" :page-sizes="[10, 20, 50]" :pager-count="5" layout="total, sizes, prev, pager, next" small :disabled="loading" @update:current-page="changePage" @update:page-size="changePageSize" />
      <span class="page-note">第 {{ page }} 页</span>
    </footer>
    <ApprovalDrawer v-model="drawerOpen" :context="selectedContext" @done="loadList" />
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import ApprovalDrawer from "../../approval/ApprovalDrawer.vue";
import { fetchOrgTree } from "../../api";
import { fetchApprovals } from "../../approval/api";
import { approvalActions, approvalBusinessRoute, approvalContextKey, approvalNodeLabel, approvalOrgOptions, approvalPeriodLabel, approvalStatusLabel, buildApprovalListQuery, createApprovalRequestGate, formatApprovalTime } from "../../approval/helpers";
import type { ApprovalFlow, ApprovalListFilters, ApprovalStatus, ApprovalSummary, ApprovalTab } from "../../approval/types";

const router = useRouter();
const tab = ref<ApprovalTab>("todo");
const filters = reactive<{ flow: ApprovalFlow | ""; orgId?: number; period: string | null; status: ApprovalStatus | "" }>({ flow: "", orgId: undefined, period: null, status: "" });
let appliedFilters: ApprovalListFilters = {};
const statuses: ApprovalStatus[] = ["DRAFT", "RUNNING", "RETURNED", "WITHDRAWN", "APPROVED", "ARCHIVED"];
const rows = ref<ApprovalSummary[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const loading = ref(false);
const filterError = ref("");
const loadError = ref("");
const drawerOpen = ref(false);
const selectedContext = ref<ApprovalSummary | null>(null);
const listGate = createApprovalRequestGate();
const orgGate = createApprovalRequestGate();
const orgOptions = ref<{ id: number; name: string }[]>([]);
const orgsLoading = ref(false);
const orgsError = ref(false);
let listAbort: AbortController | undefined;
const emptyText = computed(() => loading.value ? "正在加载审批" : loadError.value ? "列表加载失败，请刷新重试" : tab.value === "todo" ? "暂无待办审批" : tab.value === "done" ? "暂无已办审批" : "暂无我发起的审批");

watch(() => filters.flow, (value, previous) => {
  if (value === "YEAR") { filters.orgId = undefined; filters.period = filters.period?.slice(0, 4) ?? null; }
  else if (previous === "YEAR") filters.period = null;
});
onMounted(() => { void loadList(); void loadOrgs(); });
onBeforeUnmount(() => { listGate.invalidate(); listAbort?.abort(); orgGate.invalidate(); });

async function loadOrgs(): Promise<void> {
  const current = orgGate.start();
  orgsLoading.value = true;
  orgsError.value = false;
  try {
    const tree = await fetchOrgTree();
    if (current()) orgOptions.value = approvalOrgOptions(tree);
  } catch {
    if (current()) orgsError.value = true;
  } finally {
    if (current()) orgsLoading.value = false;
  }
}

async function loadList(): Promise<void> {
  const current = listGate.start();
  listAbort?.abort();
  listAbort = new AbortController();
  loading.value = true;
  loadError.value = "";
  rows.value = [];
  try {
    const data = await fetchApprovals(buildApprovalListQuery(tab.value, appliedFilters, page.value, pageSize.value), listAbort.signal);
    if (!current()) return;
    rows.value = data.rows;
    total.value = data.total;
    page.value = data.page;
    pageSize.value = data.pageSize;
  } catch (error) {
    if (current()) { total.value = 0; loadError.value = error instanceof Error ? error.message : "审批列表加载失败"; }
  } finally {
    if (current()) loading.value = false;
  }
}
function search(): void {
  const next = { flow: filters.flow || undefined, orgId: filters.orgId, period: filters.period, status: filters.status || undefined };
  try { buildApprovalListQuery(tab.value, next, 1, pageSize.value); }
  catch (error) { filterError.value = error instanceof Error ? error.message : "请检查筛选条件"; return; }
  appliedFilters = next;
  filterError.value = "";
  page.value = 1;
  drawerOpen.value = false;
  void loadList();
}
function resetFilters(): void {
  filters.flow = "";
  filters.orgId = undefined;
  filters.period = null;
  filters.status = "";
  appliedFilters = {};
  filterError.value = "";
  page.value = 1;
  drawerOpen.value = false;
  void loadList();
}
function onTabChange(): void { page.value = 1; drawerOpen.value = false; void loadList(); }
function changePage(value: number): void { if (value !== page.value) { page.value = value; drawerOpen.value = false; void loadList(); } }
function changePageSize(value: number): void { if (value !== pageSize.value) { pageSize.value = value; page.value = 1; drawerOpen.value = false; void loadList(); } }
function filterStatusLabel(status: ApprovalStatus): string {
  return status === "APPROVED" && !filters.flow ? "已通过 / 已锁定" : approvalStatusLabel({ status, flow: filters.flow || "MONTH" });
}
function statusTag(status: ApprovalStatus): "info" | "warning" | "success" {
  const tags: Record<ApprovalStatus, "info" | "warning" | "success"> = { DRAFT: "info", RUNNING: "warning", RETURNED: "warning", WITHDRAWN: "info", APPROVED: "success", ARCHIVED: "info" };
  return tags[status];
}
async function viewDetail(row: ApprovalSummary): Promise<void> {
  selectedContext.value = row;
  await nextTick();
  drawerOpen.value = true;
}
async function handleBusiness(row: ApprovalSummary): Promise<void> {
  if (!approvalActions(row).length) return;
  try { await router.push(approvalBusinessRoute(row)); }
  catch { ElMessage.error("业务表打开失败，请稍后重试"); }
}
</script>

<style scoped>
.approval-center { display: flex; flex-direction: column; gap: 12px; min-width: 0; }
.center-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.center-heading h1 { margin: 0; font-size: 18px; color: var(--text-primary); font-weight: 600; }
.center-heading p { margin: 4px 0 0; font-size: 12px; color: var(--text-secondary); }
.center-tabs { flex: 0 0 auto; }
.center-tabs :deep(.el-tabs__header) { margin: 0; }
.center-tabs :deep(.el-tabs__item) { height: 36px; font-size: 13px; }
.approval-filters { display: grid; grid-template-columns: minmax(100px, 140px) minmax(110px, 150px) minmax(140px, 180px) minmax(130px, 180px) auto; align-items: end; gap: 10px 12px; padding: 12px; background: var(--bg-card); border: 1px solid var(--border-light); border-radius: var(--input-radius); }
.approval-filters :deep(.el-form-item) { margin: 0; min-width: 0; }
.approval-filters :deep(.el-form-item__label) { margin-bottom: 6px; font-size: 12px; }
.approval-filters :deep(.el-select), .approval-filters :deep(.el-input-number), .approval-filters :deep(.el-date-editor) { width: 100%; }
.approval-list { flex: 1; min-height: 160px; min-width: 0; overflow: hidden; background: var(--bg-card); border: 1px solid var(--border-light); border-radius: var(--input-radius); }
.row-actions { display: flex; align-items: center; gap: 12px; }
.row-actions :deep(.el-button + .el-button) { margin-left: 0; }
.center-pagination { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex: 0 0 auto; padding: 4px 0; }
.page-note { color: var(--text-secondary); font-size: 12px; white-space: nowrap; }
@media (max-width: 1024px) { .approval-filters { grid-template-columns: repeat(2, minmax(0, 1fr)); } .filter-buttons { grid-column: 1 / -1; } }
@media (max-width: 600px) { .approval-center { padding: 12px; gap: 10px; overflow: auto; } .center-heading { align-items: flex-start; } .approval-list { flex-basis: 360px; } .center-pagination :deep(.el-pagination__sizes), .center-pagination :deep(.el-pager) { display: none; } }
@media print { .center-heading :deep(.el-button), .approval-filters, .center-tabs, .center-pagination, .row-actions { display: none !important; } }
</style>
