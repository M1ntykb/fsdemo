import assert from "node:assert/strict";
import { test } from "node:test";
import { approvalActions, approvalMoreActions, approvalNodeDescription, approvalNodeLabel, approvalTimelineLabel, approvalActionLabel, approvalBusinessRoute, approvalContextKey, approvalStatusLabel, buildApprovalAction, buildApprovalListQuery, createApprovalRequestGate, normalizeApprovalContext, primaryApprovalAction, approvalOrgOptions } from "./helpers.ts";

const summary = (patch = {}) => ({
  flow: "MONTH", year: 2026, month: 4, orgId: 12, orgName: "示例填报单位",
  instanceId: 81, round: 2, defVersion: 3, status: "RUNNING", businessStatus: "SUBMITTED",
  currentNode: "REVIEW", currentNodeLabel: "复核", handlerName: "示例办理人",
  initiatedBy: "sample-user", initiatorName: "示例发起人", startedAt: "2026-04-01T09:00:00", finishedAt: null,
  taskId: 91, version: 0, availableActions: ["AGREE", "RETURN", "RETURN_TO", "TRANSFER", "UNDO"], changes: [], ...patch,
});

test("办理链接明确携带月报账期、单位、表种及实例", () => {
  assert.equal(approvalBusinessRoute(summary()), "/month/workbench?period=2026-04&orgId=12&kind=DETAIL&approval=81");
  assert.equal(approvalBusinessRoute(summary({ instanceId: null })), "/month/workbench?period=2026-04&orgId=12&kind=DETAIL");
});

test("年度办理链接不携带月报范围；请求强制 month/orgId 为 0", () => {
  assert.equal(approvalBusinessRoute(summary({ flow: "YEAR" })), "/perf/rollup?year=2026&approval=81");
  assert.deepEqual(normalizeApprovalContext({ flow: "YEAR", year: 2026, month: 4, orgId: 12 }), { flow: "YEAR", year: 2026, month: 0, orgId: 0 });
});

test("仅切换业务范围、实例或轮次才改变上下文键；刷新任务版本不改变", () => {
  const key = approvalContextKey(summary());
  for (const patch of [{ orgId: 13 }, { month: 5 }, { year: 2027 }, { flow: "YEAR" }, { instanceId: 82 }, { round: 3 }]) {
    assert.notEqual(approvalContextKey(summary(patch)), key);
  }
  assert.equal(approvalContextKey(summary({ taskId: 92, version: 1, status: "APPROVED" })), key);
  assert.notEqual(approvalContextKey(null), key);
});

test("历史归档严格只读，即使返回动作也不能办理", () => {
  const archived = summary({ status: "ARCHIVED" });
  assert.equal(approvalStatusLabel(archived), "历史归档");
  assert.deepEqual(approvalActions(archived), []);
  assert.equal(primaryApprovalAction(archived), undefined);
  assert.throws(() => buildApprovalAction(archived, "AGREE", { comment: "" }));
});

test("入口只使用服务端 availableActions；提交优先交给父业务页", () => {
  assert.equal(primaryApprovalAction(summary()), "AGREE");
  assert.equal(primaryApprovalAction(summary({ availableActions: ["UNDO"] })), undefined);
  assert.equal(primaryApprovalAction(summary({ availableActions: ["SUBMIT", "WITHDRAW"] })), "SUBMIT");
  assert.deepEqual(approvalActions(null), []);
  assert.throws(() => buildApprovalAction(summary({ availableActions: [] }), "AGREE", { comment: "" }));
  assert.throws(() => buildApprovalAction(summary({ availableActions: ["SUBMIT"] }), "SUBMIT", { comment: "" }));
});

test("COMPLETE 的月报与年度文案明确区分", () => {
  assert.equal(approvalActionLabel("COMPLETE", "MONTH"), "初稿通过");
  assert.equal(approvalActionLabel("COMPLETE", "YEAR"), "锁定考核年");
  assert.equal(approvalStatusLabel(summary({ status: "APPROVED" })), "初稿已通过");
  assert.equal(approvalStatusLabel(summary({ flow: "YEAR", status: "APPROVED" })), "考核年已锁定");
});

test("动作绑定实例/任务/版本且意见仅去首尾空白，不解析 HTML", () => {
  const result = buildApprovalAction(summary(), "AGREE", { comment: "  <b>纯文本意见</b>\n第二行  " });
  assert.deepEqual(result, { instanceId: 81, body: { action: "AGREE", taskId: 91, version: 0, comment: "<b>纯文本意见</b>\n第二行" } });
  assert.equal(buildApprovalAction(summary(), "AGREE", { comment: "" }).body.comment, undefined);
  for (const patch of [{ instanceId: null }, { taskId: null }, { version: null }]) {
    assert.throws(() => buildApprovalAction(summary(patch), "AGREE", { comment: "意见" }));
  }
});

test("退回、回文、撤销审批的原因不可为空或纯空白；1000字边界", () => {
  for (const action of ["RETURN", "RETURN_TO", "UNDO"]) {
    assert.throws(() => buildApprovalAction(summary(), action, { comment: " \n " }));
  }
  assert.equal(buildApprovalAction(summary(), "AGREE", { comment: "字".repeat(1000) }).body.comment.length, 1000);
  assert.throws(() => buildApprovalAction(summary(), "AGREE", { comment: "字".repeat(1001) }));
});

test("回文节点必须属于服务端 targets，不能硬编码或输入任意节点", () => {
  const form = { comment: "示例退回原因", targetNode: "SUBMIT" };
  assert.throws(() => buildApprovalAction(summary(), "RETURN_TO", form));
  const body = buildApprovalAction(summary(), "RETURN_TO", form, [{ code: "SUBMIT", label: "提交" }]).body;
  assert.equal(body.targetNode, "SUBMIT");
  assert.throws(() => buildApprovalAction(summary(), "RETURN_TO", { ...form, targetNode: "LOCK" }, [{ code: "SUBMIT", label: "提交" }]));
});

test("转交人仅来自候选接口；隐藏的旧目标不写入其他动作", () => {
  const form = { comment: "示例转交说明", targetNode: "SUBMIT", toUsername: "sample-candidate" };
  assert.throws(() => buildApprovalAction(summary(), "TRANSFER", form));
  const body = buildApprovalAction(summary(), "TRANSFER", form, [], [{ username: "sample-candidate", displayName: "示例候选人" }]).body;
  assert.equal(body.toUsername, "sample-candidate");
  assert.equal(body.targetNode, undefined);
  const agreed = buildApprovalAction(summary(), "AGREE", form).body;
  assert.equal(agreed.toUsername, undefined);
  assert.equal(agreed.targetNode, undefined);
});

test("晚到的同类请求以及已关闭会话不能再写入新上下文", async () => {
  const gate = createApprovalRequestGate();
  const oldRequest = gate.start();
  const nextRequest = gate.start();
  await Promise.resolve();
  assert.equal(oldRequest(), false);
  assert.equal(nextRequest(), true);
  gate.invalidate();
  assert.equal(nextRequest(), false);
  const reopenedRequest = gate.start();
  assert.equal(oldRequest(), false);
  assert.equal(reopenedRequest(), true);
});

test("列表筛选按合同发分页和账期，年度不得混入单位/月；可筛历史归档", () => {
  assert.deepEqual(buildApprovalListQuery("todo", { flow: "MONTH", orgId: 12, period: "2026-04", status: "RUNNING" }, 2, 20), { tab: "todo", flow: "MONTH", orgId: 12, year: 2026, month: 4, status: "RUNNING", page: 2, pageSize: 20 });
  assert.deepEqual(buildApprovalListQuery("done", { flow: "YEAR", orgId: 12, period: "2026", status: "ARCHIVED" }, 1, 10), { tab: "done", flow: "YEAR", year: 2026, status: "ARCHIVED", page: 1, pageSize: 10 });
  assert.deepEqual(buildApprovalListQuery("mine", {}, 1, 20), { tab: "mine", page: 1, pageSize: 20 });
  for (const filters of [{ period: "2026-00" }, { period: "2026-13" }, { period: "not-a-period" }, { orgId: -1 }, { orgId: 1.5 }]) assert.throws(() => buildApprovalListQuery("todo", filters, 1, 20));
});

test("更多菜单只来自当前可用非提交动作，排除主按钮；空上下文和归档无菜单", () => {
  assert.deepEqual(approvalMoreActions(summary()), ["RETURN", "RETURN_TO", "TRANSFER", "UNDO"]);
  assert.deepEqual(approvalMoreActions(summary({ availableActions: ["SUBMIT", "WITHDRAW", "TRANSFER"] })), ["WITHDRAW", "TRANSFER"]);
  assert.deepEqual(approvalMoreActions(summary({ availableActions: ["COMPLETE", "RETURN"] })), ["RETURN"]);
  assert.deepEqual(approvalMoreActions(summary({ availableActions: ["UNDO"] })), ["UNDO"]);
  assert.deepEqual(approvalMoreActions(summary({ status: "ARCHIVED" })), []);
  assert.deepEqual(approvalMoreActions(null), []);
});

test("申请、撤回、撤销入口与历程采用统一动作名称", () => {
  for (const [action, label] of [["SUBMIT", "提交申请"], ["WITHDRAW", "撤回申请"], ["UNDO", "撤销本次审批"]]) {
    assert.equal(approvalActionLabel(action, "MONTH"), label);
    assert.equal(approvalTimelineLabel(action, "MONTH"), label);
    assert.equal(approvalActionLabel(action, "YEAR"), label);
  }
});

test("COMPLETE 和旧 LOCK 的事件/节点说明区分初稿通过与考核年锁定", () => {
  for (const [flow, doneLabel, nodeLabel] of [["MONTH", "初稿已通过", "初稿通过"], ["YEAR", "考核年已锁定", "锁定考核年"]]) {
    assert.equal(approvalNodeLabel(flow, "LOCK", "主任锁定"), nodeLabel);
    assert.equal(approvalNodeLabel(flow, null, null, true), doneLabel);
    for (const action of ["COMPLETE", "LOCK"]) {
      assert.equal(approvalTimelineLabel(action, flow), doneLabel);
      assert.equal(approvalNodeDescription({ code: "LOCK", label: "主任锁定", state: "done", action, displayName: "示例办理人" }, flow), "示例办理人 · " + doneLabel);
    }
  }
  assert.equal(approvalNodeLabel("MONTH", "REVIEW", "会计审核"), "会计审核");
  assert.equal(approvalTimelineLabel("LEGACY_NOTE", "MONTH"), "LEGACY_NOTE");
});

test("退回/回文/转交/撤回/撤销独占权限时只进入更多；主按钮只选提交/同意/终审", () => {
  for (const action of ["RETURN", "RETURN_TO", "TRANSFER", "WITHDRAW", "UNDO"]) {
    const context = summary({ availableActions: [action] });
    assert.equal(primaryApprovalAction(context), undefined);
    assert.deepEqual(approvalMoreActions(context), [action]);
  }
  for (const action of ["SUBMIT", "AGREE", "COMPLETE"]) assert.equal(primaryApprovalAction(summary({ availableActions: [action] })), action);
});

test("单位选项仅展开权限树里可填报单位，保留名称和子级顺序", () => {
  const org = (id, name, fillable, children = []) => ({ id, name, fillable, children, nodeType: "LEAF", region: "", branch: "" });
  const tree = [org(1, "示例分组", false, [org(2, "示例填报单位甲", true), org(3, "示例中间组", false, [org(4, "示例填报单位乙", true)])]), org(5, "示例填报单位丙", true)];
  assert.deepEqual(approvalOrgOptions(tree), [{ id: 2, name: "示例填报单位甲" }, { id: 4, name: "示例填报单位乙" }, { id: 5, name: "示例填报单位丙" }]);
  assert.equal(tree[0].children.length, 2);
  assert.deepEqual(approvalOrgOptions([]), []);
});
