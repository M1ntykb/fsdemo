import type { GridColumn } from "./sheetColumns";

const MAIN_COLUMN_DEFS: GridColumn[] = [
  { key: "serialText", label: "序号", width: 64, editable: false, input: "text", group: "base" },
  { key: "projectNo", label: "项目编号", width: 130, editable: false, input: "text", group: "base" },
  { key: "yearLabel", label: "年度", width: 120, editable: true, input: "text", group: "base" },
  { key: "projectName", label: "项目名称", width: 220, editable: true, input: "text", group: "base" },
  { key: "outputAmt", label: "总收入（产值含税）", width: 150, editable: true, input: "number", group: "收入情况" },
  { key: "settledAmt", label: "结算收入", width: 110, editable: true, input: "number", group: "收入情况" },
  { key: "vatAmt", label: "销项税", width: 100, editable: true, input: "number", group: "收入情况" },
  { key: "arAmt", label: "应收账款", width: 110, editable: true, input: "number", group: "收入情况" },
  { key: "unsettledAmt", label: "未结算收入", width: 120, editable: true, input: "number", group: "收入情况" },
  { key: "cashIncome", label: "收现收入", width: 110, editable: true, input: "number", group: "收入情况" },
  { key: "priorIncomeInc", label: "往年调增", width: 100, editable: false, formula: true, input: "number", group: "收入情况" },
  { key: "priorIncomeDecView", label: "往年调减", width: 110, editable: false, formula: true, input: "number", group: "收入情况" },
  { key: "incomeInc", label: "今年调增", width: 100, editable: true, input: "number", group: "收入情况" },
  { key: "incomeDecView", label: "今年调减", width: 110, editable: true, input: "number", group: "收入情况" },
  { key: "assessIncome", label: "考核收入", width: 110, editable: false, formula: true, input: "number", group: "收入情况" },
  { key: "costTransferred", label: "已结转成本", width: 120, editable: true, input: "number", group: "成本" },
  { key: "costUntransferred", label: "未结转成本", width: 120, editable: true, input: "number", group: "成本" },
  { key: "priorCostInc", label: "往年调增", width: 100, editable: false, formula: true, input: "number", group: "成本" },
  { key: "priorCostDecView", label: "往年调减", width: 110, editable: false, formula: true, input: "number", group: "成本" },
  { key: "costInc", label: "今年调增", width: 100, editable: true, input: "number", group: "成本" },
  { key: "costDecView", label: "今年调减", width: 110, editable: true, input: "number", group: "成本" },
  { key: "assessCost", label: "考核总成本", width: 120, editable: false, formula: true, input: "number", group: "成本" },
  { key: "grossMargin", label: "毛利润率", width: 110, editable: true, input: "number", digits: 2, percent: true, group: "利润" },
  { key: "budgetMargin", label: "单项目预算利润率", width: 150, editable: true, input: "number", digits: 2, percent: true, group: "利润" },
  { key: "priorProfitInc", label: "往年调增", width: 100, editable: false, formula: true, input: "number", group: "利润" },
  { key: "priorProfitDecView", label: "往年调减", width: 110, editable: false, formula: true, input: "number", group: "利润" },
  { key: "profitInc", label: "今年调增", width: 100, editable: true, input: "number", group: "利润" },
  { key: "profitDecView", label: "今年调减", width: 110, editable: true, input: "number", group: "利润" },
  { key: "assessProfit", label: "考核利润", width: 110, editable: false, formula: true, input: "number", group: "利润" },
  { key: "priorAllocProfit", label: "往年已分配利润", width: 140, editable: false, formula: true, input: "number", group: "利润" },
  { key: "allocProfit", label: "分配利润", width: 110, editable: false, formula: true, input: "number", group: "利润" },
];

/** 考核主表口诀。项目合计行计入单位考核，分年行只列示。 */
const MAIN_ASSESS_REF: Record<string, string> = {
  projectNo: "与本单位项目信息中的项目编号一致，请在项目信息里修改",
  outputAmt: "总收入（产值含税）。项目合计行汇总各业务年度",
  settledAmt: "结算收入",
  vatAmt: "销项税",
  arAmt: "应收账款",
  unsettledAmt: "未结算收入",
  cashIncome: "收现收入。口诀：结算收入 − 应收账款 / 税率",
  priorIncomeInc: "往年收入调增，由早于考核年的分年行合计",
  priorIncomeDecView: "往年收入调减，以负数显示",
  incomeInc: "今年收入调增",
  incomeDecView: "今年收入调减，表内以负数填列",
  assessIncome: "考核收入 = 收现收入 + 往年调增 + 今年调增 + 往年调减 + 今年调减",
  costTransferred: "已结转成本 = 结算收入 − 账面利润",
  costUntransferred: "未结转成本",
  priorCostInc: "往年成本调增，由早于考核年的分年行合计",
  priorCostDecView: "往年成本调减，以负数显示",
  costInc: "今年成本调增",
  costDecView: "今年成本调减，表内以负数填列",
  assessCost: "考核总成本 = 已结转 + 未结转 + 往年调增 + 今年调增 + 往年调减 + 今年调减",
  grossMargin: "毛利润率 = 1 − 考核总成本 × (1 + 税率) / 总收入",
  budgetMargin: "单项目预算利润率",
  priorProfitInc: "往年利润调增，由早于考核年的分年行合计",
  priorProfitDecView: "往年利润调减，以负数显示",
  profitInc: "今年利润调增",
  profitDecView: "今年利润调减，表内以负数填列",
  assessProfit: "考核利润 = 考核收入 × min(毛利润率, 预算利润率) + 往年利润调增 + 今年利润调增 + 往年利润调减 + 今年利润调减",
  priorAllocProfit: "往年已分配利润，由早于考核年的分年行分配利润合计",
  allocProfit: "分配利润 = 考核利润 + 往年已分配利润",
};

export const MAIN_COLUMNS: GridColumn[] = MAIN_COLUMN_DEFS.map((col) => {
  const refText = MAIN_ASSESS_REF[col.key];
  if (!refText) {
    return col;
  }
  return { ...col, assess: true, refText };
});

export const DEDUCT_COLUMNS: GridColumn[] = [
  { key: "projectNo", label: "项目编号", width: 130, editable: false, input: "text", group: "项目" },
  { key: "projectName", label: "项目名称", width: 180, editable: false, input: "text", group: "项目" },
  { key: "bizYear", label: "业务年度", width: 100, editable: false, input: "number", group: "项目" },
  { key: "ageYears", label: "账龄（年）", width: 100, editable: true, input: "number", group: "折减" },
  { key: "baseAmt", label: "折减基数", width: 110, editable: true, input: "number", group: "折减" },
  { key: "outputRate", label: "产值折减比例", width: 120, editable: false, formula: true, input: "number", digits: 2, percent: true, group: "折减" },
  { key: "outputDeduct", label: "折减产值", width: 110, editable: false, formula: true, input: "number", group: "折减" },
  { key: "outputAddback", label: "调增产值", width: 110, editable: true, input: "number", group: "折减" },
  { key: "collectionAmt", label: "当期回款", width: 110, editable: true, input: "number", group: "回款" },
  { key: "collectionDeduct", label: "折减回款", width: 110, editable: false, formula: true, input: "number", group: "回款" },
  { key: "profitRate", label: "项目利润率", width: 110, editable: true, input: "number", digits: 2, percent: true, group: "回款" },
  { key: "profitDeduct", label: "折减考核利润", width: 130, editable: false, formula: true, input: "number", group: "回款" },
  { key: "manualLabel", label: "手工覆盖", width: 100, editable: true, input: "select", group: "回款", options: ["否", "是"] },
  { key: "qualityLabel", label: "仅高质量指标", width: 120, editable: false, formula: true, input: "text", group: "回款" },
  { key: "remark", label: "备注", width: 160, editable: true, input: "text", group: "回款" },
];
