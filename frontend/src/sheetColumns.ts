export interface GridColumn {
  key: string;
  label: string;
  width: number;
  editable: boolean;
  formula?: boolean;
  input: "text" | "number" | "date" | "select";
  group: string;
  options?: string[];
  /** 参与今年考核计算，表格里标黄。 */
  assess?: boolean;
  /** 跨表引用，显示在公式栏。 */
  refText?: string;
  /** 数字显示小数位。缺省 2。 */
  digits?: number;
  /** 库存是小数比率，表格按百分数显示并带百分号。 */
  percent?: boolean;
}

const DETAIL_COLUMN_DEFS: GridColumn[] = [
  { key: "seq", label: "序号", width: 52, editable: false, input: "text", group: "base" },
  { key: "projectNo", label: "项目编号", width: 120, editable: false, input: "text", group: "base" },
  { key: "partyA", label: "甲方名称", width: 160, editable: true, input: "text", group: "base" },
  { key: "projectName", label: "工程名称", width: 180, editable: true, input: "text", group: "base" },
  { key: "signDate", label: "合同签订时间", width: 120, editable: true, input: "date", group: "contract" },
  { key: "duration", label: "工期及起止时间", width: 160, editable: true, input: "text", group: "contract" },
  { key: "progress", label: "项目进度", width: 120, editable: true, input: "select", group: "contract" },
  { key: "contractAmt", label: "合同价款(*决算价款)", width: 130, editable: true, input: "number", group: "contract" },
  { key: "completedOutput", label: "已完工产值", width: 110, editable: true, input: "number", group: "contract" },
  { key: "priorSettled", label: "往年已结算收入", width: 130, editable: true, input: "number", group: "contract" },
  { key: "outputVat", label: "销项税总额", width: 100, editable: true, input: "number", group: "contract" },
  { key: "settleStatus", label: "决算情况", width: 150, editable: true, input: "text", group: "contract" },
  { key: "settleSubtotal", label: "小计 8=9+10", width: 110, editable: false, formula: true, input: "number", group: "settle" },
  { key: "settlePrior", label: "结算往年收入", width: 110, editable: true, input: "number", group: "settle" },
  { key: "settleCurrent", label: "结算当年收入", width: 110, editable: true, input: "number", group: "settle" },
  { key: "currentVat", label: "当年销项税额", width: 110, editable: true, input: "number", group: "settle" },
  { key: "profit", label: "利润", width: 90, editable: true, input: "number", group: "settle" },
  { key: "arPart", label: "其中：应收账款", width: 120, editable: true, input: "number", group: "settle" },
  { key: "unsettledIncome", label: "未结算收入 14", width: 120, editable: false, formula: true, input: "number", group: "unsettle" },
  { key: "prepay", label: "预收账款", width: 100, editable: true, input: "number", group: "unsettle" },
  { key: "unsettledAr", label: "未结算应收账款", width: 120, editable: false, formula: true, input: "number", group: "unsettle" },
  { key: "costUntransferred", label: "未结转成本小计", width: 120, editable: false, formula: true, input: "number", group: "cost" },
  { key: "constSite", label: "工程施工余额", width: 110, editable: true, input: "number", group: "cost" },
  { key: "prepaid", label: "预付账款", width: 90, editable: true, input: "number", group: "cost" },
  { key: "revolving", label: "周转金", width: 80, editable: true, input: "number", group: "cost" },
  { key: "offBookPay", label: "账外应付", width: 90, editable: true, input: "number", group: "cost" },
  { key: "estCost", label: "预计成本", width: 90, editable: true, input: "number", group: "cost" },
  { key: "remark", label: "备注", width: 140, editable: true, input: "text", group: "other" },
  { key: "yearOutput", label: "当年累计完工产值", width: 130, editable: true, input: "number", group: "other" },
  { key: "costRate", label: "未结转成本率", width: 110, editable: false, formula: true, input: "number", group: "other" },
  { key: "arSubtotal", label: "期末应收小计", width: 110, editable: false, formula: true, input: "number", group: "ar" },
  { key: "arDue", label: "到期金额", width: 90, editable: true, input: "number", group: "ar" },
  { key: "arUndue", label: "未到期金额", width: 100, editable: true, input: "number", group: "ar" },
  { key: "formTime", label: "形成时间", width: 120, editable: true, input: "date", group: "ar" },
  { key: "fillTime", label: "填报时间", width: 120, editable: true, input: "date", group: "ar" },
  { key: "collector", label: "回款责任人", width: 100, editable: true, input: "text", group: "plan" },
  { key: "planWork", label: "清理措施", width: 140, editable: true, input: "text", group: "plan" },
  { key: "planCollect", label: "预计回款金额", width: 110, editable: true, input: "number", group: "plan" },
];

/** 今年考核会引用的明细列。公式口径仍是原口诀，这里只标明去向。 */
const DETAIL_ASSESS_REF: Record<string, string> = {
  completedOutput: "已完工产值。参与未结算收入；空的总收入会引用到经营单位考核表",
  priorSettled: "往年已结算收入。参与未结算收入",
  outputVat: "销项税总额。参与未结算收入",
  settlePrior: "结算往年收入。参与当年结算小计",
  settleCurrent: "结算当年收入。参与当年结算小计",
  settleSubtotal: "=结算往年收入+结算当年收入。引用到经营单位考核表「结算收入」",
  currentVat: "引用到经营单位考核表「销项税」",
  profit: "引用到经营单位考核表「账面利润」。已结转成本=结算收入−账面利润",
  arPart: "引用到经营单位考核表「应收账款」",
  unsettledIncome: "=已完工产值−往年已结算−销项税−结算小计−当年销项税。引用到经营单位考核表「未结算收入」",
  constSite: "工程施工余额。参与未结转成本",
  prepaid: "预付账款。参与未结转成本",
  revolving: "周转金。参与未结转成本",
  offBookPay: "账外应付。参与未结转成本",
  estCost: "预计成本。参与未结转成本",
  costUntransferred: "=工程施工+预付+周转金+账外应付+预计成本。引用到经营单位考核表「未结转成本」",
  yearOutput: "引用到经营单位考核表「总收入」",
};

export const DETAIL_COLUMNS: GridColumn[] = DETAIL_COLUMN_DEFS.map((col) => {
  const refText = DETAIL_ASSESS_REF[col.key];
  if (!refText) {
    return col;
  }
  return { ...col, assess: true, refText };
});

/** 汇总大表只保留测算总表左侧这一段：一行一个经营单位。 */
export const SUMMARY_COLUMNS: GridColumn[] = [
  { key: "seq", label: "序号", width: 52, editable: false, input: "text", group: "base" },
  { key: "partyA", label: "甲方名称", width: 160, editable: true, input: "text", group: "base" },
  { key: "contractAmt", label: "合同价款(*决算价款)", width: 140, editable: true, input: "number", group: "contract" },
  { key: "completedOutput", label: "已完工产值", width: 110, editable: true, input: "number", group: "contract" },
  { key: "priorSettled", label: "往年已结算收入", width: 130, editable: true, input: "number", group: "contract" },
  { key: "outputVat", label: "销项税总额", width: 110, editable: true, input: "number", group: "contract" },
  { key: "settleStatus", label: "决算情况", width: 140, editable: true, input: "text", group: "contract" },
  { key: "settleSubtotal", label: "小计", width: 100, editable: false, formula: true, input: "number", group: "yearPaid", refText: "8=9+10" },
  { key: "settlePrior", label: "结算往年收入", width: 120, editable: true, input: "number", group: "yearPaid" },
  { key: "settleCurrent", label: "结算当年收入", width: 120, editable: true, input: "number", group: "yearPaid" },
  { key: "currentVat", label: "当年销项税额", width: 120, editable: true, input: "number", group: "yearPaid" },
  { key: "profit", label: "利润", width: 90, editable: true, input: "number", group: "yearPaid" },
  { key: "arPart", label: "其中：应收账款", width: 130, editable: true, input: "number", group: "yearPaid" },
  { key: "unsettledIncome", label: "未结算收入小计", width: 140, editable: false, formula: true, input: "number", group: "unsettle", refText: "14=15+16=4-5-6-8-11" },
  { key: "prepay", label: "预收账款", width: 110, editable: true, input: "number", group: "unsettle" },
  { key: "unsettledAr", label: "未结算应收账款", width: 140, editable: false, formula: true, input: "number", group: "unsettle" },
  { key: "costUntransferred", label: "小计", width: 90, editable: false, formula: true, input: "number", group: "unsettle", refText: "17=SUM(18:22)" },
  { key: "constSite", label: "工程施工余额", width: 120, editable: true, input: "number", group: "unsettle" },
  { key: "prepaid", label: "预付账款", width: 100, editable: true, input: "number", group: "unsettle" },
  { key: "revolving", label: "周转金", width: 90, editable: true, input: "number", group: "unsettle" },
  { key: "offBookPay", label: "账外应付", width: 100, editable: true, input: "number", group: "unsettle" },
  { key: "estCost", label: "预计成本", width: 100, editable: true, input: "number", group: "unsettle" },
];

export const CONTRACT_FIELD_KEYS = [
  "partyA",
  "projectName",
  "signDate",
  "duration",
  "progress",
  "contractAmt",
  "completedOutput",
  "priorSettled",
  "outputVat",
  "settleStatus",
] as const;

export const CONTRACT_KEY_SET = new Set<string>(CONTRACT_FIELD_KEYS);

export const PROJECT_PICKER_COLUMN: GridColumn = {
  key: "projectId",
  label: "引用项目",
  width: 180,
  editable: true,
  input: "select",
  group: "base",
};

export const GROUP_LABEL: Record<string, string> = {
  base: "",
  contract: "合同情况",
  settle: "当年已结算",
  yearPaid: "当年已结算",
  unsettle: "未结算情况",
  cost: "未结转成本",
  other: "其他",
  ar: "期末应收款项",
  plan: "计划工作",
  extra: "自增列",
  identity: "项目基本信息",
  settleSnap: "结算情况",
  yearSettle: "当年结算情况及未结算情况",
  projectAr: "项目应收款项",
  cleanup: "清理措施",
  opening: "期初存量应收款项清理情况",
};

export const ORG_NATURE_OPTIONS = ["国企", "事业单位", "政府", "私企", "其他"] as const;

export const PROJECT_NATURE_OPTIONS = ["自营项目", "合作项目"] as const;

export const AR_AGE_OPTIONS = ["一年以内", "一到三年", "三到五年", "五年以上"] as const;

export const YES_NO_OPTIONS = ["是", "否"] as const;

export const PROGRESS_OPTIONS = ["未开工", "在施", "停工", "已完工待结算", "已决算"];

export const PROJECT_COLUMNS: GridColumn[] = [
  { key: "seq", label: "序号", width: 52, editable: false, input: "text", group: "base" },
  { key: "projectNo", label: "项目编号", width: 120, editable: true, input: "text", group: "identity" },
  { key: "accountClosed", label: "是否封账", width: 100, editable: true, input: "select", options: ["是", "否"], group: "identity" },
  { key: "projectName", label: "项目名称", width: 180, editable: true, input: "text", group: "identity" },
  { key: "partyA", label: "甲方名称", width: 160, editable: true, input: "text", group: "identity" },
  { key: "contractNo", label: "合同编号", width: 140, editable: true, input: "text", group: "identity" },
  { key: "contractAmt", label: "合同额(*决算价款)", width: 140, editable: true, input: "number", group: "identity" },
  { key: "orgNature", label: "单位性质", width: 120, editable: true, input: "select", group: "identity" },
  { key: "projectNature", label: "项目性质", width: 120, editable: true, input: "select", group: "identity" },
  { key: "projectRegion", label: "项目所在区域", width: 140, editable: true, input: "text", group: "identity" },
  { key: "duration", label: "合同约定工期", width: 160, editable: true, input: "text", group: "identity" },
  { key: "progress", label: "工程进度", width: 120, editable: true, input: "select", group: "identity" },
  { key: "completeDate", label: "完工时间", width: 120, editable: true, input: "date", group: "identity" },
  { key: "industry", label: "所属行业", width: 140, editable: true, input: "text", group: "identity" },
  { key: "signDate", label: "合同签订时间", width: 120, editable: true, input: "date", group: "identity" },
  { key: "settleStatus", label: "决算情况", width: 160, editable: true, input: "text", group: "settleSnap" },
  { key: "completedOutput", label: "已完工产值", width: 110, editable: true, input: "number", group: "settleSnap" },
  { key: "settledAmt", label: "已结算金额", width: 120, editable: false, formula: true, input: "number", group: "settleSnap" },
  { key: "invoicedAmt", label: "开票金额", width: 110, editable: true, input: "number", group: "settleSnap" },
  { key: "collectedAmt", label: "已回款金额", width: 110, editable: true, input: "number", group: "settleSnap" },
  { key: "costRate", label: "未结转成本率", width: 110, editable: false, formula: true, input: "number", group: "settleSnap" },
  { key: "yearOutput", label: "其中：当年完工产值", width: 140, editable: true, input: "number", group: "settleSnap" },
  { key: "priorSettled", label: "其中：往年已结算金额", width: 150, editable: true, input: "number", group: "settleSnap" },
  { key: "outputVat", label: "往年销项税总额", width: 120, editable: true, input: "number", group: "settleSnap" },
  { key: "settleSubtotal", label: "其中：当年结算金额", width: 140, editable: false, formula: true, input: "number", group: "settleSnap" },
  { key: "currentVat", label: "当年销项税额", width: 110, editable: true, input: "number", group: "settleSnap" },
  { key: "settlePrior", label: "结算往年收入", width: 110, editable: true, input: "number", group: "yearSettle" },
  { key: "settleCurrent", label: "结算当年收入", width: 110, editable: true, input: "number", group: "yearSettle" },
  { key: "profit", label: "利润", width: 90, editable: true, input: "number", group: "yearSettle" },
  { key: "arPart", label: "其中：应收账款", width: 120, editable: true, input: "number", group: "yearSettle" },
  { key: "unsettledIncome", label: "未结算收入小计", width: 130, editable: false, formula: true, input: "number", group: "yearSettle" },
  { key: "prepay", label: "预收账款", width: 100, editable: true, input: "number", group: "yearSettle" },
  { key: "unsettledAr", label: "未结算应收账款", width: 120, editable: false, formula: true, input: "number", group: "yearSettle" },
  { key: "costUntransferred", label: "未结转成本小计", width: 130, editable: false, formula: true, input: "number", group: "yearSettle" },
  { key: "constSite", label: "工程施工余额", width: 110, editable: true, input: "number", group: "yearSettle" },
  { key: "prepaid", label: "预付账款", width: 90, editable: true, input: "number", group: "yearSettle" },
  { key: "revolving", label: "周转金", width: 80, editable: true, input: "number", group: "yearSettle" },
  { key: "offBookPay", label: "账外应付", width: 90, editable: true, input: "number", group: "yearSettle" },
  { key: "estCost", label: "预计成本", width: 90, editable: true, input: "number", group: "yearSettle" },
  { key: "arSubtotal", label: "应收款项小计", width: 120, editable: false, formula: true, input: "number", group: "projectAr" },
  { key: "arDue", label: "到期金额", width: 90, editable: true, input: "number", group: "projectAr" },
  { key: "arUndue", label: "未到期金额", width: 100, editable: true, input: "number", group: "projectAr" },
  { key: "formTime", label: "形成时间", width: 120, editable: true, input: "date", group: "projectAr" },
  { key: "arAge", label: "账龄", width: 140, editable: true, input: "select", group: "projectAr" },
  { key: "reconcileStatus", label: "对账情况", width: 140, editable: true, input: "text", group: "projectAr" },
  { key: "collectForecast", label: "预计回款情况", width: 160, editable: true, input: "text", group: "cleanup" },
  { key: "collectProgress", label: "回款落实情况", width: 140, editable: true, input: "text", group: "cleanup" },
  { key: "collector", label: "回款责任人", width: 100, editable: true, input: "text", group: "cleanup" },
  { key: "planCollect", label: "预计回款金额", width: 110, editable: true, input: "number", group: "cleanup" },
  { key: "planWork", label: "清理措施", width: 140, editable: true, input: "text", group: "cleanup" },
  { key: "openingStockAmt", label: "期初存量金额", width: 120, editable: false, formula: true, input: "number", group: "opening" },
  { key: "openingAr", label: "其中：期初应收账款", width: 150, editable: true, input: "number", group: "opening" },
  { key: "arCleanMonthAmt", label: "当月清理金额（应收）", width: 150, editable: true, input: "number", group: "opening" },
  { key: "arCleanMonthMethod", label: "清理方式（应收当月）", width: 150, editable: true, input: "text", group: "opening" },
  { key: "arCleanYearAmt", label: "当年清理金额（应收）", width: 150, editable: true, input: "number", group: "opening" },
  { key: "arCleanYearMethod", label: "清理方式（应收当年）", width: 150, editable: true, input: "text", group: "opening" },
  { key: "openingUnsettled", label: "其中：期初未结算收入", width: 150, editable: true, input: "number", group: "opening" },
  { key: "unsettledCleanMonthAmt", label: "当月清理金额（未结算）", width: 160, editable: true, input: "number", group: "opening" },
  { key: "unsettledCleanMonthMethod", label: "清理方式（未结算当月）", width: 160, editable: true, input: "text", group: "opening" },
  { key: "unsettledCleanYearAmt", label: "当年清理金额（未结算）", width: 160, editable: true, input: "number", group: "opening" },
  { key: "unsettledCleanYearMethod", label: "清理方式（未结算当年）", width: 160, editable: true, input: "text", group: "opening" },
];

export function colLetter(index: number): string {
  let n = index;
  let label = "";
  do {
    label = String.fromCharCode(65 + (n % 26)) + label;
    n = Math.floor(n / 26) - 1;
  } while (n >= 0);
  return label;
}

export function extraGridColumn(key: string, label: string, input: "text" | "number"): GridColumn {
  return {
    key,
    label,
    width: 120,
    editable: true,
    input,
    group: "extra",
  };
}
