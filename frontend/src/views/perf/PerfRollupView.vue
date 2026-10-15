<template>
  <div class="workbench fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">全院总表</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" />
      <YearApprovalEntry v-model:context="approvalContext" :year="yearNumber" :disabled="savingParam" :prepare="prepareYearSubmit" @changed="reload" />
      <el-button class="print-hide" @click="paramsOpen = !paramsOpen">{{ paramsOpen ? "收起参数" : "参数" }}</el-button>
      <span class="unit">单位：万元 · 列与考核总表定稿一致</span>
      <el-tag v-if="boardReady" type="success">已载入定稿</el-tag>
    </div>
    <div v-if="paramsOpen" class="param-strip print-hide">
      <label>斜率<el-input-number v-model="paramForm.cashflowSlope" :controls="false" :disabled="!canEditParam" :min="0" :max="1" :step="0.01" :precision="2" /></label>
      <label>封顶<el-input-number v-model="paramForm.cashflowCap" :controls="false" :disabled="!canEditParam" :min="0" :max="1" :step="0.01" :precision="2" /></label>
      <label>区间外<el-input-number v-model="paramForm.cashflowOverDeduct" :controls="false" :disabled="!canEditParam" :min="0" :max="1" :step="0.01" :precision="2" /></label>
      <label>院级兑现<el-input-number v-model="paramForm.instituteRatio" :controls="false" :disabled="!canEditParam" :min="0" :max="1" :step="0.01" :precision="2" /></label>
      <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEditParam" @click="onSaveParam">保存并重算</el-button>
    </div>
    <div class="toolbar print-hide">
      <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEditNote" @click="openCreate">新增一行</el-button>
      <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEditNote || current == null" @click="openEdit()">修改选中</el-button>
      <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEditNote || current == null" @click="onDelete">删除选中</el-button>
    </div>
    <div class="body">
      <main class="main">
        <div class="perf-pane">
          <el-table
            :data="rows"
            border
            size="small"
            height="100%"
            empty-text="这一年还没有经营单位考核数"
            show-summary
            :summary-method="summaryMethod"
            class="board-table"
            highlight-current-row
            row-key="orgId"
            @current-change="onCurrent"
            @row-dblclick="openEdit"
          >
            <el-table-column prop="serial" label="序号" width="64" fixed align="center" />
            <el-table-column prop="orgName" label="单位" min-width="160" fixed />
            <el-table-column label="收入与利润" align="center" label-class-name="board-base">
              <el-table-column prop="cashIncome" label="收现收入" min-width="110" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.cashIncome) }}</template></el-table-column>
              <el-table-column prop="initialProfit" label="初始考核利润" min-width="120" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.initialProfit) }}</template></el-table-column>
              <el-table-column prop="agedDeduct" label="三年以上回款扣减" min-width="140" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.agedDeduct) }}</template></el-table-column>
              <el-table-column prop="outputDeduct" label="产值折减" min-width="110" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.outputDeduct) }}</template></el-table-column>
              <el-table-column prop="assessProfit" label="考核利润" min-width="110" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.assessProfit) }}</template></el-table-column>
            </el-table-column>
            <el-table-column label="利润" align="center" label-class-name="board-profit">
              <el-table-column prop="profitRate" label="利润率" min-width="90" align="right" label-class-name="board-profit"><template #default="{ row }">{{ rate(row.profitRate) }}</template></el-table-column>
              <el-table-column prop="rateGap" label="利润率差" min-width="90" align="right" label-class-name="board-profit"><template #default="{ row }">{{ rate(row.rateGap) }}</template></el-table-column>
              <el-table-column prop="rateDeduct" label="扣减考核利润" min-width="120" align="right" label-class-name="board-profit"><template #default="{ row }">{{ show(row.rateDeduct) }}</template></el-table-column>
            </el-table-column>
            <el-table-column label="应收账款" align="center" label-class-name="board-ar">
              <el-table-column prop="arIncrease" label="较年初增加额" min-width="120" align="right" label-class-name="board-ar"><template #default="{ row }">{{ show(row.arIncrease) }}</template></el-table-column>
              <el-table-column prop="arDeduct" label="扣减考核利润" min-width="120" align="right" label-class-name="board-ar"><template #default="{ row }">{{ show(row.arDeduct) }}</template></el-table-column>
            </el-table-column>
            <el-table-column label="现金流" align="center" label-class-name="board-cash">
              <el-table-column prop="netCash" label="净流量" min-width="110" align="right" label-class-name="board-cash"><template #default="{ row }">{{ show(row.netCash) }}</template></el-table-column>
            </el-table-column>
            <el-table-column label="未结成本率" align="center" label-class-name="board-cost">
              <el-table-column prop="unsettledCostRate" label="未结成本率" min-width="110" align="right" label-class-name="board-cost"><template #default="{ row }">{{ rate(row.unsettledCostRate) }}</template></el-table-column>
              <el-table-column prop="costExcessDeduct" label="扣减考核利润" min-width="120" align="right" label-class-name="board-cost"><template #default="{ row }">{{ show(row.costExcessDeduct) }}</template></el-table-column>
            </el-table-column>
            <el-table-column prop="coverageRate" label="净现金流覆盖率" min-width="130" align="right" label-class-name="board-cash"><template #default="{ row }">{{ rate(row.coverageRate) }}</template></el-table-column>
            <el-table-column prop="distributable" label="可分配考核利润" min-width="130" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.distributable) }}</template></el-table-column>
            <el-table-column label="现金流考核系数" align="center" label-class-name="board-factor">
              <el-table-column prop="factor15" label="15%" min-width="80" align="right" label-class-name="board-factor"><template #default="{ row }">{{ factorText(row.factor15) }}</template></el-table-column>
              <el-table-column prop="factor20a" label="20%" min-width="80" align="right" label-class-name="board-factor"><template #default="{ row }">{{ factorText(row.factor20a) }}</template></el-table-column>
              <el-table-column prop="factor10" label="10%" min-width="80" align="right" label-class-name="board-factor"><template #default="{ row }">{{ factorText(row.factor10) }}</template></el-table-column>
              <el-table-column prop="factor20b" label="20%" min-width="80" align="right" label-class-name="board-factor"><template #default="{ row }">{{ factorText(row.factor20b) }}</template></el-table-column>
            </el-table-column>
            <el-table-column prop="adjustedDistributable" label="调整后可分配利润" min-width="150" align="right" label-class-name="board-base"><template #default="{ row }">{{ show(row.adjustedDistributable) }}</template></el-table-column>
            <el-table-column label="绩效" align="center" label-class-name="board-wage">
              <el-table-column prop="headcount" label="考核人数" min-width="90" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.headcount) }}</template></el-table-column>
              <el-table-column prop="perCapitaProfit" label="人均考核利润" min-width="120" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.perCapitaProfit) }}</template></el-table-column>
              <el-table-column prop="perCapitaWage" label="人均绩效工资" min-width="120" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.perCapitaWage) }}</template></el-table-column>
              <el-table-column prop="wagePool" label="经营单位分配绩效总额" min-width="170" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.wagePool) }}</template></el-table-column>
              <el-table-column prop="wageAdjust" label="调整" min-width="90" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.wageAdjust) }}</template></el-table-column>
              <el-table-column prop="actualWage" label="实发绩效工资总额" min-width="150" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.actualWage) }}</template></el-table-column>
              <el-table-column prop="turnedInWage" label="上缴绩效总额" min-width="120" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.turnedInWage) }}</template></el-table-column>
              <el-table-column prop="revisedPerCapita" label="修整后人均绩效" min-width="130" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.revisedPerCapita) }}</template></el-table-column>
              <el-table-column prop="issuedPerCapita" label="下发人均绩效工资" min-width="140" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.issuedPerCapita) }}</template></el-table-column>
              <el-table-column prop="distributableWage" label="可分配绩效工资总额" min-width="160" align="right" label-class-name="board-wage"><template #default="{ row }">{{ show(row.distributableWage) }}</template></el-table-column>
            </el-table-column>
            <el-table-column prop="actualTurnInProfit" label="实际上缴利润总额" min-width="150" align="right" label-class-name="board-final"><template #default="{ row }">{{ show(row.actualTurnInProfit) }}</template></el-table-column>
            <el-table-column prop="note" label="备注说明" min-width="200" label-class-name="board-final">
              <template #default="{ row }">
                <el-input
                  v-if="canEditNote"
                  v-model="row.note"
                  class="board-note"
                  size="small"
                  maxlength="200"
                  placeholder="填写说明"
                  @change="onNote(row)"
                />
                <span v-else class="board-note-text">{{ row.note || "—" }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </main>
    </div>
    <el-dialog v-model="editorOpen" :title="editorCreate ? '新增总表行' : '修改总表行'" width="860px" destroy-on-close>
      <div class="rollup-edit">
        <label>序号<el-input-number v-model="draft.serial" :controls="false" :min="1" :precision="0" /></label>
        <label class="wide">
          单位
          <el-select v-if="editorCreate" v-model="draft.orgName" filterable allow-create default-first-option placeholder="选择或填写单位" @change="onOrgPick">
            <el-option v-for="item in candidates" :key="item.id" :label="item.name" :value="item.name" />
          </el-select>
          <el-input v-else v-model="draft.orgName" maxlength="100" />
        </label>
        <template v-for="group in fieldGroups" :key="group">
          <h3>{{ group }}</h3>
          <label v-for="field in fieldsOf(group)" :key="field.key">
            {{ field.label }}
            <span class="rollup-rate">
              <el-input-number
                :model-value="shownNumber(field.key)"
                :controls="false"
                :precision="2"
                @update:model-value="setShown(field.key, $event)"
              />
              <span v-if="isRate(field.key)">%</span>
            </span>
          </label>
        </template>
        <label class="wide">备注说明<el-input v-model="draft.note" maxlength="200" type="textarea" :rows="2" /></label>
      </div>
      <template #footer>
        <el-button @click="editorOpen = false">取消</el-button>
        <el-button type="primary" :loading="savingRow" @click="onSaveRow">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import type { ApprovalSummary } from "../../approval/types";
import { deleteRollupRow, fetchRollup, fetchRollupCandidates, fetchYearParam, saveRollupNote, saveRollupRow, saveYearParam, type PerfRollupRow } from "../../perfApi";
import { formatRate, formatWan } from "../../perfFormat";
import { hasPermi } from "../../utils/permission";

const route = useRoute();
const queryYear = typeof route.query.year === "string" && /^\d{4}$/.test(route.query.year)
  ? route.query.year
  : String(new Date().getFullYear());
const yearText = ref(queryYear);
const status = ref("OPEN");
const rows = ref<PerfRollupRow[]>([]);
const paramsOpen = ref(false);
const approvalContext = ref<ApprovalSummary | null>(null);
const loading = ref(false);
const savingParam = ref(false);
const savedParam = ref("");
let loadRequest = 0;
const paramForm = ref({
  cashflowSlope: 0.1,
  cashflowCap: 0.15,
  cashflowOverDeduct: 0.2,
  instituteRatio: 0.05,
  note: "",
});
const yearNumber = computed(() => Number(yearText.value));
const boardReady = computed(() => rows.value.some((row) => row.boardImported));
const node = computed(() => approvalContext.value?.currentNode ?? null);
const canEditParam = computed(() => status.value !== "LOCKED" && !node.value && !loading.value && !savingParam.value);
const canEditNote = computed(() => canEditParam.value && hasPermi("perf:line:edit"));
const paramDirty = computed(() => JSON.stringify(paramForm.value) !== savedParam.value);
watch(yearNumber, () => {
  ++loadRequest;
  loading.value = false;
  void reload();
}, { flush: "sync" });
watch(() => [route.query.year, route.query.approval], () => {
  if (typeof route.query.year === "string" && /^\d{4}$/.test(route.query.year)) yearText.value = route.query.year;
  void reload();
});

function show(value: number | null | undefined): string {
  return formatWan(value);
}

function rate(value: number | null | undefined): string {
  return formatRate(value);
}

const SUM_FIELDS = new Set<keyof PerfRollupRow>([
  "cashIncome",
  "initialProfit",
  "agedDeduct",
  "outputDeduct",
  "assessProfit",
  "rateDeduct",
  "arIncrease",
  "arDeduct",
  "costExcessDeduct",
  "netCash",
  "distributable",
  "adjustedDistributable",
  "headcount",
  "wagePool",
  "wageAdjust",
  "actualWage",
  "turnedInWage",
  "distributableWage",
  "actualTurnInProfit",
]);

function summaryMethod(param: { columns: { property?: string }[]; data: PerfRollupRow[] }): string[] {
  return param.columns.map((column, index) => {
    if (index === 0) {
      return "合计";
    }
    const key = column.property;
    if (!key || !SUM_FIELDS.has(key as keyof PerfRollupRow)) {
      return "";
    }
    let total = 0;
    let any = false;
    for (const row of param.data) {
      const value = row[key as keyof PerfRollupRow];
      if (typeof value === "number" && Number.isFinite(value)) {
        total += value;
        any = true;
      }
    }
    return any ? formatWan(total) : "";
  });
}

function factorText(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(value)) {
    return "—";
  }
  return new Intl.NumberFormat("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value);
}

async function onNote(row: PerfRollupRow): Promise<void> {
  const year = yearNumber.value;
  try {
    await saveRollupNote(year, row.orgId, row.note ?? "");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "备注保存失败");
    await reload();
  }
}

async function reload(): Promise<void> {
  const year = yearNumber.value;
  if (!Number.isInteger(year) || year < 2000 || year > 2100) return;
  const request = ++loadRequest;
  loading.value = true;
  try {
    const [view, param] = await Promise.all([fetchRollup(year), fetchYearParam(year)]);
    if (request !== loadRequest || year !== yearNumber.value) return;
    status.value = view.status;
    rows.value = view.rows.map((row) => ({ ...row, note: row.note ?? "" }));
    paramForm.value = { cashflowSlope: param.cashflowSlope, cashflowCap: param.cashflowCap, cashflowOverDeduct: param.cashflowOverDeduct, instituteRatio: param.instituteRatio, note: param.note ?? "" };
    savedParam.value = JSON.stringify(paramForm.value);
  } catch (e) {
    if (request === loadRequest) ElMessage.error(e instanceof Error ? e.message : "加载失败");
  } finally {
    if (request === loadRequest) loading.value = false;
  }
}

async function saveParam(): Promise<void> {
  if (savingParam.value) throw new Error("正在保存参数，请稍候");
  const year = yearNumber.value;
  const body = { year, ...paramForm.value };
  savingParam.value = true;
  try {
    await saveYearParam(body);
    if (year !== yearNumber.value) throw new Error("年度已切换，请重新提交");
    savedParam.value = JSON.stringify(paramForm.value);
  } finally {
    savingParam.value = false;
  }
}

async function onSaveParam(): Promise<void> {
  try {
    await saveParam();
    ElMessage.success("已保存参数");
    await reload();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function prepareYearSubmit(): Promise<void> {
  if (paramDirty.value) await saveParam();
}

const BOARD_FIELDS: { key: keyof PerfRollupRow; label: string; group: string }[] = [
  { key: "cashIncome", label: "收现收入", group: "收入与利润" },
  { key: "initialProfit", label: "初始考核利润", group: "收入与利润" },
  { key: "agedDeduct", label: "三年以上回款扣减", group: "收入与利润" },
  { key: "outputDeduct", label: "产值折减", group: "收入与利润" },
  { key: "assessProfit", label: "考核利润", group: "收入与利润" },
  { key: "profitRate", label: "利润率", group: "利润" },
  { key: "rateGap", label: "利润率差", group: "利润" },
  { key: "rateDeduct", label: "扣减考核利润", group: "利润" },
  { key: "arIncrease", label: "较年初增加额", group: "应收账款" },
  { key: "arDeduct", label: "扣减考核利润", group: "应收账款" },
  { key: "netCash", label: "净流量", group: "现金流" },
  { key: "unsettledCostRate", label: "未结成本率", group: "未结成本率" },
  { key: "costExcessDeduct", label: "扣减考核利润", group: "未结成本率" },
  { key: "coverageRate", label: "净现金流覆盖率", group: "现金流" },
  { key: "distributable", label: "可分配考核利润", group: "现金流" },
  { key: "factor15", label: "系数 15%", group: "现金流考核系数" },
  { key: "factor20a", label: "系数 20%", group: "现金流考核系数" },
  { key: "factor10", label: "系数 10%", group: "现金流考核系数" },
  { key: "factor20b", label: "系数 20%", group: "现金流考核系数" },
  { key: "adjustedDistributable", label: "调整后可分配利润", group: "绩效" },
  { key: "headcount", label: "考核人数", group: "绩效" },
  { key: "perCapitaProfit", label: "人均考核利润", group: "绩效" },
  { key: "perCapitaWage", label: "人均绩效工资", group: "绩效" },
  { key: "wagePool", label: "经营单位分配绩效总额", group: "绩效" },
  { key: "wageAdjust", label: "调整", group: "绩效" },
  { key: "actualWage", label: "实发绩效工资总额", group: "绩效" },
  { key: "turnedInWage", label: "上缴绩效总额", group: "绩效" },
  { key: "revisedPerCapita", label: "修整后人均绩效", group: "绩效" },
  { key: "issuedPerCapita", label: "下发人均绩效工资", group: "绩效" },
  { key: "distributableWage", label: "可分配绩效工资总额", group: "绩效" },
  { key: "actualTurnInProfit", label: "实际上缴利润总额", group: "绩效" },
];
const RATE_KEYS = new Set<keyof PerfRollupRow>(["profitRate", "rateGap", "unsettledCostRate", "coverageRate"]);

interface RowDraft {
  orgId: number | null;
  orgName: string;
  serial: number | null;
  note: string;
  values: Record<string, number | null>;
}

const current = ref<PerfRollupRow | null>(null);
const editorOpen = ref(false);
const editorCreate = ref(false);
const savingRow = ref(false);
const candidates = ref<{ id: number; name: string }[]>([]);
const draft = ref<RowDraft>(blankDraft());
const fieldGroups = computed(() => {
  const groups: string[] = [];
  for (const field of BOARD_FIELDS) {
    if (!groups.includes(field.group)) {
      groups.push(field.group);
    }
  }
  return groups;
});

function blankDraft(): RowDraft {
  const values: Record<string, number | null> = {};
  for (const field of BOARD_FIELDS) {
    values[field.key] = null;
  }
  return { orgId: null, orgName: "", serial: null, note: "", values };
}

function fieldsOf(group: string): { key: keyof PerfRollupRow; label: string; group: string }[] {
  return BOARD_FIELDS.filter((field) => field.group === group);
}

function isRate(key: keyof PerfRollupRow): boolean {
  return RATE_KEYS.has(key);
}

function shownNumber(key: keyof PerfRollupRow): number | undefined {
  const value = draft.value.values[key];
  if (value == null || !Number.isFinite(value)) {
    return undefined;
  }
  return isRate(key) ? Math.round(value * 10000) / 100 : value;
}

function setShown(key: keyof PerfRollupRow, shown: number | undefined | null): void {
  if (shown == null || Number.isNaN(shown)) {
    draft.value.values[key] = null;
    return;
  }
  draft.value.values[key] = isRate(key) ? shown / 100 : shown;
}

function onCurrent(row: PerfRollupRow | undefined): void {
  current.value = row ?? null;
}

function onOrgPick(name: string): void {
  const found = candidates.value.find((item) => item.name === name);
  draft.value.orgId = found?.id ?? null;
}

async function openCreate(): Promise<void> {
  if (!canEditNote.value) {
    return;
  }
  const next = rows.value.reduce((max, row) => Math.max(max, row.serial ?? 0), 0) + 1;
  draft.value = blankDraft();
  draft.value.serial = next;
  editorCreate.value = true;
  editorOpen.value = true;
  try {
    candidates.value = await fetchRollupCandidates(yearNumber.value);
  } catch (e) {
    candidates.value = [];
    ElMessage.error(e instanceof Error ? e.message : "单位列表加载失败");
  }
}

function openEdit(row?: PerfRollupRow): void {
  const target = row?.orgId != null ? row : current.value;
  if (!target || !canEditNote.value) {
    return;
  }
  current.value = target;
  const values: Record<string, number | null> = {};
  for (const field of BOARD_FIELDS) {
    const raw = target[field.key];
    values[field.key] = typeof raw === "number" && Number.isFinite(raw) ? raw : null;
  }
  draft.value = {
    orgId: target.orgId,
    orgName: target.orgName,
    serial: target.serial ?? null,
    note: target.note ?? "",
    values,
  };
  editorCreate.value = false;
  editorOpen.value = true;
}

async function onSaveRow(): Promise<void> {
  if (savingRow.value) {
    return;
  }
  const year = yearNumber.value;
  savingRow.value = true;
  try {
    await saveRollupRow({
      year,
      orgId: editorCreate.value ? draft.value.orgId : draft.value.orgId,
      orgName: draft.value.orgName.trim(),
      note: draft.value.note,
      fields: { serial: draft.value.serial, ...draft.value.values },
    });
    if (year !== yearNumber.value) {
      throw new Error("年度已切换，请重新保存");
    }
    editorOpen.value = false;
    ElMessage.success("已保存");
    await reload();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  } finally {
    savingRow.value = false;
  }
}

async function onDelete(): Promise<void> {
  const row = current.value;
  if (!row || !canEditNote.value) {
    return;
  }
  try {
    await ElMessageBox.confirm("从本年总表去掉这一行？单位档案会保留。", "删除", { type: "warning" });
  } catch {
    return;
  }
  try {
    await deleteRollupRow(yearNumber.value, row.orgId);
    current.value = null;
    ElMessage.success("已从本年总表去掉");
    await reload();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "删除失败");
  }
}

onMounted(() => {
  void reload();
});
</script>
