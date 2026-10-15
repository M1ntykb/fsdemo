import type { FlowKind, FlowNodeView } from "../api";
import type { SheetChange } from "../types";

export type ApprovalFlow = FlowKind;
export type ApprovalTab = "todo" | "done" | "mine";
export type ApprovalAction = "SUBMIT" | "AGREE" | "RETURN" | "RETURN_TO" | "TRANSFER" | "WITHDRAW" | "UNDO" | "COMPLETE";
export type ApprovalStatus = "DRAFT" | "RUNNING" | "RETURNED" | "WITHDRAWN" | "APPROVED" | "ARCHIVED";

export interface ApprovalSummary {
  flow: ApprovalFlow;
  year: number;
  month: number;
  orgId: number;
  orgName: string;
  instanceId: number | null;
  round: number;
  defVersion: number;
  status: ApprovalStatus;
  businessStatus: string;
  currentNode: string | null;
  currentNodeLabel: string | null;
  handlerName: string | null;
  initiatedBy: string | null;
  initiatorName: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  taskId: number | null;
  version: number | null;
  availableActions: ApprovalAction[];
  changes: SheetChange[];
}

export interface ApprovalTimelineItem {
  id: number;
  action: string;
  nodeCode: string;
  nodeLabel: string;
  targetNodeCode: string | null;
  targetNodeLabel: string | null;
  displayName: string | null;
  roleName: string | null;
  targetDisplayName: string | null;
  comment: string | null;
  createdAt: string;
  taskId: number | null;
  undone: boolean;
}

export interface ApprovalDetail {
  context: ApprovalSummary;
  nodes: FlowNodeView[];
  timeline: ApprovalTimelineItem[];
}

export interface ApprovalTarget {
  code: string;
  label: string;
}

export interface ApprovalCandidate {
  username: string;
  displayName: string;
}

export interface ApprovalListQuery {
  tab: ApprovalTab;
  flow?: ApprovalFlow;
  orgId?: number;
  year?: number;
  month?: number;
  status?: ApprovalStatus;
  page: number;
  pageSize: number;
}

export interface ApprovalPage {
  rows: ApprovalSummary[];
  total: number;
  page: number;
  pageSize: number;
}

export type ApprovalContextQuery = Pick<ApprovalSummary, "flow" | "year" | "month" | "orgId">;
export type ApprovalSubmitBody = ApprovalContextQuery & { comment?: string };

export interface ApprovalActionBody {
  action: Exclude<ApprovalAction, "SUBMIT">;
  taskId: number;
  version: number;
  comment?: string;
  targetNode?: string;
  toUsername?: string;
}

export interface ApprovalActionForm {
  comment: string;
  targetNode?: string;
  toUsername?: string;
}

export interface ApprovalListFilters {
  flow?: ApprovalFlow;
  orgId?: number;
  period?: string | null;
  status?: ApprovalStatus;
}
