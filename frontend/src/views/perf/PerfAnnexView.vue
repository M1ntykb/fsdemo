<template>
  <div class="workbench fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">考核附表</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" @change="reload" />
      <el-select v-model="orgId" filterable :disabled="!fullAccess" placeholder="经营单位" style="width: 220px" @change="reload">
        <el-option v-for="org in orgs" :key="org.id" :label="org.name" :value="org.id" />
      </el-select>
      <YearApprovalEntry :year="year" :prepare="prepareYearSubmit" @changed="reload" />
      <span class="unit">单位：万元</span>
    </div>
    <PeriodBar mode="year" :status="campaignStatus" :hint="yearHint" />
    <nav class="sheet-tabs print-hide" aria-label="考核附表">
      <button
        v-for="item in sheets"
        :key="item.code"
        type="button"
        class="tab"
        :class="{ on: sheet === item.code }"
        @click="changeSheet(item.code)"
      >
        {{ item.label }}
      </button>
    </nav>
    <div class="toolbar print-hide">
      <div class="tool-group">
        <el-button v-hasPermi="['perf:line:edit']" :disabled="orgId == null || !yearOpen" @click="addRow">增行</el-button>
        <el-button v-hasPermi="['perf:line:edit']" :disabled="orgId == null || !yearOpen || rows.length === 0" @click="removeRow">删行</el-button>
        <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="orgId == null || !yearOpen" @click="onSave">保存</el-button>
      </div>
      <span class="catalog-hint">本表合计 {{ show(total) }}</span>
      <span v-if="sheet === 'COST_FEE'" class="catalog-hint">调减选「调减」，金额填正数。不要把合计行再录进来。</span>
    </div>
    <SheetGrid
      :rows="rows"
      :extra-columns="[]"
      :readonly="orgId == null || !yearOpen"
      :selected-index="selected"
      schema="summary"
      :columns-override="columns"
      @update:rows="rows = $event"
      @update:selected-index="selected = $event"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import SheetGrid from "../../components/SheetGrid.vue";
import PeriodBar from "../../components/PeriodBar.vue";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import { fetchOrgTree } from "../../api";
import { fetchAnnex, saveAnnex } from "../../perfApi";
import { ANNEX_SHEETS, annexColumns, type AnnexSheetCode } from "../../perfAnnexSchemas";
import { formatWan } from "../../perfFormat";
import type { OrgNode, SheetRow } from "../../types";

const sheets = ANNEX_SHEETS;
const yearText = ref(String(new Date().getFullYear()));
const orgId = ref<number | undefined>(undefined);
const orgs = ref<OrgNode[]>([]);
const sheet = ref<AnnexSheetCode>("RESEARCH");
const rows = ref<SheetRow[]>([]);
const total = ref<number | null>(null);
const campaignStatus = ref("OPEN");
const node = ref<string | null>(null);
const selected = ref(0);
const fullAccess = ref(false);
const selfOrgId = ref<number | undefined>(undefined);
const year = computed(() => Number(yearText.value));
const columns = computed(() => annexColumns(sheet.value));
const yearOpen = computed(() => campaignStatus.value !== "LOCKED" && !node.value);
const yearHint = computed(() => {
  if (campaignStatus.value === "LOCKED") {
    return "该考核年度已锁定，不能修改";
  }
  if (node.value) {
    return "考核年已提交，退回后才能修改";
  }
  return "该考核年度未锁定，可以修改";
});

function show(value: number | null): string {
  return formatWan(value);
}

function changeSheet(code: AnnexSheetCode): void {
  sheet.value = code;
  void reload();
}

function addRow(): void {
  rows.value = [...rows.value, { kind: "DATA" }];
  selected.value = rows.value.length - 1;
}

function removeRow(): void {
  if (rows.value.length === 0) {
    return;
  }
  const index = Math.min(Math.max(selected.value, 0), rows.value.length - 1);
  rows.value = rows.value.filter((_, cursor) => cursor !== index);
  if (selected.value >= rows.value.length) {
    selected.value = Math.max(0, rows.value.length - 1);
  }
  ElMessage.success("已从表格去掉，保存后生效");
}

async function reload(): Promise<void> {
  if (orgId.value == null || !Number.isFinite(year.value)) {
    return;
  }
  try {
    const view = await fetchAnnex(year.value, orgId.value, sheet.value);
    rows.value = view.rows.map((row) => ({ ...row, kind: "DATA" }));
    total.value = view.total ?? null;
    campaignStatus.value = view.campaignStatus || "OPEN";
    node.value = view.node ?? null;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "加载失败");
  }
}

async function prepareYearSubmit(): Promise<void> {
  if (orgId.value == null || !yearOpen.value) return;
  await persist();
}

async function persist(): Promise<void> {
  if (orgId.value == null) return;
  const payload = rows.value.map((row) => {
    const copy: Record<string, unknown> = { ...row };
    delete copy.kind;
    return copy;
  });
  const view = await saveAnnex(year.value, orgId.value, sheet.value, payload);
  rows.value = view.rows.map((row) => ({ ...row, kind: "DATA" }));
  total.value = view.total ?? null;
  campaignStatus.value = view.campaignStatus || "OPEN";
  node.value = view.node ?? null;
}

async function onSave(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    await persist();
    ElMessage.success("已保存");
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
