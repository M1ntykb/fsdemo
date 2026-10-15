import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { test } from "node:test";
import { effectScope, nextTick, reactive, ref } from "vue";
import { http } from "../http.ts";

// 仅代替通知组件的 DOM 副作用；请求和状态管理均运行真实代码。
registerHooks({
  resolve(specifier, context, nextResolve) {
    if (specifier === "element-plus" && context.parentURL?.endsWith("/useApprovalDrawer.ts")) {
      return { url: "data:text/javascript,export const ElMessage = { error() {}, warning() {}, success() {} };", shortCircuit: true };
    }
    try { return nextResolve(specifier, context); }
    catch (error) {
      if (specifier.startsWith(".") && context.parentURL?.includes("/frontend/src/")) {
        return nextResolve(new URL(specifier + ".ts", context.parentURL).href, context);
      }
      throw error;
    }
  },
});
const { useApprovalDrawer } = await import("./useApprovalDrawer.ts");

globalThis.sessionStorage = { getItem: () => null, clear() {} };
const summary = (patch = {}) => ({
  flow: "MONTH", year: 2026, month: 4, orgId: 12, orgName: "示例填报单位", instanceId: 81,
  round: 2, defVersion: 3, status: "RUNNING", businessStatus: "SUBMITTED", currentNode: "REVIEW", currentNodeLabel: "复核",
  handlerName: "示例办理人", initiatedBy: "sample-user", initiatorName: "示例发起人", startedAt: "2026-04-01T09:00:00", finishedAt: null,
  taskId: 91, version: 0, availableActions: ["AGREE", "RETURN", "RETURN_TO", "TRANSFER", "UNDO"], changes: [], ...patch,
});
const event = (id) => ({ id, action: "AGREE", nodeCode: "REVIEW", nodeLabel: "复核", targetNodeCode: null, targetNodeLabel: null, displayName: "示例办理人", roleName: "复核", targetDisplayName: null, comment: "示例意见", createdAt: "2026-04-01T09:00:00", taskId: id, undone: false });
const detail = (context = summary()) => ({ context, nodes: [], timeline: [event(1), event(2)] });
const settle = async () => { await nextTick(); await new Promise((resolve) => setImmediate(resolve)); await nextTick(); };
const deferred = () => { let resolve; const promise = new Promise((done) => { resolve = done; }); return { promise, resolve }; };
function mount(context = summary()) {
  const props = reactive({ context, disabled: false, initialAction: undefined });
  const visible = ref(false);
  const scope = effectScope();
  let done = 0;
  const state = scope.run(() => useApprovalDrawer(props, visible, () => { done += 1; }));
  return { props, visible, state, done: () => done, stop: () => scope.stop() };
}
function transport(resolveData) {
  const requests = [];
  http.defaults.adapter = async (config) => {
    const body = typeof config.data === "string" ? JSON.parse(config.data) : config.data;
    requests.push({ url: config.url, method: config.method, body });
    const result = await resolveData(config, body);
    return { status: result?.status ?? 200, statusText: "", config, headers: {}, data: { code: result?.code ?? 0, message: result?.message ?? "", data: result?.data ?? result } };
  };
  return requests;
}

test("详情仅打开时加载，候选与回文目标不预取；重复节点事件全量保留", async () => {
  const calls = transport(() => detail());
  const view = mount();
  await settle();
  assert.equal(calls.length, 0);
  view.visible.value = true;
  await settle();
  assert.deepEqual(calls.map((call) => call.url), ["/approvals/81"]);
  assert.equal(view.state.detail.value.timeline.length, 2);
  view.state.activeTab.value = "timeline";
  await settle();
  assert.equal(calls.length, 1);
  view.stop();
});

test("打开时按办理权选择默认页签，只读及仅可提交用户进入意见记录", async () => {
  for (const actions of [[], ["SUBMIT"], ["AGREE"]]) {
    const context = summary({ availableActions: actions });
    transport(() => detail(context));
    const view = mount(context);
    view.visible.value = true;
    await settle();
    assert.equal(view.state.activeTab.value, actions.includes("AGREE") ? "handle" : "timeline");
    view.stop();
  }
});

test("只在办理页签选择相关动作时加载候选/targets；历史归档无操作", async () => {
  const calls = transport((config) => config.url.endsWith("/candidates") ? [{ username: "sample-candidate", displayName: "示例候选人" }] : config.url.endsWith("/targets") ? [{ code: "SUBMIT", label: "提交" }] : detail());
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.activeTab.value = "timeline";
  view.state.selectedAction.value = "TRANSFER";
  await settle();
  assert.equal(calls.length, 1);
  view.state.activeTab.value = "handle";
  await settle();
  assert.equal(calls.at(-1).url, "/approvals/81/candidates");
  view.state.selectedAction.value = "RETURN_TO";
  await settle();
  assert.equal(calls.at(-1).url, "/approvals/81/targets");
  view.stop();
  transport(() => detail(summary({ status: "ARCHIVED" })));
  const archived = mount(summary({ status: "ARCHIVED" }));
  archived.visible.value = true;
  await settle();
  assert.deepEqual(archived.state.actions.value, []);
  archived.stop();
});

test("换上下文自动关闭并清空表单；旧候选晚到不能写入重开的新单", async () => {
  const slow = deferred();
  transport((config) => config.url.endsWith("/candidates") ? slow.promise : detail(summary({ instanceId: Number(config.url.split("/").at(-1)) })));
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.selectedAction.value = "TRANSFER";
  view.state.form.comment = "示例未提交意见";
  await settle();
  view.props.context = summary({ instanceId: 82 });
  await settle();
  assert.equal(view.visible.value, false);
  assert.equal(view.state.form.comment, "");
  view.visible.value = true;
  await settle();
  slow.resolve([{ username: "old-candidate", displayName: "示例旧候选人" }]);
  await settle();
  assert.equal(view.state.detail.value.context.instanceId, 82);
  assert.deepEqual(view.state.candidates.value, []);
  view.stop();
});

test("409 后保留意见并刷新任务版本；提交 loading 拦截重复点击", async () => {
  const slow = deferred();
  let getCount = 0;
  const calls = transport((config) => config.method === "post" ? slow.promise : detail(summary({ version: getCount++ })));
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例需保留意见";
  const first = view.state.executeAction();
  const duplicate = view.state.executeAction();
  await settle();
  assert.equal(calls.filter((call) => call.method === "post").length, 1);
  assert.deepEqual(calls.find((call) => call.method === "post").body, { action: "AGREE", taskId: 91, version: 0, comment: "示例需保留意见" });
  slow.resolve({ status: 409, code: 409, message: "审批任务已变化", data: null });
  await Promise.all([first, duplicate]);
  await settle();
  assert.equal(view.state.form.comment, "示例需保留意见");
  assert.equal(view.state.detail.value.context.version, 1);
  assert.equal(view.done(), 0);
  view.stop();
});

test("切换单据后旧动作晚到不清空新意见，也不触发新业务页 done", async () => {
  const slow = deferred();
  transport((config) => config.method === "post" ? slow.promise : detail(summary({ instanceId: Number(config.url.split("/").at(-1)) })));
  const view = mount();
  view.visible.value = true;
  await settle();
  const pending = view.state.executeAction();
  await settle();
  view.props.context = summary({ instanceId: 82 });
  await settle();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例新单意见";
  slow.resolve(summary({ status: "APPROVED", availableActions: [] }));
  await pending;
  assert.equal(view.state.form.comment, "示例新单意见");
  assert.equal(view.state.detail.value.context.instanceId, 82);
  assert.equal(view.done(), 0);
  view.stop();
});


test("外部关闭保留同单草稿；重新打开恢复动作与目标并重新验证 targets", async () => {
  const calls = transport((config) => config.url.endsWith("/targets") ? [{ code: "SUBMIT", label: "提交申请" }] : detail());
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.selectedAction.value = "RETURN_TO";
  await settle();
  view.state.form.comment = "示例需保留的回文意见";
  view.state.form.targetNode = "SUBMIT";
  view.visible.value = false;
  await settle();
  assert.equal(view.state.form.comment, "");
  view.visible.value = true;
  await settle();
  assert.equal(view.state.form.comment, "示例需保留的回文意见");
  assert.equal(view.state.selectedAction.value, "RETURN_TO");
  assert.equal(view.state.form.targetNode, "SUBMIT");
  assert.equal(calls.filter((call) => call.url.endsWith("/targets")).length, 2);
  view.stop();
});

test("草稿按业务范围/实例/轮次隔离，版本刷新不丢；返回原申请才恢复", async () => {
  let responseContext = summary();
  transport(() => detail(responseContext));
  const view = mount();
  const openAt = async (context) => { responseContext = context; view.props.context = context; await settle(); view.visible.value = true; await settle(); };
  await openAt(summary());
  view.state.form.comment = "示例原申请意见";
  for (const patch of [{ orgId: 13 }, { month: 5 }, { instanceId: 82 }, { round: 3 }]) {
    await openAt(summary(patch));
    assert.equal(view.state.form.comment, "");
  }
  await openAt(summary({ taskId: 92, version: 1 }));
  assert.equal(view.state.form.comment, "示例原申请意见");
  view.stop();
});

test("用户关闭 await 确认，取消保持意见，确认丢弃后不恢复", async () => {
  transport(() => detail());
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例取消确认意见";
  assert.equal(typeof view.state.requestClose, "function");
  const confirmation = deferred();
  const pendingClose = view.state.requestClose(() => confirmation.promise);
  await settle();
  assert.equal(view.visible.value, true);
  assert.equal(view.state.form.comment, "示例取消确认意见");
  confirmation.resolve(false);
  assert.equal(await pendingClose, false);
  assert.equal(view.visible.value, true);
  assert.equal(await view.state.requestClose(async () => true), true);
  assert.equal(view.visible.value, false);
  view.visible.value = true;
  await settle();
  assert.equal(view.state.form.comment, "");
  view.stop();
});

test("路由离开/更新连隐藏草稿一起确认，取消阻止，确认后释放所有组件内草稿", async () => {
  let responseContext = summary();
  transport(() => detail(responseContext));
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例隐藏原单意见";
  view.visible.value = false;
  responseContext = summary({ instanceId: 82 });
  view.props.context = responseContext;
  await settle();
  assert.equal(typeof view.state.requestClose, "function");
  let asked = 0;
  assert.equal(await view.state.requestClose(async () => { asked += 1; return false; }, true), false);
  assert.equal(asked, 1);
  assert.equal(await view.state.requestClose(async () => true, true), true);
  responseContext = summary();
  view.props.context = responseContext;
  await settle();
  view.visible.value = true;
  await settle();
  assert.equal(view.state.form.comment, "");
  view.stop();
});

test("旧关闭确认晚到不能关闭新申请或丢弃原草稿，其他组件不共享草稿", async () => {
  let responseContext = summary();
  transport(() => detail(responseContext));
  const view = mount();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例旧确认意见";
  assert.equal(typeof view.state.requestClose, "function");
  const confirmation = deferred();
  const pendingClose = view.state.requestClose(() => confirmation.promise);
  responseContext = summary({ instanceId: 82 });
  view.props.context = responseContext;
  await settle();
  view.visible.value = true;
  await settle();
  view.state.form.comment = "示例新单意见";
  confirmation.resolve(true);
  assert.equal(await pendingClose, false);
  assert.equal(view.visible.value, true);
  assert.equal(view.state.form.comment, "示例新单意见");
  responseContext = summary();
  const independent = mount();
  independent.visible.value = true;
  await settle();
  assert.equal(independent.state.form.comment, "");
  independent.stop();
  view.stop();
});
