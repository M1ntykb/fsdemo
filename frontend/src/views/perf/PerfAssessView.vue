<template>
  <div class="workbench fs-fade-in">
    <nav class="sheet-tabs print-hide" aria-label="年度考核页签">
      <button type="button" class="tab" :class="{ on: tab === 'main' }" @click="tab = 'main'">考核主表</button>
      <button type="button" class="tab" :class="{ on: tab === 'deduct' }" @click="tab = 'deduct'">产值折减</button>
      <button type="button" class="tab" :class="{ on: tab === 'cleanup' }" @click="openCleanup">清理率</button>
      <button type="button" class="tab" :class="{ on: tab === 'adjust' }" @click="openAdjust">成本调整</button>
      <button type="button" class="tab" :class="{ on: tab === 'profit' }" @click="tab = 'profit'">利润分成</button>
      <button v-if="fullAccess" type="button" class="tab" :class="{ on: tab === 'duty' }" @click="openDuty">职务出勤</button>
    </nav>
    <div class="meta print-hide">
      <el-tag type="primary">经营单位考核</el-tag>
      <el-date-picker v-model="yearText" type="year" value-format="YYYY" format="YYYY年" @change="reload" />
      <el-select v-model="orgId" filterable :disabled="!fullAccess" placeholder="经营单位" style="width: 220px" @change="reload">
        <el-option v-for="org in orgs" :key="org.id" :label="org.name" :value="org.id" />
      </el-select>
      <el-tag v-if="status === 'LOCKED'" type="warning">该考核年度已锁定</el-tag>
      <YearApprovalEntry :year="year" :prepare="prepareYearSubmit" @changed="reload" />
      <span class="unit">单位：万元</span>
    </div>
    <PeriodBar mode="year" :status="status" :hint="yearHint" />
    <el-alert
      v-if="message"
      class="print-hide"
      type="warning"
      :closable="false"
      show-icon
      :title="message"
    />
    <div v-if="tab === 'main' || tab === 'deduct'" class="toolbar print-hide">
      <div class="tool-group">
        <el-button @click="reload">刷新</el-button>
        <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEdit" @click="onSave">保存</el-button>
        <el-button v-hasPermi="['perf:line:calc']" :disabled="!canEdit" @click="onCalc">计算</el-button>
      </div>
      <div class="tool-group">
        <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="onPull">引用12月明细</el-button>
        <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="addProject">新增项目</el-button>
        <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="addPriorRow">增补往年行</el-button>
        <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="removeSelected">删除选中行</el-button>
      </div>
    </div>
    <SheetGrid
      v-if="tab === 'main' || tab === 'deduct'"
      :rows="tab === 'main' ? gridRows : deductRows"
      :extra-columns="[]"
      :readonly="!canEdit"
      :selected-index="selected"
      schema="summary"
      :columns-override="tab === 'main' ? mainColumns : deductColumns"
      @update:rows="onGridRows"
      @update:selected-index="selected = $event"
    />
    <section v-else-if="tab === 'cleanup'" class="perf-pane">
      <p v-if="!cleanup?.ready" class="catalog-hint">{{ cleanup?.message || "正在读取12月清理表" }}</p>
      <template v-else>
        <el-alert
          :type="cleanup?.belowTen ? 'warning' : 'success'"
          :closable="false"
          show-icon
          :title="cleanupTitle"
        />
        <div class="perf-card">
          <h2>三年以上清理</h2>
          <dl class="stat-grid">
            <div><dt>年初基数</dt><dd>{{ show(cleanup?.baseAmt) }}</dd></div>
            <div><dt>本年清理</dt><dd>{{ show(cleanup?.cleanedAmt) }}</dd></div>
            <div><dt>清理比例</dt><dd>{{ ratioText }}</dd></div>
            <div><dt>经理扣减</dt><dd>{{ show(cleanup?.managerDeduct) }}</dd></div>
          </dl>
        </div>
      </template>
    </section>
    <template v-else-if="tab === 'profit'">
    <div class="toolbar print-hide">
      <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEdit" @click="onSaveOrg">保存并计算分成</el-button>
    </div>
    <section class="perf-pane">
      <div class="perf-split">
        <el-form class="perf-card perf-form" label-width="148px" label-position="left">
          <h2>手填</h2>
          <el-form-item label="单位收现收入"><el-input-number v-model="orgForm.cashIncome" :controls="false" :disabled="!canEdit" :precision="2" placeholder="空着按项目收现合计" /></el-form-item>
          <el-form-item label="净现金流"><el-input-number v-model="orgForm.netCash" :controls="false" :disabled="!canEdit" :precision="2" /></el-form-item>
          <el-form-item label="年初应收账款"><el-input-number v-model="orgForm.arOpening" :controls="false" :disabled="!canEdit" :precision="2" /></el-form-item>
          <el-form-item label="期末应收账款"><el-input-number v-model="orgForm.arEnding" :controls="false" :disabled="!canEdit" :precision="2" /></el-form-item>
          <el-form-item label="应收增加额"><el-input-number v-model="orgForm.arIncrease" :controls="false" :disabled="!canEdit" :precision="2" /></el-form-item>
          <el-form-item label="经营者系数人"><el-input-number v-model="orgForm.headcountOperator" :controls="false" :disabled="!canEdit" :precision="2" :min="0" /></el-form-item>
          <el-form-item label="员工考核人数"><el-input-number v-model="orgForm.headcountEmployee" :controls="false" :disabled="!canEdit" :precision="2" :min="0" /></el-form-item>
          <el-form-item label="考核人数兜底"><el-input-number v-model="orgForm.headcount" :controls="false" :disabled="!canEdit" :precision="2" :min="0" /></el-form-item>
          <el-form-item label="人数来源"><span>{{ headcountSourceLabel }}</span></el-form-item>
          <el-form-item label="全院调减系数"><el-input-number v-model="orgForm.scaleFactor" :controls="false" :disabled="!canEdit" :min="0" :max="1" :step="0.01" :precision="2" /></el-form-item>
        </el-form>
        <div>
          <section class="perf-card">
            <h2>利润</h2>
            <dl class="stat-grid">
              <div><dt>收现收入</dt><dd>{{ show(linkedCashIncome) }}</dd></div>
              <div><dt>初始考核利润</dt><dd>{{ show(orgResult.initialProfit) }}</dd></div>
              <div><dt>利润率</dt><dd>{{ rate(orgResult.profitRate) }}</dd></div>
              <div><dt>利润率扣减</dt><dd>{{ show(orgResult.rateDeduct) }}</dd></div>
              <div><dt>应收扣减</dt><dd>{{ show(orgResult.arDeduct) }}</dd></div>
              <div><dt>超限成本扣减</dt><dd>{{ show(orgResult.costExcessDeduct) }}</dd></div>
              <div><dt>可分配考核利润</dt><dd>{{ show(orgResult.distributable) }}</dd></div>
              <div><dt>净现金流覆盖率</dt><dd>{{ rate(orgResult.coverageRate) }}</dd></div>
              <div><dt>现金流扣减率</dt><dd>{{ rate(orgResult.cashflowDeductRate) }}</dd></div>
              <div><dt>现金流系数</dt><dd>{{ factorText(orgResult.cashflowFactor) }}</dd></div>
              <div><dt>调整后可分配利润</dt><dd>{{ show(orgResult.adjustedDistributable) }}</dd></div>
            </dl>
          </section>
          <section class="perf-card">
            <h2>分成</h2>
            <dl class="stat-grid">
              <div><dt>人均考核利润</dt><dd>{{ show(orgResult.perCapitaProfit) }}</dd></div>
              <div><dt>人均绩效</dt><dd>{{ show(orgResult.perCapitaWage) }}</dd></div>
              <div><dt>绩效总额</dt><dd>{{ show(orgResult.wagePool) }}</dd></div>
              <div><dt>院级预留</dt><dd>{{ show(orgResult.instituteHold) }}</dd></div>
              <div><dt>经理扣减</dt><dd>{{ show(orgResult.managerDeduct) }}</dd></div>
              <div><dt>可发</dt><dd>{{ show(orgResult.payableWage) }}</dd></div>
            </dl>
          </section>
        </div>
      </div>
      <section class="perf-card">
        <h2>国外最低收入</h2>
        <p class="catalog-hint">{{ people?.message || "计算分成后在这里对照保底" }}</p>
        <el-alert
          v-if="people?.poolOverflow"
          type="warning"
          :closable="false"
          show-icon
          title="经营者额度合计已经超过绩效总额。补差请到成本调整手工录入，这里不拦截。"
        />
        <el-table v-if="people?.overseas" :data="people.lines" border size="small" empty-text="还没有可对照的额度">
          <el-table-column prop="name" label="人员" min-width="120" />
          <el-table-column prop="roleLabel" label="角色" width="120" />
          <el-table-column label="额度" width="120" align="right"><template #default="{ row }">{{ show(row.quota) }}</template></el-table-column>
          <el-table-column label="下限" width="120" align="right"><template #default="{ row }">{{ show(row.floor) }}</template></el-table-column>
          <el-table-column label="差额" width="120" align="right"><template #default="{ row }">{{ show(row.shortfall) }}</template></el-table-column>
        </el-table>
      </section>
      <section class="perf-card">
        <div class="toolbar">
          <h2>经营者</h2>
          <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="addOperator">添加</el-button>
          <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEdit" @click="onSaveOperators">保存名单</el-button>
        </div>
        <el-table :data="operators" border size="small" empty-text="还没有经营者">
          <el-table-column label="姓名" min-width="140">
            <template #default="{ row }"><el-input v-model="row.personName" :disabled="!canEdit" maxlength="50" /></template>
          </el-table-column>
          <el-table-column label="角色" width="160">
            <template #default="{ row }">
              <el-select v-model="row.roleCode" :disabled="!canEdit" @change="onOperatorRole(row)">
                <el-option v-for="role in roleOptions" :key="role.code" :label="role.label" :value="role.code" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="份额" width="140">
            <template #default="{ row }">
              <el-input-number v-model="row.shareRatio" :disabled="!canEdit || row.roleCode === 'CHIEF'" :controls="false" :min="0.01" :max="1" :step="0.01" :precision="2" />
            </template>
          </el-table-column>
          <el-table-column label="额度" width="120" align="right"><template #default="{ row }">{{ show(row.quota) }}</template></el-table-column>
          <el-table-column label="备注" min-width="160">
            <template #default="{ row }"><el-input v-model="row.remark" :disabled="!canEdit" maxlength="200" /></template>
          </el-table-column>
          <el-table-column label="" width="80">
            <template #default="{ $index }"><el-button link :disabled="!canEdit" @click="operators.splice($index, 1)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </section>
    </section>
    </template>
    <template v-else-if="tab === 'duty'">
      <div class="toolbar print-hide">
        <el-select v-model="dutyMonth" style="width: 120px" @change="openDuty">
          <el-option v-for="month in months" :key="month" :label="`${month}月`" :value="month" />
        </el-select>
        <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="addDuty">添加</el-button>
        <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEdit" @click="onSaveDuty">保存出勤</el-button>
      </div>
      <section class="perf-pane">
        <el-table :data="dutyRows" border size="small" height="100%" empty-text="这个月还没有出勤记录">
          <el-table-column label="姓名" min-width="140">
            <template #default="{ row }"><el-input v-model="row.personName" :disabled="!canEdit" maxlength="50" /></template>
          </el-table-column>
          <el-table-column label="角色" width="160">
            <template #default="{ row }">
              <el-select v-model="row.roleCode" :disabled="!canEdit">
                <el-option v-for="role in roleOptions" :key="role.code" :label="role.label" :value="role.code" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="区域" width="120">
            <template #default="{ row }">
              <el-select v-model="row.regionCode" :disabled="!canEdit">
                <el-option label="国内" value="DOMESTIC" />
                <el-option label="国外" value="OVERSEAS" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="出勤天数" width="140">
            <template #default="{ row }"><el-input-number v-model="row.attendDays" :disabled="!canEdit" :controls="false" :min="0" :precision="2" /></template>
          </el-table-column>
          <el-table-column label="日历天数" width="140">
            <template #default="{ row }"><el-input-number v-model="row.calendarDays" :disabled="!canEdit" :controls="false" :min="28" :max="31" /></template>
          </el-table-column>
          <el-table-column label="" width="80">
            <template #default="{ $index }"><el-button link :disabled="!canEdit" @click="dutyRows.splice($index, 1)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </section>
    </template>
    <template v-else>
    <div class="toolbar print-hide">
      <el-button v-hasPermi="['perf:line:edit']" type="primary" :disabled="!canEdit" @click="onSaveAdjust">保存调整</el-button>
      <el-button v-hasPermi="['perf:line:edit']" :disabled="!canEdit" @click="addAdjust">加自由行</el-button>
      <span class="unit">调增 {{ show(adjustView?.adjustInc) }} · 调减 {{ show(adjustView?.adjustDec) }} · 净额 {{ show(adjustView?.adjustNet) }}</span>
    </div>
    <section class="perf-pane">
      <el-table class="adjust-table" :data="adjustRows" border size="small" height="100%">
        <el-table-column label="类别" min-width="180">
          <template #default="{ row }">
            <span v-if="row.preset === 1">{{ categoryLabel(row.categoryCode) }}</span>
            <el-select v-else v-model="row.categoryCode" :disabled="!canEdit" @change="onCategory(row)">
              <el-option v-for="item in adjustView?.categories || []" :key="item.code" :label="item.label" :value="item.code" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="方向" width="100">
          <template #default="{ row }">
            <el-select v-if="row.categoryCode === 'FREE' && row.preset !== 1" v-model="row.direction" :disabled="!canEdit">
              <el-option label="调增" value="INC" />
              <el-option label="调减" value="DEC" />
            </el-select>
            <span v-else>{{ row.direction === "DEC" ? "调减" : "调增" }}</span>
          </template>
        </el-table-column>
        <el-table-column label="项目" min-width="160">
          <template #default="{ row }">
            <el-input v-if="row.preset !== 1" v-model="row.projectId" :disabled="!canEdit" placeholder="项目编号，可空" />
          </template>
        </el-table-column>
        <el-table-column label="业务年度" width="120">
          <template #default="{ row }">
            <el-input-number v-if="row.preset !== 1" v-model="row.bizYear" :disabled="!canEdit" :controls="false" />
          </template>
        </el-table-column>
        <el-table-column label="金额" width="140">
          <template #default="{ row }">
            <el-input-number v-if="row.preset !== 1" v-model="row.amount" :disabled="!canEdit || row.categoryCode === 'HEAT'" :controls="false" :precision="2" />
            <span v-else-if="row.categoryCode === 'HEAT'">不计入</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.remark" :disabled="!canEdit" />
          </template>
        </el-table-column>
        <el-table-column label="" width="80">
          <template #default="{ row, $index }">
            <el-button v-if="row.preset !== 1" link :disabled="!canEdit" @click="adjustRows.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import SheetGrid from "../../components/SheetGrid.vue";
import PeriodBar from "../../components/PeriodBar.vue";
import YearApprovalEntry from "../../approval/YearApprovalEntry.vue";
import { fetchOrgTree } from "../../api";
import {
  calculateAssess,
  fetchAdjust,
  fetchAssess,
  fetchCleanupRate,
  fetchDuty,
  pullAssess,
  saveAdjust,
  saveAssessLines,
  saveDuty,
  saveOperators,
  saveOrgInputs,
  type PerfAdjustRow,
  type PerfAdjustView,
  type PerfCleanup,
  type PerfDutyRow,
  type PerfLine,
  type PerfOperatorRow,
  type PerfOrg,
  type PerfPeople,
  type PerfRoleCode,
} from "../../perfApi";
import { DEDUCT_COLUMNS, MAIN_COLUMNS } from "../../perfColumns";
import { formatRate, formatWan } from "../../perfFormat";
import type { OrgNode, SheetRow } from "../../types";
import { hasPermi } from "../../utils/permission";

type TabName = "main" | "deduct" | "cleanup" | "adjust" | "profit" | "duty";
type SectionCode = "SELF" | "INTERNAL" | "COOP";

const mainColumns = MAIN_COLUMNS;
const deductColumns = DEDUCT_COLUMNS;
const tab = ref<TabName>("main");
const yearText = ref(String(new Date().getFullYear()));
const orgId = ref<number | undefined>(undefined);
const orgs = ref<OrgNode[]>([]);
const status = ref("OPEN");
const node = ref<string | null>(null);
const message = ref("");
const gridRows = ref<SheetRow[]>([]);
const selected = ref(0);
const cleanup = ref<PerfCleanup | null>(null);
const adjustView = ref<PerfAdjustView | null>(null);
const adjustRows = ref<PerfAdjustRow[]>([]);
const orgForm = ref({
  cashIncome: null as number | null,
  netCash: null as number | null,
  arOpening: null as number | null,
  arEnding: null as number | null,
  arIncrease: null as number | null,
  headcount: null as number | null,
  headcountOperator: null as number | null,
  headcountEmployee: null as number | null,
  scaleFactor: 1 as number | null,
});
const orgResult = ref<PerfOrg>({});
const linkedCashIncome = computed(() => {
  if (orgResult.value.cashIncome != null) {
    const typed = Number(orgResult.value.cashIncome);
    if (Number.isFinite(typed)) return typed;
  }
  let sum = 0;
  let any = false;
  for (const row of gridRows.value) {
    if (row.rowKind !== "DATA") continue;
    const value = Number(row.cashIncome);
    if (!Number.isFinite(value)) continue;
    sum += value;
    any = true;
  }
  return any ? sum : null;
});
const people = ref<PerfPeople | null>(null);
const operators = ref<PerfOperatorRow[]>([]);
const dutyMonth = ref(new Date().getMonth() + 1);
const dutyRows = ref<PerfDutyRow[]>([]);
const months = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12];
const roleOptions: { code: PerfRoleCode; label: string }[] = [
  { code: "CHIEF", label: "正职" },
  { code: "ENGINEER", label: "主任工程师" },
  { code: "DEPUTY", label: "副职" },
  { code: "ASSISTANT", label: "经理助理" },
];
const fullAccess = ref(false);
const selfOrgId = ref<number | undefined>(undefined);

const deductRows = computed(() => gridRows.value.filter((row) => row.rowKind === "DATA" || row.rowKind === "SUBTOTAL" || row.rowKind === "TOTAL"));
const year = computed(() => Number(yearText.value));
const canEdit = computed(() => hasPermi("perf:line:edit") && status.value !== "LOCKED" && !node.value && orgId.value != null);
const yearHint = computed(() => {
  if (status.value === "LOCKED") {
    return "该考核年度已锁定，不能修改";
  }
  if (node.value) {
    return "考核年已提交，退回后才能修改";
  }
  return "该考核年度未锁定，可以修改";
});
const ratioText = computed(() => {
  const ratio = cleanup.value?.ratio;
  if (ratio == null) {
    return "—";
  }
  return `${(ratio * 100).toFixed(2)}%`;
});
const cleanupTitle = computed(() => {
  if (!cleanup.value?.belowTen) {
    return "已达到 10% 清理比例";
  }
  const amount = cleanup.value.managerDeduct;
  if (amount == null) {
    return "未达 10%，不兑现清欠奖励。请先在利润分成页计算，经理扣减才会写入";
  }
  return `未达 10%，不兑现清欠奖励。经理扣减 ${show(amount)} 万元`;
});
const headcountSourceLabel = computed(() => sourceLabel(orgResult.value.headcountSource));

function sourceLabel(source: PerfOrg["headcountSource"]): string {
  switch (source) {
    case "MANUAL":
    case null:
    case undefined:
      return "手工";
    case "HR_IMPORT":
      return "人力导入";
    default: {
      const unexpected: never = source;
      return unexpected;
    }
  }
}

function factorText(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(value)) {
    return "—";
  }
  return new Intl.NumberFormat("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value);
}

function defaultShare(role: PerfRoleCode): number {
  switch (role) {
    case "CHIEF":
      return 1;
    case "ENGINEER":
      return 0.85;
    case "DEPUTY":
      return 0.75;
    case "ASSISTANT":
      return 0.65;
    default: {
      const unexpected: never = role;
      return unexpected;
    }
  }
}

function onOperatorRole(row: PerfOperatorRow): void {
  row.shareRatio = defaultShare(row.roleCode);
}

function addOperator(): void {
  operators.value.push({ personName: "", roleCode: "DEPUTY", shareRatio: 0.75, remark: "" });
}

async function onSaveOperators(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    applyAssess(await saveOperators(year.value, orgId.value, operators.value));
    ElMessage.success("已保存经营者");
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "保存失败");
  }
}

function addDuty(): void {
  dutyRows.value.push({
    personName: "",
    roleCode: "CHIEF",
    regionCode: people.value?.overseas ? "OVERSEAS" : "DOMESTIC",
    attendDays: null,
    calendarDays: null,
    note: "",
  });
}

async function openDuty(): Promise<void> {
  tab.value = "duty";
  if (!fullAccess.value || orgId.value == null) {
    return;
  }
  try {
    const view = await fetchDuty(year.value, dutyMonth.value, orgId.value);
    dutyRows.value = view.rows ?? [];
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "加载失败");
  }
}

async function onSaveDuty(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    const view = await saveDuty({
      year: year.value,
      month: dutyMonth.value,
      orgId: orgId.value,
      rows: dutyRows.value,
    });
    dutyRows.value = view.rows ?? [];
    ElMessage.success("已保存出勤");
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "保存失败");
  }
}

function show(value: number | null | undefined): string {
  return formatWan(value);
}

function rate(value: number | null | undefined): string {
  return formatRate(value);
}

function sectionLabel(code: string | null | undefined): string {
  switch (code) {
    case "SELF":
      return "自有";
    case "INTERNAL":
      return "内部分包";
    case "COOP":
      return "合作";
    default:
      return "自有";
  }
}

function sectionCode(label: unknown): SectionCode {
  switch (String(label ?? "")) {
    case "内部分包":
      return "INTERNAL";
    case "合作":
      return "COOP";
    case "自有":
      return "SELF";
    default:
      return "SELF";
  }
}

function rowTitle(kind: string, section: string | null | undefined): string {
  if (kind === "DATA" || kind === "SUBTOTAL" || kind === "FEE" || kind === "TOTAL") {
    return titled(kind, section);
  }
  return sectionLabel(section);
}

function titled(kind: "DATA" | "SUBTOTAL" | "FEE" | "TOTAL", section: string | null | undefined): string {
  switch (kind) {
    case "FEE":
      return "日常费";
    case "TOTAL":
      return "合计";
    case "SUBTOTAL":
      return `${sectionLabel(section)}小计`;
    case "DATA":
      return sectionLabel(section);
    default: {
      const _never: never = kind;
      return _never;
    }
  }
}

function storedSection(code: string | null | undefined): SectionCode {
  switch (code) {
    case "INTERNAL":
      return "INTERNAL";
    case "COOP":
      return "COOP";
    case "SELF":
      return "SELF";
    default:
      return "SELF";
  }
}

function sectionBanner(code: SectionCode): string {
  switch (code) {
    case "SELF":
      return "自有项目";
    case "INTERNAL":
      return "内部合作项目";
    case "COOP":
      return "外部合作项目";
    default: {
      const unexpected: never = code;
      return unexpected;
    }
  }
}

function lineBand(line: PerfLine): string {
  const kind = line.rowKind || "DATA";
  if (kind === "DETAIL") {
    return "detail";
  }
  if (kind === "DATA" && line.serialNo != null && !/^(19|20)\d{2}$/.test(line.yearLabel ?? "")) {
    return "group";
  }
  if (kind === "SUBTOTAL" || kind === "TOTAL" || kind === "FEE") {
    return "total";
  }
  return "data";
}

function signedView(value: number | null | undefined): number | null {
  if (value == null) {
    return null;
  }
  return -value;
}

function signedStore(value: unknown): number | null {
  const parsed = num(value);
  if (parsed == null) {
    return null;
  }
  return -parsed;
}

function sectionRow(code: SectionCode): SheetRow {
  return {
    kind: "SUBTOTAL",
    rowKind: "SECTION",
    band: "section",
    sectionCode: code,
    projectName: sectionBanner(code),
    serialText: "",
    yearLabel: "",
  };
}

function presentLines(lines: PerfLine[]): SheetRow[] {
  const populated = new Set<string>();
  for (const line of lines) {
    if (line.rowKind === "DATA" || line.rowKind === "DETAIL") {
      populated.add(line.sectionCode || "SELF");
    }
  }
  const rows: SheetRow[] = [];
  let last = "";
  for (const line of lines) {
    const kind = line.rowKind || "DATA";
    if (kind === "SUBTOTAL" && line.sectionCode && !populated.has(line.sectionCode)) {
      continue;
    }
    if (kind === "DATA" || kind === "DETAIL") {
      const section = storedSection(line.sectionCode);
      if (section !== last) {
        rows.push(sectionRow(section));
        last = section;
      }
    } else if (kind === "SUBTOTAL") {
      last = "";
    }
    rows.push(toGrid(line));
  }
  return rows;
}

function toGrid(line: PerfLine): SheetRow {
  const kind = line.rowKind || "DATA";
  const band = lineBand(line);
  return {
    id: line.id != null ? String(line.id) : "",
    kind: kind === "DATA" || kind === "DETAIL" ? "DATA" : "SUBTOTAL",
    rowKind: kind,
    band,
    lineKey: line.lineKey ?? "",
    sectionCode: line.sectionCode ?? "",
    sectionLabel: rowTitle(kind, line.sectionCode),
    serialNo: line.serialNo ?? null,
    serialText: band === "group" && line.serialNo != null ? String(line.serialNo) : "",
    yearLabel: line.yearLabel || (line.bizYear != null ? String(line.bizYear) : ""),
    projectId: line.projectId ?? "",
    perfProjectId: line.projectId ?? "",
    projectNo: line.projectNo ?? "",
    projectName: line.projectName ?? "",
    partyA: line.partyA ?? "",
    bizYear: line.bizYear ?? null,
    regionCode: line.regionCode ?? "DOMESTIC",
    regionLabel: line.regionCode === "OVERSEAS" ? "国外" : "国内",
    ageYears: line.ageYears ?? null,
    baseAmt: line.baseAmt ?? null,
    outputRate: line.outputRate ?? null,
    outputDeduct: line.outputDeduct ?? null,
    outputAddback: line.outputAddback ?? null,
    collectionAmt: line.collectionAmt ?? null,
    collectionDeduct: line.collectionDeduct ?? null,
    profitRate: line.profitRate ?? null,
    profitDeduct: line.profitDeduct ?? null,
    manualOverride: line.manualOverride ?? 0,
    manualLabel: line.manualOverride === 1 ? "是" : "否",
    qualityLabel: line.qualityOnly === 1 ? "是" : "",
    outputAmt: line.outputAmt ?? null,
    settledAmt: line.settledAmt ?? null,
    vatAmt: line.vatAmt ?? null,
    arAmt: line.arAmt ?? null,
    unsettledAmt: line.unsettledAmt ?? null,
    costUntransferred: line.costUntransferred ?? null,
    costInc: line.costInc ?? null,
    costDec: line.costDec ?? null,
    priorCostInc: line.priorCostInc ?? null,
    priorCostDec: line.priorCostDec ?? null,
    priorCostDecView: signedView(line.priorCostDec),
    cashIncome: line.cashIncome ?? null,
    incomeInc: line.incomeInc ?? null,
    incomeDec: line.incomeDec ?? null,
    priorIncomeInc: line.priorIncomeInc ?? null,
    priorIncomeDec: line.priorIncomeDec ?? null,
    priorIncomeDecView: signedView(line.priorIncomeDec),
    incomeDecView: signedView(line.incomeDec),
    costDecView: signedView(line.costDec),
    assessIncome: line.assessIncome ?? null,
    costTransferred: line.costTransferred ?? null,
    assessCost: line.assessCost ?? null,
    grossMargin: line.grossMargin ?? null,
    budgetMargin: line.budgetMargin ?? null,
    profitInc: line.profitInc ?? null,
    profitDec: line.profitDec ?? null,
    priorProfitInc: line.priorProfitInc ?? null,
    priorProfitDec: line.priorProfitDec ?? null,
    priorProfitDecView: signedView(line.priorProfitDec),
    profitDecView: signedView(line.profitDec),
    assessProfit: line.assessProfit ?? null,
    costExcess: line.costExcess ?? null,
    bookProfit: line.bookProfit ?? null,
    allocProfit: line.allocProfit ?? null,
    priorAllocProfit: line.priorAllocProfit ?? null,
    adjustSplit: line.adjustSplit ?? 0,
    buildLabel: line.construction === 1 ? "是" : "否",
    remark: line.remark ?? "",
  };
}

function num(value: unknown): number | null {
  if (value == null || value === "") {
    return null;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

function fromGrid(row: SheetRow): PerfLine | null {
  const kind = String(row.rowKind ?? "");
  if (kind !== "DATA" && kind !== "DETAIL") {
    return null;
  }
  const projectId = String(row.perfProjectId ?? row.projectId ?? "").trim();
  if (!projectId) {
    return null;
  }
  const label = String(row.yearLabel ?? "").trim();
  const singleYear = /^(19|20)\d{2}$/.exec(label);
  let bizYear = num(row.bizYear);
  if (kind === "DETAIL" && singleYear) {
    bizYear = Number(singleYear[0]);
  } else if (bizYear == null && singleYear) {
    bizYear = Number(singleYear[0]);
  }
  const section = String(row.sectionCode ?? "");
  return {
    projectId,
    bizYear,
    rowKind: kind,
    serialNo: num(row.serialNo),
    yearLabel: label,
    sectionCode: section === "SELF" || section === "INTERNAL" || section === "COOP" ? section : sectionCode(row.sectionLabel),
    projectNo: String(row.projectNo ?? "").trim(),
    projectName: String(row.projectName ?? ""),
    partyA: String(row.partyA ?? ""),
    regionCode: row.regionCode === "OVERSEAS" ? "OVERSEAS" : "DOMESTIC",
    ageYears: num(row.ageYears),
    baseAmt: num(row.baseAmt),
    outputAddback: num(row.outputAddback),
    collectionAmt: num(row.collectionAmt),
    profitRate: num(row.profitRate),
    manualOverride: row.manualLabel === "是" ? 1 : 0,
    outputAmt: num(row.outputAmt),
    settledAmt: num(row.settledAmt),
    vatAmt: num(row.vatAmt),
    arAmt: num(row.arAmt),
    unsettledAmt: num(row.unsettledAmt),
    costUntransferred: num(row.costUntransferred),
    costInc: num(row.costInc),
    costDec: signedStore(row.costDecView),
    priorCostInc: num(row.priorCostInc),
    priorCostDec: signedStore(row.priorCostDecView),
    cashIncome: num(row.cashIncome),
    incomeInc: num(row.incomeInc),
    incomeDec: signedStore(row.incomeDecView),
    priorIncomeInc: num(row.priorIncomeInc),
    priorIncomeDec: signedStore(row.priorIncomeDecView),
    costTransferred: num(row.costTransferred),
    grossMargin: num(row.grossMargin),
    budgetMargin: num(row.budgetMargin),
    profitInc: num(row.profitInc),
    profitDec: signedStore(row.profitDecView),
    priorProfitInc: num(row.priorProfitInc),
    priorProfitDec: signedStore(row.priorProfitDecView),
    priorAllocProfit: num(row.priorAllocProfit),
    adjustSplit: row.adjustSplit === 1 ? 1 : 0,
    bookProfit: num(row.bookProfit),
    allocProfit: num(row.allocProfit),
    construction: row.construction === 1 || row.buildLabel === "是" ? 1 : 0,
    remark: String(row.remark ?? ""),
  };
}

function applyAssess(view: { status: string; node?: string | null; decemberReady: boolean; message?: string; lines: PerfLine[]; org?: PerfOrg | null; people?: PerfPeople | null }): void {
  status.value = view.status;
  node.value = view.node ?? null;
  message.value = view.decemberReady ? view.message || "" : "该经营单位尚未归档该年12月未结算收入明细";
  if (view.message) {
    message.value = view.message;
  }
  gridRows.value = presentLines(view.lines);
  const org = view.org ?? {};
  orgResult.value = org;
  orgForm.value = {
    cashIncome: org.cashIncome ?? null,
    netCash: org.netCash ?? null,
    arOpening: org.arOpening ?? null,
    arEnding: org.arEnding ?? null,
    arIncrease: org.arIncrease ?? null,
    headcount: org.headcount ?? null,
    headcountOperator: org.headcountOperator ?? null,
    headcountEmployee: org.headcountEmployee ?? null,
    scaleFactor: org.scaleFactor ?? 1,
  };
  people.value = view.people ?? null;
  operators.value = (view.people?.operators ?? []).map((row) => ({
    personName: row.personName,
    roleCode: row.roleCode,
    shareRatio: row.shareRatio ?? defaultShare(row.roleCode),
    quota: row.quota ?? null,
    remark: row.remark ?? "",
  }));
}

async function reload(): Promise<void> {
  if (orgId.value == null || !Number.isFinite(year.value)) {
    return;
  }
  try {
    applyAssess(await fetchAssess(year.value, orgId.value));
    if (tab.value === "cleanup") {
      await openCleanup();
    }
    if (tab.value === "adjust") {
      await openAdjust();
    }
    if (tab.value === "duty") {
      await openDuty();
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "加载失败");
  }
}

async function prepareYearSubmit(): Promise<void> {
  if (!canEdit.value || orgId.value == null) return;
  if (tab.value === "main" || tab.value === "deduct") {
    await persist();
    return;
  }
  if (tab.value === "adjust") {
    adjustView.value = await saveAdjust(year.value, orgId.value, adjustRows.value);
    return;
  }
  if (tab.value === "profit") {
    applyAssess(await saveOrgInputs(year.value, orgId.value, orgForm.value));
    await saveOperators(year.value, orgId.value, operators.value);
    return;
  }
  if (tab.value === "duty") {
    await saveDuty({ year: year.value, month: dutyMonth.value, orgId: orgId.value, rows: dutyRows.value });
  }
}

async function persist(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  const lines = gridRows.value.map(fromGrid).filter((line): line is PerfLine => line != null);
  applyAssess(await saveAssessLines(year.value, orgId.value, lines));
}

async function onSave(): Promise<void> {
  try {
    await persist();
    ElMessage.success("已保存");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function onCalc(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    await persist();
    applyAssess(await calculateAssess(year.value, orgId.value));
    ElMessage.success("已按账龄计算折减");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "计算失败");
  }
}

async function onPull(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    applyAssess(await pullAssess(year.value, orgId.value));
    ElMessage.success("已引用项目和12月明细");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "引用失败");
  }
}

function rowKey(row: SheetRow): string {
  if (row.id) {
    return `id:${row.id}`;
  }
  return `p:${String(row.projectId ?? "")}:${String(row.bizYear ?? "")}:${String(row.rowKind ?? "")}`;
}

function onGridRows(next: SheetRow[]): void {
  if (tab.value === "main") {
    gridRows.value = next;
    return;
  }
  const edited = new Map(next.map((row) => [rowKey(row), row]));
  gridRows.value = gridRows.value.map((row) => edited.get(rowKey(row)) ?? row);
}

function newLineId(): string {
  return `m${Date.now().toString(36)}`;
}

function placeRow(index: number, row: SheetRow): void {
  const next = gridRows.value.slice();
  const at = index < 0 || index > next.length ? next.length : index;
  next.splice(at, 0, row);
  gridRows.value = next;
  selected.value = at;
}

function addProject(): void {
  const anchor = gridRows.value[selected.value];
  const section = anchor?.sectionCode === "INTERNAL" || anchor?.sectionCode === "COOP" ? String(anchor.sectionCode) : "SELF";
  const id = newLineId();
  let index = gridRows.value.findIndex((item) => {
    const kind = String(item.rowKind ?? "");
    return kind === "SUBTOTAL" || kind === "FEE" || kind === "TOTAL";
  });
  if (anchor && (anchor.rowKind === "DATA" || anchor.rowKind === "DETAIL")) {
    index = selected.value + 1;
  } else if (index < 0) {
    index = gridRows.value.length;
  }
  placeRow(index, {
    kind: "DATA",
    rowKind: "DATA",
    band: "data",
    sectionCode: section,
    projectId: id,
    perfProjectId: id,
    projectName: "",
    yearLabel: String(year.value),
    bizYear: year.value,
    regionCode: anchor?.regionCode === "OVERSEAS" ? "OVERSEAS" : "DOMESTIC",
  });
}

function addPriorRow(): void {
  const anchor = gridRows.value[selected.value];
  const id = newLineId();
  const priorYear = year.value - 1;
  if (anchor && anchor.serialNo != null && (anchor.band === "group" || anchor.rowKind === "DETAIL")) {
    let index = selected.value;
    const serial = anchor.serialNo;
    for (let cursor = selected.value + 1; cursor < gridRows.value.length; cursor += 1) {
      const item = gridRows.value[cursor];
      if (item.serialNo !== serial || (item.band !== "group" && item.rowKind !== "DETAIL")) {
        break;
      }
      index = cursor;
    }
    placeRow(index + 1, {
      kind: "DATA",
      rowKind: "DETAIL",
      band: "detail",
      sectionCode: anchor.sectionCode,
      serialNo: serial,
      projectId: id,
      perfProjectId: id,
      projectNo: String(anchor.projectNo ?? ""),
      projectName: "",
      yearLabel: String(priorYear),
      bizYear: priorYear,
      regionCode: anchor.regionCode === "OVERSEAS" ? "OVERSEAS" : "DOMESTIC",
    });
    return;
  }
  placeRow(gridRows.value.length, {
    kind: "DATA",
    rowKind: "DATA",
    band: "data",
    sectionCode: "SELF",
    projectId: id,
    perfProjectId: id,
    projectName: "",
    yearLabel: String(priorYear),
    bizYear: priorYear,
    regionCode: "DOMESTIC",
    manualLabel: "否",
    buildLabel: "否",
  });
}

function removeSelected(): void {
  const row = gridRows.value[selected.value];
  const kind = String(row?.rowKind ?? "");
  if (kind !== "DATA" && kind !== "DETAIL") {
    ElMessage.warning("小计、合计和分段标题不能删除");
    return;
  }
  const serial = row.serialNo;
  const dropGroup = row.band === "group" && serial != null;
  gridRows.value = gridRows.value.filter((item, index) => {
    if (index === selected.value) {
      return false;
    }
    return !(dropGroup && item.rowKind === "DETAIL" && item.serialNo === serial);
  });
  if (selected.value >= gridRows.value.length) {
    selected.value = Math.max(0, gridRows.value.length - 1);
  }
  ElMessage.success("已从表格去掉，保存后生效");
}

async function onSaveOrg(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    applyAssess(await saveOrgInputs(year.value, orgId.value, orgForm.value));
    ElMessage.success("已计算利润和分成");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function openCleanup(): Promise<void> {
  tab.value = "cleanup";
  if (orgId.value == null) {
    return;
  }
  try {
    cleanup.value = await fetchCleanupRate(year.value, orgId.value);
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "清理率读取失败");
  }
}

async function openAdjust(): Promise<void> {
  tab.value = "adjust";
  if (orgId.value == null) {
    return;
  }
  try {
    const view = await fetchAdjust(year.value, orgId.value);
    adjustView.value = view;
    adjustRows.value = view.rows.map((row) => ({ ...row }));
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "调整明细读取失败");
  }
}

function categoryLabel(code: string): string {
  return adjustView.value?.categories.find((item) => item.code === code)?.label || code;
}

function onCategory(row: PerfAdjustRow): void {
  const found = adjustView.value?.categories.find((item) => item.code === row.categoryCode);
  if (found && row.categoryCode !== "FREE") {
    row.direction = found.direction;
  }
}

function addAdjust(): void {
  adjustRows.value.push({
    categoryCode: "FREE",
    direction: "INC",
    preset: 0,
    projectId: "",
    bizYear: year.value,
    amount: null,
    remark: "",
  });
}

async function onSaveAdjust(): Promise<void> {
  if (orgId.value == null) {
    return;
  }
  try {
    const view = await saveAdjust(year.value, orgId.value, adjustRows.value);
    adjustView.value = view;
    adjustRows.value = view.rows.map((row) => ({ ...row }));
    applyAssess(await fetchAssess(year.value, orgId.value));
    ElMessage.success("调整已回写到对应项目和业务年度");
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
  try {
    const tree = await fetchOrgTree();
    const list: OrgNode[] = [];
    flatten(tree, list);
    orgs.value = list;
    orgId.value = fullAccess.value ? list[0]?.id : selfOrgId.value;
    await reload();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "加载失败");
  }
});
</script>
