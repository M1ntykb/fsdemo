import { computed, onScopeDispose, reactive, ref, watch, type Ref } from "vue";
import { ElMessage } from "element-plus";
import { ApprovalApiError, fetchApprovalCandidates, fetchApprovalDetail, fetchApprovalTargets, performApprovalAction } from "./api";
import { approvalActions, approvalContextKey, buildApprovalAction, createApprovalRequestGate, primaryApprovalAction } from "./helpers";
import type { ApprovalAction, ApprovalCandidate, ApprovalDetail, ApprovalSummary, ApprovalTarget } from "./types";

export function useApprovalDrawer(
  props: Readonly<{ context: ApprovalSummary | null; initialAction?: ApprovalAction; disabled?: boolean }>,
  visible: Ref<boolean>,
  onDone: () => void,
) {
  const detail = ref<ApprovalDetail | null>(null);
  const detailLoading = ref(false);
  const detailReady = ref(false);
  const detailError = ref("");
  const sending = ref(false);
  const activeTab = ref("handle");
  const selectedAction = ref<Exclude<ApprovalAction, "SUBMIT">>();
  const form = reactive({ comment: "", targetNode: "", toUsername: "" });
  const formError = ref("");
  const candidates = ref<ApprovalCandidate[]>([]);
  const targets = ref<ApprovalTarget[]>([]);
  const optionsLoading = ref(false);
  const optionsReady = ref(false);
  const optionsError = ref("");
  const context = computed(() => detail.value?.context ?? props.context);
  const actions = computed(() => approvalActions(context.value).filter((action) => action !== "SUBMIT"));
  const dirty = computed(() => form.comment.length > 0 || !!form.targetNode || !!form.toUsername);
  const canExecute = computed(() => detailReady.value && !detailLoading.value && !sending.value && !props.disabled && !!selectedAction.value && actions.value.includes(selectedAction.value) && (selectedAction.value !== "TRANSFER" && selectedAction.value !== "RETURN_TO" || optionsReady.value));
  const sessionGate = createApprovalRequestGate();
  const detailGate = createApprovalRequestGate();
  const optionsGate = createApprovalRequestGate();
  let belongsToSession = () => false;
  let detailAbort: AbortController | undefined;
  let optionsAbort: AbortController | undefined;
  let optionsKey = "";
  // 仅在当前组件存活期间保留，键含业务范围、实例和轮次；不写浏览器存储。
  type Draft = typeof form & { action?: Exclude<ApprovalAction, "SUBMIT"> };
  const drafts = new Map<string, Draft>();
  let activeDraftKey: string | null = null;
  let pendingDraft: Draft | undefined;
  let stateRevision = 0;

  function clearOptions(): void {
    optionsAbort?.abort();
    optionsGate.invalidate();
    optionsKey = "";
    candidates.value = [];
    targets.value = [];
    optionsLoading.value = false;
    optionsReady.value = false;
    optionsError.value = "";
  }

  function rememberDraft(): void {
    if (!activeDraftKey) return;
    if (dirty.value) drafts.set(activeDraftKey, { ...form, action: selectedAction.value ?? pendingDraft?.action });
    else drafts.delete(activeDraftKey);
  }

  function reset(): void {
    rememberDraft();
    stateRevision += 1;
    activeDraftKey = null;
    pendingDraft = undefined;
    sessionGate.invalidate();
    detailGate.invalidate();
    detailAbort?.abort();
    clearOptions();
    detail.value = null;
    detailLoading.value = false;
    detailReady.value = false;
    detailError.value = "";
    sending.value = false;
    activeTab.value = "handle";
    selectedAction.value = undefined;
    form.comment = "";
    form.targetNode = "";
    form.toUsername = "";
    formError.value = "";
  }

  async function refreshDetail(resetAction = false): Promise<void> {
    const source = props.context;
    if (!visible.value || !source) return;
    const session = belongsToSession;
    const currentRequest = detailGate.start();
    const current = () => session() && currentRequest() && visible.value;
    detailAbort?.abort();
    detailAbort = new AbortController();
    clearOptions();
    detailLoading.value = true;
    detailReady.value = false;
    detailError.value = "";
    try {
      const next = source.instanceId === null ? { context: source, nodes: [], timeline: [] } : await fetchApprovalDetail(source.instanceId, detailAbort.signal);
      if (!current()) return;
      if (approvalContextKey(next.context) !== approvalContextKey(source)) throw new Error("审批详情与当前业务不匹配，请重新打开");
      detail.value = next;
      detailReady.value = true;
      if (resetAction) activeTab.value = actions.value.length ? "handle" : "timeline";
      if (resetAction || pendingDraft) {
        const restored = pendingDraft;
        const preferred = props.initialAction ?? restored?.action ?? primaryApprovalAction(next.context);
        selectedAction.value = preferred && preferred !== "SUBMIT" && actions.value.includes(preferred) ? preferred : actions.value[0];
        if (restored && selectedAction.value === restored.action) {
          form.targetNode = restored.targetNode;
          form.toUsername = restored.toUsername;
        }
        pendingDraft = undefined;
      } else if (selectedAction.value && !actions.value.includes(selectedAction.value)) {
        selectedAction.value = undefined;
        formError.value ||= "原操作已不可办理，意见已保留，请核对当前任务";
      }
      void loadOptions();
    } catch (error) {
      if (current()) detailError.value = error instanceof Error ? error.message : "审批详情加载失败";
    } finally {
      if (current()) detailLoading.value = false;
    }
  }

  async function loadOptions(force = false): Promise<void> {
    const action = selectedAction.value;
    const instance = context.value;
    if (!visible.value || !detailReady.value || activeTab.value !== "handle" || !instance || instance.instanceId === null || !action || !actions.value.includes(action) || action !== "TRANSFER" && action !== "RETURN_TO") return;
    const key = [instance.instanceId, instance.taskId, instance.version, action].join(":");
    if (!force && key === optionsKey && (optionsLoading.value || optionsReady.value)) return;
    clearOptions();
    optionsKey = key;
    const session = belongsToSession;
    const request = optionsGate.start();
    const current = () => session() && request() && visible.value;
    optionsAbort = new AbortController();
    optionsLoading.value = true;
    try {
      if (action === "TRANSFER") {
        const people = await fetchApprovalCandidates(instance.instanceId, optionsAbort.signal);
        if (!current()) return;
        candidates.value = people;
        if (form.toUsername && !people.some((person) => person.username === form.toUsername)) form.toUsername = "";
      } else {
        const nodes = await fetchApprovalTargets(instance.instanceId, optionsAbort.signal);
        if (!current()) return;
        targets.value = nodes;
        if (form.targetNode && !nodes.some((node) => node.code === form.targetNode)) form.targetNode = "";
      }
      optionsReady.value = true;
    } catch (error) {
      if (current()) optionsError.value = error instanceof Error ? error.message : "办理选项加载失败";
    } finally {
      if (current()) optionsLoading.value = false;
    }
  }

  async function executeAction(): Promise<void> {
    const instance = context.value;
    const action = selectedAction.value;
    if (!canExecute.value || !instance || !action) return;
    let request: ReturnType<typeof buildApprovalAction>;
    try {
      request = buildApprovalAction(instance, action, form, targets.value, candidates.value);
    } catch (error) {
      formError.value = error instanceof Error ? error.message : "请检查办理信息";
      return;
    }
    const session = belongsToSession;
    const current = () => session() && visible.value;
    sending.value = true;
    formError.value = "";
    try {
      const next = await performApprovalAction(request.instanceId, request.body);
      if (!current()) return;
      if (detail.value) detail.value = { ...detail.value, context: next };
      form.comment = "";
      form.targetNode = "";
      form.toUsername = "";
      if (activeDraftKey) drafts.delete(activeDraftKey);
      ElMessage.success("审批办理完成");
      onDone();
      await refreshDetail(true);
    } catch (error) {
      if (!current()) return;
      formError.value = error instanceof ApprovalApiError && error.code === 409 ? "审批任务已变化，意见已保留；请核对刷新后的详情再办理" : error instanceof Error ? error.message : "办理失败，意见已保留";
      ElMessage.error(formError.value);
      await refreshDetail(false);
    } finally {
      if (current()) sending.value = false;
    }
  }

  async function requestClose(confirm: () => Promise<boolean>, leaving = false): Promise<boolean> {
    if (sending.value) return false;
    const revision = stateRevision;
    if ((dirty.value || leaving && drafts.size > 0) && !await confirm()) return false;
    if (revision !== stateRevision || sending.value) return false;
    if (leaving) drafts.clear();
    else if (activeDraftKey) drafts.delete(activeDraftKey);
    pendingDraft = undefined;
    form.comment = "";
    form.targetNode = "";
    form.toUsername = "";
    visible.value = false;
    return true;
  }

  watch(() => approvalContextKey(props.context), () => {
    if (visible.value) visible.value = false;
    else reset();
  }, { flush: "sync" });

  watch(visible, (value) => {
    reset();
    if (value && props.context) {
      belongsToSession = sessionGate.start();
      detail.value = { context: props.context, nodes: [], timeline: [] };
      activeDraftKey = approvalContextKey(props.context);
      pendingDraft = drafts.get(activeDraftKey);
      if (pendingDraft) {
        form.comment = pendingDraft.comment;
        form.targetNode = pendingDraft.targetNode;
        form.toUsername = pendingDraft.toUsername;
      }
      void refreshDetail(true);
    }
  }, { immediate: true, flush: "sync" });

  watch(selectedAction, () => {
    form.targetNode = "";
    form.toUsername = "";
    clearOptions();
    void loadOptions();
  }, { flush: "sync" });

  watch(activeTab, () => {
    if (activeTab.value === "handle") void loadOptions();
    else if (optionsLoading.value) clearOptions();
  });

  watch(() => props.initialAction, (value) => {
    if (visible.value && value && value !== "SUBMIT" && actions.value.includes(value) && !sending.value) {
      activeTab.value = "handle";
      selectedAction.value = value;
    }
  });

  onScopeDispose(() => { reset(); drafts.clear(); });
  return { context, detail, detailLoading, detailReady, detailError, sending, activeTab, actions, selectedAction, form, formError, candidates, targets, optionsLoading, optionsReady, optionsError, dirty, canExecute, refreshDetail, loadOptions, executeAction, requestClose };
}
