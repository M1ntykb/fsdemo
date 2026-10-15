import type { FlowNodeView, FlowOpinion, FlowExpectation } from "./api";
import { http } from "./http";

export interface PerfLine {
  id?: number;
  lineKey?: string;
  rowKind: string;
  sectionCode?: string | null;
  projectId?: string | null;
  projectNo?: string | null;
  bizYear?: number | null;
  projectName?: string | null;
  partyA?: string | null;
  regionCode?: string | null;
  ageYears?: number | null;
  baseAmt?: number | null;
  outputRate?: number | null;
  outputDeduct?: number | null;
  outputAddback?: number | null;
  collectionAmt?: number | null;
  realizeRate?: number | null;
  collectionDeduct?: number | null;
  profitRate?: number | null;
  profitDeduct?: number | null;
  manualOverride?: number | null;
  qualityOnly?: number | null;
  outputAmt?: number | null;
  settledAmt?: number | null;
  vatAmt?: number | null;
  arAmt?: number | null;
  unsettledAmt?: number | null;
  costUntransferred?: number | null;
  costInc?: number | null;
  costDec?: number | null;
  priorCostInc?: number | null;
  priorCostDec?: number | null;
  cashIncome?: number | null;
  incomeInc?: number | null;
  incomeDec?: number | null;
  priorIncomeInc?: number | null;
  priorIncomeDec?: number | null;
  assessIncome?: number | null;
  costTransferred?: number | null;
  assessCost?: number | null;
  grossMargin?: number | null;
  budgetMargin?: number | null;
  profitInc?: number | null;
  profitDec?: number | null;
  priorProfitInc?: number | null;
  priorProfitDec?: number | null;
  assessProfit?: number | null;
  allocProfit?: number | null;
  priorAllocProfit?: number | null;
  adjustSplit?: number | null;
  bookProfit?: number | null;
  construction?: number | null;
  costExcess?: number | null;
  remark?: string | null;
  serialNo?: number | null;
  yearLabel?: string | null;
}

export interface PerfOrg {
  cashIncome?: number | null;
  netCash?: number | null;
  arOpening?: number | null;
  arEnding?: number | null;
  arIncrease?: number | null;
  headcount?: number | null;
  headcountOperator?: number | null;
  headcountEmployee?: number | null;
  headcountSource?: "MANUAL" | "HR_IMPORT" | null;
  scaleFactor?: number | null;
  initialProfit?: number | null;
  profitRate?: number | null;
  rateDeduct?: number | null;
  arDeduct?: number | null;
  costExcessDeduct?: number | null;
  coverageRate?: number | null;
  cashflowDeductRate?: number | null;
  cashflowFactor?: number | null;
  distributable?: number | null;
  adjustedDistributable?: number | null;
  managerDeduct?: number | null;
  instituteRatioApplied?: number | null;
  perCapitaProfit?: number | null;
  perCapitaWage?: number | null;
  wagePool?: number | null;
  instituteHold?: number | null;
  awardApproved?: number | null;
  payableWage?: number | null;
  awardEligible?: number | null;
}

export interface PerfAssess {
  year: number;
  orgId: number;
  status: string;
  node?: string | null;
  decemberReady: boolean;
  message?: string;
  lines: PerfLine[];
  org?: PerfOrg | null;
  people?: PerfPeople | null;
}

export interface PerfAdjustRow {
  id?: number;
  categoryCode: string;
  direction: string;
  projectId?: string | null;
  bizYear?: number | null;
  amount?: number | null;
  remark?: string | null;
  preset?: number | null;
  countInTotal?: number | null;
}

export interface PerfCategory {
  code: string;
  label: string;
  direction: string;
}

export interface PerfAdjustView {
  year: number;
  orgId: number;
  rows: PerfAdjustRow[];
  adjustInc?: number | null;
  adjustDec?: number | null;
  adjustNet?: number | null;
  categories: PerfCategory[];
}

export interface PerfCleanup {
  ready: boolean;
  baseAmt?: number | null;
  cleanedAmt?: number | null;
  ratio?: number | null;
  belowTen?: boolean;
  noReward?: boolean;
  managerCut?: boolean;
  managerDeduct?: number | null;
  message?: string;
}

export interface PerfRollupRow {
  orgId: number;
  orgName: string;
  adjustInc?: number | null;
  adjustDec?: number | null;
  adjustNet?: number | null;
  cleanupRatio?: number | null;
  belowTen?: boolean;
  cleanupReady?: boolean;
  cashIncome?: number | null;
  initialProfit?: number | null;
  profitInc?: number | null;
  profitDec?: number | null;
  priorAllocProfit?: number | null;
  profitDeduct?: number | null;
  profitRate?: number | null;
  rateDeduct?: number | null;
  arDeduct?: number | null;
  costExcessDeduct?: number | null;
  netCash?: number | null;
  distributable?: number | null;
  coverageRate?: number | null;
  cashflowDeductRate?: number | null;
  cashflowFactor?: number | null;
  adjustedDistributable?: number | null;
  managerDeduct?: number | null;
  headcount?: number | null;
  perCapitaProfit?: number | null;
  perCapitaWage?: number | null;
  wagePool?: number | null;
  instituteHold?: number | null;
  payableWage?: number | null;
  turnedInWage?: number | null;
  awardEligible?: number | null;
  overseas?: boolean;
  floorShortCount?: number | null;
  serial?: number | null;
  boardImported?: boolean;
  agedDeduct?: number | null;
  outputDeduct?: number | null;
  assessProfit?: number | null;
  rateGap?: number | null;
  arIncrease?: number | null;
  unsettledCostRate?: number | null;
  factor15?: number | null;
  factor20a?: number | null;
  factor10?: number | null;
  factor20b?: number | null;
  wageAdjust?: number | null;
  actualWage?: number | null;
  revisedPerCapita?: number | null;
  issuedPerCapita?: number | null;
  distributableWage?: number | null;
  actualTurnInProfit?: number | null;
  note?: string | null;
}

export interface PerfRollup {
  year: number;
  status: string;
  node?: string | null;
  returnComment?: string | null;
  canAct?: boolean;
  nodes?: FlowNodeView[];
  opinions?: FlowOpinion[];
  rows: PerfRollupRow[];
}

export type PerfRoleCode = "CHIEF" | "ENGINEER" | "DEPUTY" | "ASSISTANT";

export interface PerfOperatorRow {
  id?: number;
  personName: string;
  roleCode: PerfRoleCode;
  shareRatio?: number | null;
  quota?: number | null;
  remark?: string | null;
}

export interface PerfFloorLine {
  kind: "OPERATOR" | "STAFF";
  name: string;
  roleCode: string;
  roleLabel: string;
  quota?: number | null;
  floor?: number | null;
  shortfall?: number | null;
}

export interface PerfPeople {
  overseas: boolean;
  message?: string;
  shortCount?: number;
  staffPool?: number | null;
  poolOverflow?: boolean;
  operators: PerfOperatorRow[];
  lines: PerfFloorLine[];
  roles: { code: PerfRoleCode; label: string; defaultShare: string }[];
}

export interface PerfDutyRow {
  id?: number;
  personName: string;
  roleCode: PerfRoleCode;
  regionCode: "DOMESTIC" | "OVERSEAS";
  attendDays?: number | null;
  calendarDays?: number | null;
  note?: string | null;
}

async function read<T>(promise: Promise<{ data: { code: number; data: T; message?: string } }>): Promise<T> {
  const { data } = await promise;
  if (data.code !== 0) {
    throw new Error(data.message || "请求失败");
  }
  return data.data;
}

export function fetchAssess(year: number, orgId: number): Promise<PerfAssess> {
  return read(http.get("/perf/assess", { params: { year, orgId } }));
}

export function pullAssess(year: number, orgId: number): Promise<PerfAssess> {
  return read(http.post("/perf/assess/pull", { year, orgId }));
}

export function saveAssessLines(year: number, orgId: number, lines: PerfLine[]): Promise<PerfAssess> {
  return read(http.post("/perf/assess/lines", { year, orgId, lines }));
}

export function calculateAssess(year: number, orgId: number): Promise<PerfAssess> {
  return read(http.post("/perf/assess/calculate", { year, orgId }));
}

export function fetchCleanupRate(year: number, orgId: number): Promise<PerfCleanup> {
  return read(http.get("/perf/cleanup-rate", { params: { year, orgId } }));
}

export function fetchAdjust(year: number, orgId: number): Promise<PerfAdjustView> {
  return read(http.get("/perf/adjust", { params: { year, orgId } }));
}

export function saveAdjust(year: number, orgId: number, rows: PerfAdjustRow[]): Promise<PerfAdjustView> {
  return read(http.post("/perf/adjust", { year, orgId, rows }));
}

export function fetchRollup(year: number): Promise<PerfRollup> {
  return read(http.get("/perf/rollup", { params: { year } }));
}

export function saveOrgInputs(
  year: number,
  orgId: number,
  org: {
    cashIncome?: number | null;
    netCash?: number | null;
    arOpening?: number | null;
    arEnding?: number | null;
    arIncrease?: number | null;
    headcount?: number | null;
    headcountOperator?: number | null;
    headcountEmployee?: number | null;
    scaleFactor?: number | null;
  },
): Promise<PerfAssess> {
  return read(http.post("/perf/org", { year, orgId, org }));
}

export interface PerfAwardRow {
  id?: number;
  awardCode: string;
  declaredAmt?: number | null;
  approvedAmt?: number | null;
  status: string;
  remark?: string | null;
}

export interface PerfAwardView {
  year: number;
  orgId: number;
  awardEligible?: number | null;
  campaignStatus?: string;
  node?: string | null;
  rows: PerfAwardRow[];
  types: { code: string; label: string }[];
}

export function fetchAwards(year: number, orgId: number): Promise<PerfAwardView> {
  return read(http.get("/perf/awards", { params: { year, orgId } }));
}

export function saveAward(body: {
  id?: number;
  year: number;
  orgId: number;
  awardCode: string;
  declaredAmt?: number | null;
  approvedAmt?: number | null;
  status: string;
  remark?: string | null;
}): Promise<PerfAwardView> {
  return read(http.post("/perf/awards", body));
}

export function deleteAward(id: number): Promise<PerfAwardView> {
  return read(http.delete(`/perf/awards/${id}`));
}

export function fetchAnnex(year: number, orgId: number, sheet: string): Promise<{ rows: Record<string, unknown>[]; total?: number | null; campaignStatus?: string; node?: string | null }> {
  return read(http.get("/perf/annex", { params: { year, orgId, sheet } }));
}

export interface AnnexRow {
  id?: number;
  projectId?: string | null;
  lineName?: string | null;
  counterparty?: string | null;
  n1?: number | null;
  n2?: number | null;
  n3?: number | null;
  n4?: number | null;
  remark?: string | null;
}

export function saveAnnex(year: number, orgId: number, sheet: string, rows: Record<string, unknown>[]): Promise<{ rows: Record<string, unknown>[]; total?: number | null; campaignStatus?: string; node?: string | null }> {
  return read(http.post("/perf/annex", { year, orgId, sheet, rows }));
}

export function lockPerfYear(year: number, expected: FlowExpectation): Promise<{ year: number; status: string }> {
  return read(http.post("/perf/year/lock", { year, ...expected }));
}

export function submitPerfYear(year: number): Promise<{ status: string }> {
  return read(http.post("/perf/year/submit", { year }));
}

export function agreePerfYear(year: number, expected: FlowExpectation, comment?: string): Promise<{ status: string }> {
  return read(http.post("/perf/year/agree", { year, comment, ...expected }));
}

export function returnPerfYear(year: number, expected: FlowExpectation, comment?: string): Promise<{ status: string }> {
  return read(http.post("/perf/year/return", { year, comment, ...expected }));
}

export interface PerfYearParam {
  year: number;
  stored: boolean;
  cashflowSlope: number;
  cashflowCap: number;
  cashflowOverDeduct: number;
  instituteRatio: number;
  note?: string | null;
  status?: string;
}

export function fetchYearParam(year: number): Promise<PerfYearParam> {
  return read(http.get("/perf/year-param", { params: { year } }));
}

export function saveYearParam(body: {
  year: number;
  cashflowSlope: number;
  cashflowCap: number;
  cashflowOverDeduct: number;
  instituteRatio: number;
  note?: string | null;
}): Promise<PerfYearParam> {
  return read(http.post("/perf/year-param", body));
}

export function saveRollupNote(year: number, orgId: number, note: string): Promise<void> {
  return read(http.post("/perf/rollup-note", { year, orgId, note }));
}

export function fetchRollupCandidates(year: number): Promise<{ id: number; name: string }[]> {
  return read(http.get("/perf/rollup-candidates", { params: { year } }));
}

export function saveRollupRow(body: {
  year: number;
  orgId?: number | null;
  orgName: string;
  note?: string | null;
  fields: Record<string, number | null>;
}): Promise<void> {
  return read(http.post("/perf/rollup-row", body));
}

export function deleteRollupRow(year: number, orgId: number): Promise<void> {
  return read(http.delete("/perf/rollup-row", { params: { year, orgId } }));
}

export function saveOperators(year: number, orgId: number, rows: PerfOperatorRow[]): Promise<PerfAssess> {
  return read(http.post("/perf/operators", { year, orgId, rows }));
}

export function fetchDuty(year: number, month: number, orgId: number): Promise<{ calculated: boolean; rows: PerfDutyRow[] }> {
  return read(http.get("/perf/duty", { params: { year, month, orgId } }));
}

export function saveDuty(body: {
  year: number;
  month: number;
  orgId: number;
  rows: PerfDutyRow[];
}): Promise<{ calculated: boolean; rows: PerfDutyRow[] }> {
  return read(http.post("/perf/duty", body));
}

export interface PerfHrSheet {
  sheetName: string;
  normalizedName: string;
  orgId?: number | null;
  orgName?: string | null;
  operatorCount?: number | null;
  employeeCount?: number | null;
  total?: number | null;
  kind: "SPLIT" | "SINGLE" | "NONE";
  matched: boolean;
  warnings: string[];
}

export interface PerfHrPreview {
  year: number;
  fileName: string;
  fileSha256: string;
  detectedYear?: number | null;
  duplicate: boolean;
  locked: boolean;
  warnings: string[];
  sheets: PerfHrSheet[];
  orgOptions: { orgId: number; orgName: string }[];
}

export interface PerfHrBatch {
  id: number;
  year: number;
  fileName: string;
  fileSha256: string;
  uploadedBy?: string | null;
  uploadedAt?: string | null;
  matchedCount: number;
  unmatchedCount: number;
  status: string;
  note?: string | null;
}

export function previewHr(year: number, file: File): Promise<PerfHrPreview> {
  const form = new FormData();
  form.append("file", file);
  return read(http.post("/perf/hr/preview", form, { params: { year } }));
}

export function commitHr(file: File, confirm: { year: number; note?: string; rows: { sheetName: string; orgId: number }[] }): Promise<PerfHrBatch> {
  const form = new FormData();
  form.append("file", file);
  form.append("confirm", JSON.stringify(confirm));
  return read(http.post("/perf/hr/commit", form));
}

export function fetchHrBatches(year: number): Promise<PerfHrBatch[]> {
  return read(http.get("/perf/hr/batches", { params: { year } }));
}

export async function downloadHrBatch(id: number, fileName: string): Promise<void> {
  const response = await http.get(`/perf/hr/batches/${id}/file`, { responseType: "blob" });
  const url = URL.createObjectURL(response.data);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName || "hr-batch.xlsx";
  link.click();
  URL.revokeObjectURL(url);
}
