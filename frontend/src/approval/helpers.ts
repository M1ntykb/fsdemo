import type { FlowNodeView } from "../api";
import type { OrgNode } from "../types";
import type { ApprovalAction, ApprovalActionBody, ApprovalActionForm, ApprovalCandidate, ApprovalContextQuery, ApprovalFlow, ApprovalListFilters, ApprovalListQuery, ApprovalSummary, ApprovalTab, ApprovalTarget } from "./types";

export function approvalContextKey(context: ApprovalSummary | null): string {
  return context ? [context.flow, context.year, context.month, context.orgId, context.instanceId ?? "draft", context.round].join(":") : "none";
}

export function approvalActions(context: ApprovalSummary | null): ApprovalAction[] {
  return !context || context.status === "ARCHIVED" ? [] : context.availableActions;
}

export function primaryApprovalAction(context: ApprovalSummary | null): ApprovalAction | undefined {
  const order: ApprovalAction[] = ["SUBMIT", "AGREE", "COMPLETE"];
  return order.find((action) => approvalActions(context).includes(action));
}

export function approvalActionLabel(action: ApprovalAction, flow: ApprovalFlow): string {
  switch (action) {
    case "SUBMIT": return "提交申请";
    case "AGREE": return "同意";
    case "RETURN": return "退回";
    case "RETURN_TO": return "回文";
    case "TRANSFER": return "转交";
    case "WITHDRAW": return "撤回申请";
    case "UNDO": return "撤销本次审批";
    case "COMPLETE": return flow === "YEAR" ? "锁定考核年" : "初稿通过";
    default: {
      const unknown: never = action;
      return unknown;
    }
  }
}

export function approvalStatusLabel(context: Pick<ApprovalSummary, "status" | "flow">): string {
  const status = context.status;
  switch (status) {
    case "DRAFT": return "草稿";
    case "RUNNING": return "审批中";
    case "RETURNED": return "已退回";
    case "WITHDRAWN": return "已撤回";
    case "APPROVED": return context.flow === "YEAR" ? "考核年已锁定" : "初稿已通过";
    case "ARCHIVED": return "历史归档";
    default: {
      const unknown: never = status;
      return unknown;
    }
  }
}

export function approvalPeriodLabel(context: ApprovalContextQuery): string {
  return context.flow === "YEAR" ? String(context.year) + " 年" : String(context.year) + "-" + String(context.month).padStart(2, "0");
}

export function approvalBusinessRoute(context: ApprovalContextQuery & { instanceId: number | null }): string {
  const query = new URLSearchParams();
  let pathname: string;
  const flow = context.flow;
  switch (flow) {
    case "MONTH":
      pathname = "/month/workbench";
      query.set("period", String(context.year).padStart(4, "0") + "-" + String(context.month).padStart(2, "0"));
      query.set("orgId", String(context.orgId));
      query.set("kind", "DETAIL");
      break;
    case "YEAR":
      pathname = "/perf/rollup";
      query.set("year", String(context.year));
      break;
    default: {
      const unknown: never = flow;
      return unknown;
    }
  }
  if (context.instanceId !== null) query.set("approval", String(context.instanceId));
  return pathname + "?" + query.toString();
}

export function normalizeApprovalContext(context: ApprovalContextQuery): ApprovalContextQuery {
  return context.flow === "YEAR" ? { ...context, month: 0, orgId: 0 } : context;
}

export function requiresApprovalComment(action: ApprovalAction): boolean {
  switch (action) {
    case "RETURN":
    case "RETURN_TO":
    case "UNDO": return true;
    case "SUBMIT":
    case "AGREE":
    case "TRANSFER":
    case "WITHDRAW":
    case "COMPLETE": return false;
    default: {
      const unknown: never = action;
      return unknown;
    }
  }
}

export function validatedApprovalComment(comment: string): string | undefined {
  if (comment.length > 1000) throw new Error("意见最多 1000 字");
  return comment.trim() || undefined;
}

export function buildApprovalAction(
  context: ApprovalSummary,
  action: ApprovalAction,
  form: ApprovalActionForm,
  targets: ApprovalTarget[] = [],
  candidates: ApprovalCandidate[] = [],
): { instanceId: number; body: ApprovalActionBody } {
  if (action === "SUBMIT") throw new Error("请先保存业务表，再提交审批");
  if (!approvalActions(context).includes(action)) throw new Error("当前操作已不可用，请刷新审批详情");
  const { instanceId, taskId, version } = context;
  if (instanceId === null || taskId === null || version === null || !Number.isSafeInteger(instanceId) || instanceId <= 0 || !Number.isSafeInteger(taskId) || taskId <= 0 || !Number.isSafeInteger(version) || version < 0) {
    throw new Error("审批任务信息不完整，请刷新详情后重试");
  }
  const comment = validatedApprovalComment(form.comment);
  if (requiresApprovalComment(action) && !comment) throw new Error("请填写办理原因");
  const body: ApprovalActionBody = { action, taskId, version };
  if (comment) body.comment = comment;
  if (action === "RETURN_TO") {
    if (!form.targetNode || !targets.some((target) => target.code === form.targetNode)) throw new Error("请选择服务端提供的回文节点");
    body.targetNode = form.targetNode;
  }
  if (action === "TRANSFER") {
    if (!form.toUsername || !candidates.some((candidate) => candidate.username === form.toUsername)) throw new Error("请选择服务端提供的转交人");
    body.toUsername = form.toUsername;
  }
  return { instanceId, body };
}

export function approvalTimelineLabel(action: string, flow: ApprovalFlow): string {
  switch (action) {
    case "COMPLETE":
    case "LOCK": return approvalStatusLabel({ status: "APPROVED", flow });
    case "SUBMIT":
    case "AGREE":
    case "RETURN":
    case "RETURN_TO":
    case "TRANSFER":
    case "WITHDRAW":
    case "UNDO": return approvalActionLabel(action, flow);
    default: return action;
  }
}

export function formatApprovalTime(value: string | null): string {
  return value ? value.replace("T", " ").slice(0, 19) : "—";
}

export function createApprovalRequestGate(): { start: () => () => boolean; invalidate: () => void } {
  let revision = 0;
  return {
    start() {
      const current = ++revision;
      return () => current === revision;
    },
    invalidate() { revision += 1; },
  };
}

export function buildApprovalListQuery(tab: ApprovalTab, filters: ApprovalListFilters, page: number, pageSize: number): ApprovalListQuery {
  if (!Number.isSafeInteger(page) || page < 1 || !Number.isSafeInteger(pageSize) || pageSize < 1) throw new Error("分页参数无效");
  const query: ApprovalListQuery = { tab, page, pageSize };
  if (filters.flow) query.flow = filters.flow;
  if (filters.status) query.status = filters.status;
  if (filters.flow !== "YEAR" && filters.orgId !== undefined) {
    if (!Number.isSafeInteger(filters.orgId) || filters.orgId < 1) throw new Error("单位 ID 必须是正整数");
    query.orgId = filters.orgId;
  }
  if (filters.period) {
    const pattern = filters.flow === "YEAR" ? /^\d{4}$/ : /^\d{4}-(0[1-9]|1[0-2])$/;
    if (!pattern.test(filters.period) || Number(filters.period.slice(0, 4)) < 1) throw new Error("请选择有效的账期或考核年");
    query.year = Number(filters.period.slice(0, 4));
    if (filters.flow !== "YEAR") query.month = Number(filters.period.slice(5, 7));
  }
  return query;
}

export function approvalMoreActions(context: ApprovalSummary | null): Exclude<ApprovalAction, "SUBMIT">[] {
  const primary = primaryApprovalAction(context);
  return approvalActions(context).filter((action): action is Exclude<ApprovalAction, "SUBMIT"> => action !== "SUBMIT" && action !== primary);
}

export function approvalNodeLabel(flow: ApprovalFlow, code: string | null | undefined, label: string | null | undefined, completed = false): string {
  if (completed && !code && !label) return approvalStatusLabel({ status: "APPROVED", flow });
  if (code === "LOCK") return approvalActionLabel("COMPLETE", flow);
  return label || code || "—";
}

export function approvalNodeDescription(node: FlowNodeView, flow: ApprovalFlow): string {
  const parts: string[] = [];
  if (node.displayName) parts.push(node.displayName);
  if (node.code === "LOCK" && (node.action === "LOCK" || node.action === "COMPLETE" || node.state === "done")) {
    parts.push(approvalStatusLabel({ status: "APPROVED", flow }));
  } else if (node.action) {
    parts.push(approvalTimelineLabel(node.action, flow));
  } else if (node.state === "current") {
    parts.push("进行中");
  }
  if (node.at) parts.push(formatApprovalTime(node.at));
  return parts.join(" · ");
}

export function approvalOrgOptions(nodes: OrgNode[]): { id: number; name: string }[] {
  return nodes.flatMap((node) => [
    ...(node.fillable ? [{ id: node.id, name: node.name }] : []),
    ...approvalOrgOptions(node.children),
  ]);
}
