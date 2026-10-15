import { http } from "./http";
import type { PeriodStatus, SheetRow } from "./types";
import type { GridColumn } from "./sheetColumns";

export interface FormMetaField {
  key: string;
  label: string;
  input: string;
}

export interface FormColumn {
  key: string;
  label: string;
  group: string;
  input: "text" | "number" | "date";
  editable: boolean;
  formula?: string | null;
  options?: string[];
  width: number;
  excelIndex: number;
}

export interface FormSchema {
  title: string;
  unit: string;
  meta: FormMetaField[];
  columns: FormColumn[];
}

export interface FormPreviewSheet {
  sheetName: string;
  skipReason?: string | null;
  selected?: boolean;
  title?: string;
  unit?: string;
  meta?: FormMetaField[];
  columns?: FormColumn[];
  rowCount?: number;
}

export interface FormTemplate {
  id: number;
  name: string;
  sourceSheet?: string;
  bizCode?: string | null;
  schema: FormSchema;
  createdBy?: string;
  createdAt?: string;
}

export interface FormSheetView {
  id: number;
  templateId: number;
  templateName: string;
  year: number;
  month: number;
  orgId: number;
  schema: FormSchema;
  rows: SheetRow[];
  meta: Record<string, unknown>;
  updatedBy?: string;
  updatedAt?: string;
  periodStatus?: PeriodStatus;
}

function unwrap<T>(data: { code: number; message?: string; data: T }): T {
  if (data.code !== 0) {
    throw new Error(data.message || "请求失败");
  }
  return data.data;
}

export async function previewFormTemplate(file: File) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await http.post<{
    code: number;
    message: string;
    data: { sheets: FormPreviewSheet[]; usableCount: number };
  }>("/forms/templates/preview", form);
  return unwrap(data);
}

export async function fetchFormTemplates() {
  const { data } = await http.get<{ code: number; message: string; data: FormTemplate[] }>("/forms/templates");
  return unwrap(data) ?? [];
}

export async function fetchTemplateByCode(code: string) {
  const { data } = await http.get<{ code: number; message: string; data: FormTemplate }>(
    `/forms/templates/by-code/${encodeURIComponent(code)}`,
  );
  return unwrap(data);
}

export async function pullCleanupProjects(body: {
  bizCode: string;
  year: number;
  month: number;
  orgId: number;
}) {
  const { data } = await http.post<{ code: number; message: string; data: FormSheetView }>(
    "/forms/sheets/pull-projects",
    body,
  );
  return unwrap(data);
}

export async function createFormTemplate(body: { name: string; sourceSheet: string; schema: FormSchema }) {
  const { data } = await http.post<{ code: number; message: string; data: FormTemplate }>("/forms/templates", body);
  return unwrap(data);
}

export async function updateFormTemplate(id: number, body: { name?: string; schema?: FormSchema }) {
  const { data } = await http.put<{ code: number; message: string; data: FormTemplate }>(`/forms/templates/${id}`, body);
  return unwrap(data);
}

export async function deleteFormTemplate(id: number) {
  const { data } = await http.delete<{ code: number; message: string }>(`/forms/templates/${id}`);
  if (data.code !== 0) {
    throw new Error(data.message || "删除失败");
  }
}

export async function fetchFormSheet(templateId: number, year: number, month: number, orgId: number) {
  const { data } = await http.get<{ code: number; message: string; data: FormSheetView }>("/forms/sheets", {
    params: { templateId, year, month, orgId },
  });
  return unwrap(data);
}

export async function saveFormSheet(body: {
  templateId: number;
  year: number;
  month: number;
  orgId: number;
  rows: SheetRow[];
  meta?: Record<string, unknown>;
}) {
  const { data } = await http.post<{ code: number; message: string; data: FormSheetView }>("/forms/sheets", body);
  return unwrap(data);
}

export async function calculateFormSheet(body: {
  templateId: number;
  year: number;
  month: number;
  orgId: number;
  rows: SheetRow[];
  meta?: Record<string, unknown>;
}) {
  const { data } = await http.post<{ code: number; message: string; data: FormSheetView }>(
    "/forms/sheets/calculate",
    body,
  );
  return unwrap(data);
}

export async function importFormXlsx(
  templateId: number,
  year: number,
  month: number,
  orgId: number,
  file: File,
) {
  const form = new FormData();
  form.append("file", file);
  const { data } = await http.post<{ code: number; message: string; data: FormSheetView }>(
    `/forms/sheets/import-xlsx?templateId=${templateId}&year=${year}&month=${month}&orgId=${orgId}`,
    form,
  );
  return unwrap(data);
}

export async function exportFormXlsx(templateId: number, year: number, month: number, orgId: number): Promise<void> {
  const { data } = await http.get<Blob>("/forms/sheets/export", {
    params: { templateId, year, month, orgId },
    responseType: "blob",
  });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(data);
  a.download = "dynamic-form.xlsx";
  a.click();
  URL.revokeObjectURL(a.href);
}


export async function openFormNewMonth(templateId: number, year: number, month: number, orgId: number) {
  const { data } = await http.post<{ code: number; message: string; data: FormSheetView }>(
    "/forms/sheets/new-month",
    { templateId, year, month, orgId },
  );
  return unwrap(data);
}

export type FormPeriodItem = {
  id: number;
  year: number;
  month: number;
  updatedAt?: string;
  updatedBy?: string;
};

export async function fetchFormPeriods(templateId: number, orgId: number) {
  const { data } = await http.get<{ code: number; message: string; data: FormPeriodItem[] }>(
    "/forms/sheets/periods",
    { params: { templateId, orgId } },
  );
  return unwrap(data);
}

export function schemaToGridColumns(schema: FormSchema): GridColumn[] {
  return (schema.columns ?? []).map((col) => ({
    key: col.key,
    label: col.label,
    width: col.width || 120,
    editable: col.editable && !col.formula,
    formula: Boolean(col.formula),
    input: col.input === "number" || col.input === "date" ? col.input : "text",
    group: col.group || "基础",
    options: col.options,
  }));
}
