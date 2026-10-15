export type RoleCode =
  | "CASHIER"
  | "COMPREHENSIVE"
  | "OPS_SPECIALIST"
  | "DEPT_MANAGER"
  | "ACCOUNTANT"
  | "DIRECTOR_ASSISTANT"
  | "DEPUTY_DIRECTOR"
  | "DIRECTOR";

export interface LoginUser {
  userId: number;
  username: string;
  displayName: string;
  roleCode: RoleCode;
  orgId: number;
  fullAccess: boolean;
  permissions?: string[];
  token?: string;
  loginIp?: string;
  loginTime?: string;
  deptName?: string;
}

export interface OrgNode {
  id: number;
  name: string;
  nodeType: string;
  region: string;
  branch: string;
  fillable: boolean;
  children: OrgNode[];
}

export type RowKind = "DATA" | "TOTAL" | "UNIT" | "SUBTOTAL";

export interface SheetRow {
  id?: string;
  kind?: RowKind | string;
  seq?: number;
  orgId?: number;
  partyA?: string;
  projectName?: string;
  signDate?: string;
  duration?: string;
  progress?: string;
  contractAmt?: number | string | null;
  completedOutput?: number | string | null;
  priorSettled?: number | string | null;
  outputVat?: number | string | null;
  settleStatus?: string;
  settleSubtotal?: number | string | null;
  settlePrior?: number | string | null;
  settleCurrent?: number | string | null;
  currentVat?: number | string | null;
  profit?: number | string | null;
  arPart?: number | string | null;
  unsettledIncome?: number | string | null;
  prepay?: number | string | null;
  unsettledAr?: number | string | null;
  costUntransferred?: number | string | null;
  constSite?: number | string | null;
  prepaid?: number | string | null;
  revolving?: number | string | null;
  offBookPay?: number | string | null;
  estCost?: number | string | null;
  remark?: string;
  yearOutput?: number | string | null;
  costRate?: number | string | null;
  arSubtotal?: number | string | null;
  arDue?: number | string | null;
  arUndue?: number | string | null;
  formTime?: string;
  fillTime?: string;
  warnMonths?: number | string | null;
  collector?: string;
  planWork?: string;
  planCollect?: number | string | null;
  projectId?: string;
  projectNo?: string;
  contractNo?: string;
  orgNature?: string;
  projectNature?: string;
  projectRegion?: string;
  completeDate?: string;
  industry?: string;
  settledAmt?: number | string | null;
  invoicedAmt?: number | string | null;
  collectedAmt?: number | string | null;
  arAge?: string;
  reconcileStatus?: string;
  collectForecast?: string;
  collectProgress?: string;
  openingStockAmt?: number | string | null;
  openingAr?: number | string | null;
  openingUnsettled?: number | string | null;
  arCleanMonthAmt?: number | string | null;
  arCleanMonthMethod?: string;
  arCleanYearAmt?: number | string | null;
  arCleanYearMethod?: string;
  unsettledCleanMonthAmt?: number | string | null;
  unsettledCleanMonthMethod?: string;
  unsettledCleanYearAmt?: number | string | null;
  unsettledCleanYearMethod?: string;
  [key: string]: unknown;
}

export interface ProjectOption {
  id: string;
  projectNo?: string;
  partyA?: string;
  projectName?: string;
  signDate?: string;
  duration?: string;
  progress?: string;
  contractAmt?: number | string | null;
  completedOutput?: number | string | null;
  priorSettled?: number | string | null;
  outputVat?: number | string | null;
  settleStatus?: string;
}

export interface SheetChange {
  rowId: string;
  rowLabel: string;
  field: string;
  fieldLabel: string;
  before?: string;
  after?: string;
}

export interface PeriodStatus {
  status: "DRAFT" | "SUBMITTED" | "LOCKED";
  returned: boolean;
  editable: boolean;
  applies: boolean;
  hint: string;
  node?: string | null;
  returnComment?: string | null;
  changes?: SheetChange[];
}

export interface SheetView {
  rows: SheetRow[];
  extraColumns?: ExtraColumn[];
  projects?: ProjectOption[];
  updatedBy?: string;
  updatedAt?: string;
  kind?: string;
  periodStatus?: PeriodStatus;
}

export interface ExtraColumn {
  key: string;
  label: string;
  input: "text" | "number";
}

export interface TrailItem {
  id: number;
  username: string;
  displayName?: string;
  roleCode: RoleCode | string;
  orgId?: number | null;
  periodYear?: number | null;
  periodMonth?: number | null;
  target?: string | null;
  action: string;
  detail?: string | null;
  result?: string | null;
  createdAt: string;
}

export function roleLabel(role: RoleCode): string {
  switch (role) {
    case "CASHIER":
      return "出纳";
    case "COMPREHENSIVE":
      return "综合员";
    case "OPS_SPECIALIST":
      return "项目运营中心专员";
    case "DEPT_MANAGER":
      return "部门经理";
    case "ACCOUNTANT":
      return "会计";
    case "DIRECTOR_ASSISTANT":
      return "主任助理";
    case "DEPUTY_DIRECTOR":
      return "副主任";
    case "DIRECTOR":
      return "主任";
    default: {
      const _never: never = role;
      return _never;
    }
  }
}

export function actionLabel(action: string): string {
  switch (action) {
    case "LOGIN":
      return "登录";
    case "OPEN":
      return "打开";
    case "SAVE":
      return "保存";
    case "ADD_ROW":
      return "增行";
    case "DELETE_ROW":
      return "删行";
    case "CLEAR_ROW":
      return "清行";
    case "ADD_COL":
      return "增列";
    case "DELETE_COL":
      return "删列";
    case "CALC":
      return "计算";
    case "NEW_MONTH":
      return "开新月";
    case "IMPORT_PREV":
      return "导入上月";
    case "IMPORT_XLSX":
      return "导入表格";
    case "ADJUST":
      return "调差";
    case "PRINT":
      return "打印";
    case "EXPORT":
      return "导出";
    case "PULL_PROJECTS":
      return "拉取项目";
    case "ARCHIVE_IMPORT":
      return "历史归档";
    case "CHANGE_PASSWORD":
      return "改密";
    case "FORM_PREVIEW":
      return "表单预览";
    case "FORM_TEMPLATE":
      return "表单模板";
    default:
      return action;
  }
}
