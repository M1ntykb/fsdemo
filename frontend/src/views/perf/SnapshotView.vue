<template>
  <div class="workbench fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">预览快照</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" />
      <YearApprovalEntry :year="year" />
      <el-select v-model="kind" style="width: 140px">
        <el-option label="月度汇总" value="SUMMARY" />
        <el-option label="考核年总表" value="ROLLUP" />
      </el-select>
      <el-input-number v-if="kind === 'SUMMARY'" v-model="month" :min="1" :max="12" :controls="false" />
      <el-button type="primary" @click="loadCurrent">查看</el-button>
      <span class="unit">{{ meta || "只读" }}</span>
    </div>
    <div class="body">
      <aside class="sider print-hide">
        <p v-if="list.length === 0" class="catalog-hint">还没有锁定快照</p>
        <button
          v-for="item in list"
          :key="item.sourceNo"
          type="button"
          class="index-item"
          :class="{ on: item.sourceNo === currentNo }"
          @click="openItem(item)"
        >
          {{ itemLabel(item) }}
        </button>
      </aside>
      <main class="main">
        <div class="perf-pane">
          <el-table :data="rows" border size="small" height="100%" empty-text="这份快照没有行">
            <el-table-column v-for="key in columns" :key="key" :prop="key" :label="columnLabel(key)" min-width="120" show-overflow-tooltip />
          </el-table>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import { ElMessage } from "element-plus";
import { fetchSnapshot, fetchSnapshotList, type SnapshotListItem } from "../../api";

type SnapshotKind = "SUMMARY" | "ROLLUP";

const yearText = ref(String(new Date().getFullYear()));
const year = computed(() => Number(yearText.value));
const month = ref(new Date().getMonth() + 1);
const kind = ref<SnapshotKind>("SUMMARY");
const list = ref<SnapshotListItem[]>([]);
const rows = ref<Record<string, unknown>[]>([]);
const meta = ref("");
const currentNo = ref("");

const columns = computed(() => {
  const first = rows.value[0];
  if (!first) {
    return [];
  }
  return Object.keys(first)
    .filter((key) => key !== "kind")
    .sort((left, right) => columnRank(left) - columnRank(right))
    .slice(0, 12);
});

function columnRank(key: string): number {
  switch (key) {
    case "orgName":
      return 0;
    case "projectName":
      return 1;
    case "orgId":
      return 2;
    default:
      return 10;
  }
}

function columnLabel(key: string): string {
  switch (key) {
    case "orgName":
      return "经营单位";
    case "orgId":
      return "单位编号";
    case "projectName":
      return "项目名称";
    case "cashIncome":
      return "收现收入";
    case "distributable":
      return "可分配利润";
    case "initialProfit":
      return "初始考核利润";
    case "coverageRate":
      return "覆盖率";
    case "cashflowFactor":
      return "现金流系数";
    case "adjustedDistributable":
      return "调整后可分配利润";
    case "managerDeduct":
      return "经理扣减";
    case "perCapitaWage":
      return "人均绩效";
    case "payableWage":
      return "可发绩效";
    default:
      return key;
  }
}

function itemLabel(item: SnapshotListItem): string {
  if (item.kind === "ROLLUP") {
    return `${item.year}年考核总表`;
  }
  return `${item.year}年${item.month}月汇总`;
}

function kindOf(value: string): SnapshotKind {
  switch (value) {
    case "ROLLUP":
      return "ROLLUP";
    case "SUMMARY":
      return "SUMMARY";
    default:
      return "SUMMARY";
  }
}

async function loadCurrent(): Promise<void> {
  const year = Number(yearText.value);
  if (!Number.isFinite(year)) {
    return;
  }
  try {
    const view = await fetchSnapshot(year, month.value, kind.value);
    rows.value = view.rows ?? [];
    currentNo.value = view.sourceNo ?? "";
    const when = view.lockedAt ? view.lockedAt.replace("T", " ").slice(0, 16) : "";
    meta.value = when ? `锁定于 ${when}` : "只读快照";
  } catch (error) {
    rows.value = [];
    currentNo.value = "";
    meta.value = "";
    ElMessage.error(error instanceof Error ? error.message : "加载失败");
  }
}

async function openItem(item: SnapshotListItem): Promise<void> {
  yearText.value = String(item.year);
  month.value = item.month || 1;
  kind.value = kindOf(item.kind);
  await loadCurrent();
}

onMounted(async () => {
  try {
    list.value = await fetchSnapshotList();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "加载失败");
  }
});
</script>
