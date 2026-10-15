import type { ExtraColumn, LoginUser, OrgNode, PeriodStatus, SheetRow, SheetView, TrailItem } from "./types";
import { http } from "./http";

export async function changePassword(oldPassword: string, newPassword: string) {
  const { data } = await http.put<{ code: number; message: string }>("/auth/password", {
    oldPassword,
    newPassword,
  });
  if (data.code !== 0) {
    throw new Error(data.message);
  }
}

export async function loginApi(username: string, password: string) {
  const { data } = await http.post<{ code: number; message: string; data: { token: string; user: LoginUser } }>(
    "/auth/login",
    { username, password },
  );
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function fetchOrgTree() {
  const { data } = await http.get<{ code: number; data: OrgNode[] }>("/orgs/tree");
  return data.data;
}

export async function fetchOverview(year: number, month: number) {
  const { data } = await http.get<{ code: number; data: OverviewItem[] }>("/sheets/overview", {
    params: { year, month },
  });
  return data.data;
}

export async function fetchSheet(year: number, month: number, orgId: number, kind: string) {
  const { data } = await http.get<{ code: number; data: SheetView }>("/sheets", {
    params: { year, month, orgId, kind },
  });
  return data.data;
}

export async function saveSheet(
  year: number,
  month: number,
  orgId: number,
  kind: string,
  rows: SheetRow[],
  extraColumns: ExtraColumn[],
) {
  const { data } = await http.post<{
    code: number;
    message: string;
    data: SheetView;
  }>("/sheets", {
    year,
    month,
    orgId,
    kind,
    rows,
    extraColumns,
  });
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function calculateSheet(
  year: number,
  month: number,
  orgId: number,
  kind: string,
  rows: SheetRow[],
  extraColumns: ExtraColumn[],
) {
  const { data } = await http.post<{
    code: number;
    message: string;
    data: SheetView;
  }>("/sheets/calculate", {
    year,
    month,
    orgId,
    kind,
    rows,
    extraColumns,
  });
  if (data.code !== 0) {
    throw new Error(data.message || "计算失败");
  }
  return data.data;
}

export async function pullProjects(year: number, month: number, orgId: number) {
  const { data } = await http.post<{
    code: number;
    message: string;
    data: SheetView;
  }>("/sheets/pull-projects", { year, month, orgId });
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function importPrevMonth(year: number, month: number, orgId: number, kind: string) {
  const { data } = await http.post<{
    code: number;
    message: string;
    data: SheetView;
  }>("/sheets/import-prev", { year, month, orgId, kind });
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function importXlsxFile(year: number, month: number, orgId: number, file: File) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await http.post<{
    code: number;
    message: string;
    data: SheetView;
  }>(`/sheets/import-xlsx?year=${year}&month=${month}&orgId=${orgId}`, form);
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function downloadImportTemplate(): Promise<void> {
  const { data } = await http.get<Blob>("/sheets/import-template", { responseType: "blob" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(data);
  a.download = "unsettled-template.xlsx";
  a.click();
  URL.revokeObjectURL(a.href);
}

export async function exportTrails(params: {
  roleCode?: string;
  username?: string;
  action?: string;
  year?: number;
  month?: number;
  orgId?: number;
  from?: string;
  to?: string;
}): Promise<void> {
  const { data } = await http.get<Blob>("/trails/export", { params, responseType: "blob" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(data);
  a.download = "trails.csv";
  a.click();
  URL.revokeObjectURL(a.href);
}

export async function openNewMonth(year: number, month: number) {
  const { data } = await http.post<{ code: number; message: string; data: { copied: number } }>(
    "/sheets/new-month",
    { year, month },
  );
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function submitPeriod(year: number, month: number, orgId: number) {
  return postPeriod("/sheets/period/submit", year, month, orgId);
}

export interface FlowExpectation { instanceId: number; taskId: number; version: number }

export async function returnPeriod(year: number, month: number, orgId: number, comment?: string, expected?: FlowExpectation) {
  return postPeriod("/sheets/period/return", year, month, orgId, comment, expected);
}

export async function agreePeriod(year: number, month: number, orgId: number, comment?: string, expected?: FlowExpectation) {
  return postPeriod("/sheets/period/agree", year, month, orgId, comment, expected);
}

export async function lockPeriod(year: number, month: number, orgId: number, expected?: FlowExpectation) {
  return postPeriod("/sheets/period/lock", year, month, orgId, undefined, expected);
}

export async function withdrawPeriod(year: number, month: number, orgId: number, expected?: FlowExpectation, comment?: string) {
  return postPeriod("/sheets/period/withdraw", year, month, orgId, comment, expected);
}

async function postPeriod(url: string, year: number, month: number, orgId: number, comment?: string, expected?: FlowExpectation): Promise<PeriodStatus> {
  if (!url.endsWith("/submit") && !expected) throw new Error("请刷新审批详情后再办理");
  const { data } = await http.post<{ code: number; message: string; data: PeriodStatus }>(url, {
    ...expected,
    year,
    month,
    orgId,
    comment,
  });
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export interface FlowTrailItem {
  id: number;
  node: string;
  action: string;
  username?: string;
  comment?: string | null;
  createdAt?: string;
}

export type FlowKind = "MONTH" | "YEAR";

export async function fetchFlowTrail(flow: FlowKind, year: number, month = 0, orgId = 0) {
  const { data } = await http.get<{ code: number; message?: string; data: FlowTrailItem[] }>("/flows/trail", {
    params: { flow, year, month, orgId },
  });
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data;
}

export interface FlowNodeView {
  code: string;
  label: string;
  state: string;
  displayName?: string | null;
  action?: string | null;
  at?: string | null;
}

export interface FlowOpinion {
  code: string;
  label: string;
  action?: string | null;
  displayName?: string | null;
  comment?: string | null;
  at?: string | null;
}

export interface FlowBoard {
  instanceId?: number | null;
  taskId?: number | null;
  version?: number | null;
  node: string | null;
  canAct: boolean;
  canWithdraw?: boolean;
  nodes: FlowNodeView[];
  opinions: FlowOpinion[];
}

export interface FlowPerson {
  username: string;
  displayName: string;
}

export async function fetchFlowBoard(flow: FlowKind, year: number, month = 0, orgId = 0): Promise<FlowBoard> {
  const { data } = await http.get<{ code: number; message?: string; data: FlowBoard }>("/flows/view", {
    params: { flow, year, month, orgId },
  });
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data;
}

export async function fetchFlowCandidates(flow: FlowKind, year: number, month = 0, orgId = 0): Promise<FlowPerson[]> {
  const { data } = await http.get<{ code: number; message?: string; data: FlowPerson[] }>("/flows/candidates", {
    params: { flow, year, month, orgId },
  });
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data;
}

export async function transferFlow(
  flow: FlowKind,
  year: number,
  month: number,
  orgId: number,
  toUsername: string,
  comment?: string,
  expected?: FlowExpectation,
): Promise<FlowBoard> {
  if (!expected) throw new Error("请刷新审批详情后再转交");
  const { data } = await http.post<{ code: number; message?: string; data: FlowBoard }>("/flows/transfer", {
    ...expected,
    flow,
    year,
    month,
    orgId,
    toUsername,
    comment,
  });
  if (data.code !== 0) {
    throw new Error(data.message || "转交失败");
  }
  return data.data;
}

export async function fetchTrails(params: {
  roleCode?: string;
  username?: string;
  action?: string;
  year?: number;
  month?: number;
  orgId?: number;
  from?: string;
  to?: string;
}) {
  const { data } = await http.get<{ code: number; data: TrailItem[] }>("/trails", { params });
  return data.data ?? [];
}

export async function recordTrail(body: {
  action: string;
  year?: number;
  month?: number;
  orgId?: number;
  target?: string;
  detail?: string;
}): Promise<void> {
  const { data } = await http.post<{ code: number; message: string }>("/trails", body);
  if (data.code !== 0) {
    throw new Error(data.message);
  }
}

export async function fetchArchives() {
  const { data } = await http.get<{ code: number; data: ArchivePeriod[] }>("/sheets/archives");
  return data.data ?? [];
}

export async function previewArchive(year: number, month: number, file: File) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await http.post<{
    code: number;
    message: string;
    data: ArchivePreview;
  }>(`/sheets/archive-preview?year=${year}&month=${month}`, form);
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export async function importArchive(year: number, month: number, file: File) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await http.post<{
    code: number;
    message: string;
    data: ArchiveImportResult;
  }>(`/sheets/archive-import?year=${year}&month=${month}`, form);
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export type ArchiveSheetStatus = "MATCHED" | "UNMATCHED" | "SKIPPED" | "FORBIDDEN";

export interface ArchiveSheet {
  sheetName: string;
  resolvedName?: string | null;
  orgId?: number | null;
  orgName?: string | null;
  rowCount: number;
  status: ArchiveSheetStatus;
  reason?: string | null;
  overwrite?: boolean;
  imported?: boolean;
}

export interface ArchivePreview {
  year: number;
  month: number;
  matchedCount: number;
  matchedRows: number;
  sheets: ArchiveSheet[];
}

export interface ArchiveImportResult {
  year: number;
  month: number;
  importedCount: number;
  importedRows: number;
  sheets: ArchiveSheet[];
}

export interface ArchivePeriod {
  year: number;
  month: number;
  orgCount: number;
  rowCount: number;
  updatedAt?: string;
}

export interface OverviewItem {
  orgId: number;
  orgName: string;
  region: string;
  branch: string;
  exists: boolean;
  updatedAt?: string;
  rowCount: number;
  periodStatus?: string;
  periodHint?: string;
}

export interface SnapshotListItem {
  sourceNo: string;
  kind: string;
  year: number;
  month: number;
  lockedBy?: string | null;
  lockedAt?: string | null;
}

export interface SnapshotPayload {
  sourceNo?: string;
  kind?: string;
  year?: number;
  rows?: Record<string, unknown>[];
  lockedBy?: string | null;
  lockedAt?: string | null;
}

export async function fetchSnapshotList(): Promise<SnapshotListItem[]> {
  const { data } = await http.get<{ code: number; message?: string; data: SnapshotListItem[] }>("/snapshots/list");
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data ?? [];
}

export async function fetchSnapshot(year: number, month: number, kind: "SUMMARY" | "ROLLUP"): Promise<SnapshotPayload> {
  const { data } = await http.get<{ code: number; message?: string; data: SnapshotPayload }>("/snapshots", {
    params: { year, month, kind },
  });
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data;
}
