<template>
  <div class="project-catalog">
    <aside class="project-index" aria-label="项目列表">
      <div class="index-head">项目列表</div>
      <button
        v-for="item in listed"
        :key="item.id"
        type="button"
        class="index-item"
        :class="{ on: item.index === selectedIndex }"
        @click="emit('update:selectedIndex', item.index)"
      >
        <span class="idx">{{ item.seq }}</span>
        <span class="name">{{ item.title }}</span>
        <span class="sub">{{ item.sub }}</span>
      </button>
      <p v-if="listed.length === 0" class="empty-hint">暂无项目，点「增行」新增</p>
    </aside>
    <div v-if="current" class="project-card">
      <header class="proj-hero">
        <label class="proj-field wide">
          项目名称
            <el-input :model-value="text('projectName')" :disabled="readonly" @update:model-value="onText('projectName', $event)" />
        </label>
        <p class="org-line">主管单位：{{ orgName }}</p>
      </header>

      <section class="proj-block" aria-labelledby="proj-identity">
        <h4 id="proj-identity">合同信息</h4>
        <div class="proj-grid">
          <label class="proj-field">甲方名称
            <el-input :model-value="text('partyA')" :disabled="readonly" @update:model-value="onText('partyA', $event)" />
          </label>
          <label class="proj-field">合同编号
            <el-input :model-value="text('contractNo')" :disabled="readonly" @update:model-value="onText('contractNo', $event)" />
          </label>
          <label class="proj-field">合同额(*决算价款)
            <el-input :model-value="num('contractAmt')" :disabled="readonly" type="number" @update:model-value="onNum('contractAmt', $event)" />
          </label>
          <label class="proj-field">单位性质
            <el-select :model-value="text('orgNature')" :disabled="readonly" clearable placeholder="请选择" @change="onChoice('orgNature', $event)">
              <el-option v-for="opt in orgNatureOptions" :key="opt" :label="opt" :value="opt" />
            </el-select>
          </label>
          <label class="proj-field">项目性质
            <el-select :model-value="text('projectNature')" :disabled="readonly" clearable placeholder="请选择" @change="onChoice('projectNature', $event)">
              <el-option v-for="opt in projectNatureOptions" :key="opt" :label="opt" :value="opt" />
            </el-select>
          </label>
          <label class="proj-field">项目所在区域
            <el-input :model-value="text('projectRegion')" :disabled="readonly" @update:model-value="onText('projectRegion', $event)" />
          </label>
          <label class="proj-field">合同约定工期
            <el-input :model-value="text('duration')" :disabled="readonly" @update:model-value="onText('duration', $event)" />
          </label>
          <label class="proj-field">工程进度
            <el-select :model-value="text('progress')" :disabled="readonly" clearable placeholder="请选择" @change="onChoice('progress', $event)">
              <el-option v-for="opt in progressOptions" :key="opt" :label="opt" :value="opt" />
            </el-select>
          </label>
          <label class="proj-field">完工时间
            <el-date-picker :model-value="text('completeDate')" :disabled="readonly" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" @update:model-value="onChoice('completeDate', $event)" />
          </label>
          <label class="proj-field">所属行业
            <el-input :model-value="text('industry')" :disabled="readonly" @update:model-value="onText('industry', $event)" />
          </label>
          <label class="proj-field">合同签订时间
            <el-date-picker :model-value="text('signDate')" :disabled="readonly" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" @update:model-value="onChoice('signDate', $event)" />
          </label>
        </div>
      </section>

      <section class="proj-block" aria-labelledby="proj-settle">
        <h4 id="proj-settle">结算情况</h4>
        <div class="proj-grid">
          <label class="proj-field wide">决算情况
            <el-input :model-value="text('settleStatus')" :disabled="readonly" @update:model-value="onText('settleStatus', $event)" />
          </label>
          <label class="proj-field">已完工产值
            <el-input :model-value="num('completedOutput')" :disabled="readonly" type="number" @update:model-value="onNum('completedOutput', $event)" />
          </label>
          <label class="proj-field">已结算金额
            <el-input :model-value="display('settledAmt')" disabled />
          </label>
          <label class="proj-field">开票金额
            <el-input :model-value="num('invoicedAmt')" :disabled="readonly" type="number" @update:model-value="onNum('invoicedAmt', $event)" />
          </label>
          <label class="proj-field">已回款金额
            <el-input :model-value="num('collectedAmt')" :disabled="readonly" type="number" @update:model-value="onNum('collectedAmt', $event)" />
          </label>
          <label class="proj-field">未结转成本率
            <el-input :model-value="display('costRate')" disabled />
          </label>
          <label class="proj-field">其中：当年完工产值
            <el-input :model-value="num('yearOutput')" :disabled="readonly" type="number" @update:model-value="onNum('yearOutput', $event)" />
          </label>
          <label class="proj-field">其中：往年已结算金额
            <el-input :model-value="num('priorSettled')" :disabled="readonly" type="number" @update:model-value="onNum('priorSettled', $event)" />
          </label>
          <label class="proj-field">往年销项税总额
            <el-input :model-value="num('outputVat')" :disabled="readonly" type="number" @update:model-value="onNum('outputVat', $event)" />
          </label>
          <label class="proj-field">其中：当年结算金额
            <el-input :model-value="display('settleSubtotal')" disabled />
          </label>
          <label class="proj-field">当年销项税额
            <el-input :model-value="num('currentVat')" :disabled="readonly" type="number" @update:model-value="onNum('currentVat', $event)" />
          </label>
        </div>
      </section>

      <section class="proj-block" aria-labelledby="proj-year">
        <h4 id="proj-year">当年结算情况及未结算情况</h4>
        <div class="proj-grid">
          <label class="proj-field">当年结算收入小计
            <el-input :model-value="display('settleSubtotal')" disabled />
          </label>
          <label class="proj-field">结算往年收入
            <el-input :model-value="num('settlePrior')" :disabled="readonly" type="number" @update:model-value="onNum('settlePrior', $event)" />
          </label>
          <label class="proj-field">结算当年收入
            <el-input :model-value="num('settleCurrent')" :disabled="readonly" type="number" @update:model-value="onNum('settleCurrent', $event)" />
          </label>
          <label class="proj-field">利润
            <el-input :model-value="num('profit')" :disabled="readonly" type="number" @update:model-value="onNum('profit', $event)" />
          </label>
          <label class="proj-field">其中：应收账款
            <el-input :model-value="num('arPart')" :disabled="readonly" type="number" @update:model-value="onNum('arPart', $event)" />
          </label>
          <label class="proj-field">未结算收入小计
            <el-input :model-value="display('unsettledIncome')" disabled />
          </label>
          <label class="proj-field">预收账款
            <el-input :model-value="num('prepay')" :disabled="readonly" type="number" @update:model-value="onNum('prepay', $event)" />
          </label>
          <label class="proj-field">未结算应收账款
            <el-input :model-value="display('unsettledAr')" disabled />
          </label>
          <label class="proj-field">未结转成本小计
            <el-input :model-value="display('costUntransferred')" disabled />
          </label>
          <label class="proj-field">工程施工余额
            <el-input :model-value="num('constSite')" :disabled="readonly" type="number" @update:model-value="onNum('constSite', $event)" />
          </label>
          <label class="proj-field">预付账款
            <el-input :model-value="num('prepaid')" :disabled="readonly" type="number" @update:model-value="onNum('prepaid', $event)" />
          </label>
          <label class="proj-field">周转金
            <el-input :model-value="num('revolving')" :disabled="readonly" type="number" @update:model-value="onNum('revolving', $event)" />
          </label>
          <label class="proj-field">账外应付
            <el-input :model-value="num('offBookPay')" :disabled="readonly" type="number" @update:model-value="onNum('offBookPay', $event)" />
          </label>
          <label class="proj-field">预计成本
            <el-input :model-value="num('estCost')" :disabled="readonly" type="number" @update:model-value="onNum('estCost', $event)" />
          </label>
        </div>
      </section>

      <section class="proj-block" aria-labelledby="proj-ar">
        <h4 id="proj-ar">项目应收款项</h4>
        <div class="proj-grid">
          <label class="proj-field">应收款项小计
            <el-input :model-value="display('arSubtotal')" disabled />
          </label>
          <label class="proj-field">到期金额
            <el-input :model-value="num('arDue')" :disabled="readonly" type="number" @update:model-value="onNum('arDue', $event)" />
          </label>
          <label class="proj-field">未到期金额
            <el-input :model-value="num('arUndue')" :disabled="readonly" type="number" @update:model-value="onNum('arUndue', $event)" />
          </label>
          <label class="proj-field">形成时间
            <el-date-picker :model-value="text('formTime')" :disabled="readonly" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" @update:model-value="onChoice('formTime', $event)" />
          </label>
          <label class="proj-field">账龄
            <el-select :model-value="text('arAge')" :disabled="readonly" clearable placeholder="请选择" @change="onChoice('arAge', $event)">
              <el-option v-for="opt in arAgeOptions" :key="opt" :label="opt" :value="opt" />
            </el-select>
          </label>
          <label class="proj-field">对账情况
            <el-input :model-value="text('reconcileStatus')" :disabled="readonly" @update:model-value="onText('reconcileStatus', $event)" />
          </label>
        </div>
      </section>

      <section class="proj-block" aria-labelledby="proj-clean">
        <h4 id="proj-clean">清理措施</h4>
        <div class="proj-grid">
          <label class="proj-field wide">预计回款情况
            <el-input :model-value="text('collectForecast')" :disabled="readonly" @update:model-value="onText('collectForecast', $event)" />
          </label>
          <label class="proj-field">回款落实情况
            <el-input :model-value="text('collectProgress')" :disabled="readonly" @update:model-value="onText('collectProgress', $event)" />
          </label>
          <label class="proj-field">回款责任人
            <el-input :model-value="text('collector')" :disabled="readonly" @update:model-value="onText('collector', $event)" />
          </label>
          <label class="proj-field">预计回款金额
            <el-input :model-value="num('planCollect')" :disabled="readonly" type="number" @update:model-value="onNum('planCollect', $event)" />
          </label>
          <label class="proj-field wide">清理措施
            <el-input :model-value="text('planWork')" :disabled="readonly" @update:model-value="onText('planWork', $event)" />
          </label>
        </div>
      </section>

      <section class="proj-block" aria-labelledby="proj-opening">
        <h4 id="proj-opening">期初存量应收款项清理情况</h4>
        <div class="proj-grid">
          <label class="proj-field">期初存量金额
            <el-input :model-value="display('openingStockAmt')" disabled />
          </label>
          <label class="proj-field">其中：期初应收账款
            <el-input :model-value="num('openingAr')" :disabled="readonly" type="number" @update:model-value="onNum('openingAr', $event)" />
          </label>
          <label class="proj-field">当月清理金额（应收）
            <el-input :model-value="num('arCleanMonthAmt')" :disabled="readonly" type="number" @update:model-value="onNum('arCleanMonthAmt', $event)" />
          </label>
          <label class="proj-field">清理方式（应收当月）
            <el-input :model-value="text('arCleanMonthMethod')" :disabled="readonly" @update:model-value="onText('arCleanMonthMethod', $event)" />
          </label>
          <label class="proj-field">当年清理金额（应收）
            <el-input :model-value="num('arCleanYearAmt')" :disabled="readonly" type="number" @update:model-value="onNum('arCleanYearAmt', $event)" />
          </label>
          <label class="proj-field">清理方式（应收当年）
            <el-input :model-value="text('arCleanYearMethod')" :disabled="readonly" @update:model-value="onText('arCleanYearMethod', $event)" />
          </label>
          <label class="proj-field">其中：期初未结算收入
            <el-input :model-value="num('openingUnsettled')" :disabled="readonly" type="number" @update:model-value="onNum('openingUnsettled', $event)" />
          </label>
          <label class="proj-field">当月清理金额（未结算）
            <el-input :model-value="num('unsettledCleanMonthAmt')" :disabled="readonly" type="number" @update:model-value="onNum('unsettledCleanMonthAmt', $event)" />
          </label>
          <label class="proj-field">清理方式（未结算当月）
            <el-input :model-value="text('unsettledCleanMonthMethod')" :disabled="readonly" @update:model-value="onText('unsettledCleanMonthMethod', $event)" />
          </label>
          <label class="proj-field">当年清理金额（未结算）
            <el-input :model-value="num('unsettledCleanYearAmt')" :disabled="readonly" type="number" @update:model-value="onNum('unsettledCleanYearAmt', $event)" />
          </label>
          <label class="proj-field">清理方式（未结算当年）
            <el-input :model-value="text('unsettledCleanYearMethod')" :disabled="readonly" @update:model-value="onText('unsettledCleanYearMethod', $event)" />
          </label>
        </div>
      </section>

      <section v-if="extraColumns.length > 0" class="proj-block" aria-labelledby="proj-extra">
        <h4 id="proj-extra">自增列</h4>
        <div class="proj-grid">
          <label v-for="col in extraColumns" :key="col.key" class="proj-field">
            {{ col.label }}
            <el-input
              :model-value="col.input === 'number' ? num(col.key) : text(col.key)"
              :disabled="readonly"
              :type="col.input === 'number' ? 'number' : 'text'"
              @update:model-value="onExtra(col, $event)"
            />
          </label>
        </div>
      </section>
    </div>
    <p v-else class="empty-hint card-empty">请选择左侧项目，或点「增行」新增</p>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import type { ExtraColumn, SheetRow } from "../types";
import { AR_AGE_OPTIONS, ORG_NATURE_OPTIONS, PROGRESS_OPTIONS, PROJECT_NATURE_OPTIONS } from "../sheetColumns";

const props = defineProps<{
  rows: SheetRow[];
  extraColumns: ExtraColumn[];
  readonly: boolean;
  selectedIndex: number;
  orgName: string;
}>();

const emit = defineEmits<{
  (e: "update:rows", rows: SheetRow[]): void;
  (e: "update:selectedIndex", index: number): void;
}>();

const orgNatureOptions = ORG_NATURE_OPTIONS;
const projectNatureOptions = PROJECT_NATURE_OPTIONS;
const progressOptions = PROGRESS_OPTIONS;
const arAgeOptions = AR_AGE_OPTIONS;

const listed = computed(() =>
  props.rows
    .map((row, index) => ({ row, index }))
    .filter((item) => item.row.kind !== "TOTAL" && item.row.kind !== "SUBTOTAL" && item.row.kind !== "UNIT")
    .map((item) => ({
      id: String(item.row.id ?? item.index),
      index: item.index,
      seq: item.row.seq ?? item.index + 1,
      title: String(item.row.projectName ?? "").trim() || "未命名项目",
      sub: String(item.row.partyA ?? "").trim() || "未填甲方",
    })),
);

const current = computed(() => {
  const row = props.rows[props.selectedIndex];
  if (!row || row.kind === "TOTAL" || row.kind === "SUBTOTAL" || row.kind === "UNIT") {
    return null;
  }
  return row;
});

function text(key: string): string {
  const value = current.value?.[key];
  return value == null ? "" : String(value);
}

function num(key: string): string {
  const value = current.value?.[key];
  return value == null || value === "" ? "" : String(value);
}

function display(key: string): string {
  const value = current.value?.[key];
  if (value == null || value === "") {
    return "";
  }
  if (typeof value === "number") {
    return Number.isInteger(value) ? String(value) : value.toFixed(4).replace(/0+$/, "").replace(/\.$/, "");
  }
  return String(value);
}

function patch(key: string, value: unknown): void {
  const index = props.selectedIndex;
  if (index < 0 || !current.value) {
    return;
  }
  const next = props.rows.map((row, i) => (i === index ? { ...row, [key]: value } : row));
  emit("update:rows", next);
}

function onText(key: string, raw: unknown): void {
  patch(key, raw == null ? "" : String(raw));
}

function onNum(key: string, raw: unknown): void {
  const textVal = raw == null ? "" : String(raw);
  patch(key, textVal === "" ? null : Number(textVal));
}

function onChoice(key: string, raw: unknown): void {
  if (raw == null || raw === "") {
    patch(key, "");
    return;
  }
  patch(key, String(raw));
}

function onExtra(col: ExtraColumn, raw: unknown): void {
  switch (col.input) {
    case "number":
      onNum(col.key, raw);
      return;
    case "text":
      onText(col.key, raw);
      return;
    default: {
      const _never: never = col.input;
      return _never;
    }
  }
}
</script>
