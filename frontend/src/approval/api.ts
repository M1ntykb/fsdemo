import type { AxiosResponse } from "axios";
import { http } from "../http";
import { normalizeApprovalContext, validatedApprovalComment } from "./helpers";
import type { ApprovalActionBody, ApprovalCandidate, ApprovalContextQuery, ApprovalDetail, ApprovalListQuery, ApprovalPage, ApprovalSubmitBody, ApprovalSummary, ApprovalTarget } from "./types";

interface ApiEnvelope<T> {
  code: number;
  message: string;
  data: T;
}

export class ApprovalApiError extends Error {
  readonly code: number;

  constructor(message: string, code: number) {
    super(message);
    this.name = "ApprovalApiError";
    this.code = code;
  }
}

async function read<T>(request: Promise<AxiosResponse<ApiEnvelope<T>>>): Promise<T> {
  const { data, status } = await request;
  if (status === 409 || data.code !== 0) {
    const code = status === 409 ? 409 : data.code;
    throw new ApprovalApiError(data.message || (code === 409 ? "审批任务已变化，请刷新后重试" : "审批请求失败"), code);
  }
  return data.data;
}

export function fetchApprovalContext(params: ApprovalContextQuery, signal?: AbortSignal): Promise<ApprovalSummary> {
  return read<ApprovalSummary>(http.get("/approvals/context", { params: normalizeApprovalContext(params), signal }));
}

export function fetchApprovals(params: ApprovalListQuery, signal?: AbortSignal): Promise<ApprovalPage> {
  return read<ApprovalPage>(http.get("/approvals", { params, signal }));
}

export function fetchApprovalDetail(instanceId: number, signal?: AbortSignal): Promise<ApprovalDetail> {
  return read<ApprovalDetail>(http.get("/approvals/" + instanceId, { signal }));
}

export function fetchApprovalTargets(instanceId: number, signal?: AbortSignal): Promise<ApprovalTarget[]> {
  return read<ApprovalTarget[]>(http.get("/approvals/" + instanceId + "/targets", { signal }));
}

export function fetchApprovalCandidates(instanceId: number, signal?: AbortSignal): Promise<ApprovalCandidate[]> {
  return read<ApprovalCandidate[]>(http.get("/approvals/" + instanceId + "/candidates", { signal }));
}

export function submitApproval(body: ApprovalSubmitBody): Promise<ApprovalSummary> {
  return read<ApprovalSummary>(http.post("/approvals/submit", { ...normalizeApprovalContext(body), comment: validatedApprovalComment(body.comment ?? "") }));
}

export function performApprovalAction(instanceId: number, body: ApprovalActionBody): Promise<ApprovalSummary> {
  // 409 单独交给审批 UI；其余 HTTP 错误继续沿用共享拦截器（包括登录失效）。
  return read<ApprovalSummary>(http.post("/approvals/" + instanceId + "/actions", body, {
    validateStatus: (status) => (status >= 200 && status < 300) || status === 409,
  }));
}
