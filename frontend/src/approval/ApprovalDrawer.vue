<template>
  <el-drawer
    v-model="visible"
    class="approval-drawer print-hide"
    modal-class="approval-drawer-overlay print-hide"
    :size="narrow ? '100%' : '480px'"
    append-to-body
    destroy-on-close
    :before-close="beforeClose"
    :show-close="!sending"
    :close-on-click-modal="!sending"
    :close-on-press-escape="!sending"
    @opened="focusHeading"
    @closed="restoreOpeningFocus"
  >
    <template #header="{ titleId, titleClass }">
      <div class="drawer-heading">
        <h2 :id="titleId" ref="heading" :class="titleClass" tabindex="-1">{{ context?.flow === 'YEAR' ? '年度考核审批' : '月报审批' }}</h2>
        <p v-if="context">{{ approvalPeriodLabel(context) }} · {{ context.flow === 'YEAR' ? '年度考核总表' : context.orgName || '单位 ' + context.orgId }}</p>
      </div>
    </template>

    <div class="drawer-content" :aria-busy="detailLoading || sending">
      <div v-if="context" class="drawer-summary">
        <strong>{{ approvalStatusLabel(context) }}</strong>
        <span>{{ context.currentNode || context.currentNodeLabel || context.status === 'APPROVED' ? approvalNodeLabel(context.flow, context.currentNode, context.currentNodeLabel, context.status === 'APPROVED') : '暂无在办节点' }}</span>
        <RouterLink :to="approvalBusinessRoute(context)" custom v-slot="{ href }">
          <a :href="href" :aria-disabled="sending" @click="onBusinessLink">查看业务表</a>
        </RouterLink>
      </div>
      <dl v-if="context" class="drawer-meta">
        <div><dt>办理人</dt><dd>{{ context.handlerName || '—' }}</dd></div>
        <div><dt>发起人</dt><dd>{{ context.initiatorName || '—' }}</dd></div>
        <div><dt>审批轮次</dt><dd>{{ context.round || '—' }}</dd></div>
        <div><dt>定义版本</dt><dd>{{ context.defVersion || '—' }}</dd></div>
        <div><dt>发起时间</dt><dd>{{ formatApprovalTime(context.startedAt) }}</dd></div>
        <div><dt>结束时间</dt><dd>{{ formatApprovalTime(context.finishedAt) }}</dd></div>
      </dl>

      <el-alert v-if="detailError" :title="detailError" type="error" :closable="false" show-icon />
      <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
      <section v-if="form.comment && (detailError || !actions.length)" class="retained-opinion" aria-label="保留的未提交意见"><h3>保留的未提交意见</h3><p class="plain-text">{{ form.comment }}</p></section>
      <el-skeleton v-if="detailLoading" :rows="5" animated aria-label="加载审批详情" />
      <el-tabs v-else-if="detailReady" v-model="activeTab" class="drawer-tabs" stretch>
        <el-tab-pane label="办理" name="handle">
          <el-alert v-if="context?.status === 'ARCHIVED'" title="历史归档" description="旧轮次无法完全还原终态，仅供查看，不可办理。" type="info" :closable="false" />
          <p v-else-if="!actions.length" class="drawer-hint" role="status">{{ context?.availableActions.includes('SUBMIT') ? '请先在业务页保存业务表，再提交申请。' : '当前没有可办理的操作，可查看完整意见记录或业务表。' }}</p>
          <el-form v-else label-position="top" class="action-form" @submit.prevent="handleExecute">
            <el-form-item label="办理动作">
              <el-select v-model="selectedAction" aria-label="办理动作" placeholder="选择当前可办理的操作" :disabled="sending || disabled">
                <el-option v-for="action in actions" :key="action" :label="approvalActionLabel(action, context!.flow)" :value="action" />
              </el-select>
            </el-form-item>
            <p v-if="actionHelp" class="drawer-hint">{{ actionHelp }}</p>
            <el-form-item v-if="selectedAction === 'RETURN_TO'" label="回文目标" required>
              <el-select v-model="form.targetNode" aria-label="服务端提供的回文目标" placeholder="选择已走过的更早节点" :loading="optionsLoading" :disabled="sending || disabled || !optionsReady">
                <el-option v-for="target in targets" :key="target.code" :label="target.label" :value="target.code" />
              </el-select>
              <p v-if="optionsReady && !targets.length" class="drawer-hint">没有可回文的节点。</p>
            </el-form-item>
            <el-form-item v-if="selectedAction === 'TRANSFER'" label="转交给" required>
              <el-select v-model="form.toUsername" aria-label="服务端提供的转交人" placeholder="选择合格办理人" :loading="optionsLoading" :disabled="sending || disabled || !optionsReady" filterable>
                <el-option v-for="person in candidates" :key="person.username" :label="person.displayName" :value="person.username" />
              </el-select>
              <p v-if="optionsReady && !candidates.length" class="drawer-hint">没有可转交的办理人。</p>
            </el-form-item>
            <div v-if="optionsError" class="option-error" role="alert">
              <span>{{ optionsError }}</span>
              <el-button link type="primary" :disabled="sending" @click="loadOptions(true)">重试加载</el-button>
            </div>
            <el-form-item label="办理意见" :required="commentRequired">
              <el-input ref="opinionInput" v-model="form.comment" type="textarea" :rows="5" maxlength="1000" show-word-limit resize="vertical" :placeholder="commentRequired ? '请填写原因，纯文本，最多 1000 字' : '意见选填，纯文本，最多 1000 字'" :disabled="sending || disabled" aria-label="办理意见，最多1000字" :aria-required="commentRequired" />
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="意见记录" name="timeline" lazy>
          <el-timeline v-if="detail?.timeline.length" class="approval-timeline" aria-label="全量审批事件">
            <el-timeline-item v-for="item in detail.timeline" :key="item.id" :timestamp="formatApprovalTime(item.createdAt)" placement="top" :type="item.undone ? 'info' : 'primary'">
              <div class="timeline-title"><strong>{{ approvalTimelineLabel(item.action, context!.flow) }}</strong><span v-if="item.undone" class="undone-label">决定已撤销</span></div>
              <p class="timeline-meta">{{ approvalNodeLabel(context!.flow, item.nodeCode, item.nodeLabel) }}<template v-if="item.targetNodeLabel || item.targetNodeCode"> → {{ approvalNodeLabel(context!.flow, item.targetNodeCode, item.targetNodeLabel) }}</template></p>
              <p class="timeline-meta">{{ item.displayName || '—' }}<template v-if="item.roleName"> · {{ item.roleName }}</template><template v-if="item.targetDisplayName"> → {{ item.targetDisplayName }}</template></p>
              <p v-if="item.comment" class="plain-text">{{ item.comment }}</p>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="暂无审批事件" :image-size="64" />
        </el-tab-pane>

        <el-tab-pane label="节点图" name="nodes" lazy>
          <p class="drawer-hint">节点图展示流转位置；同一节点的多次办理以完整意见记录为准。</p>
          <el-steps v-if="detail?.nodes.length" class="approval-steps" direction="vertical" :space="58">
            <el-step v-for="node in detail.nodes" :key="node.code" :title="approvalNodeLabel(context!.flow, node.code, node.label)" :description="approvalNodeDescription(node, context!.flow)" :status="nodeStepStatus(node.state)" />
          </el-steps>
          <el-empty v-else description="暂无审批节点" :image-size="64" />
        </el-tab-pane>

        <el-tab-pane label="变更内容" name="changes" lazy>
          <ol v-if="context?.changes.length" class="change-list">
            <li v-for="(change, index) in context.changes" :key="change.rowId + ':' + change.field + ':' + index">
              <strong>{{ change.rowLabel }} · {{ change.fieldLabel }}</strong>
              <dl><div><dt>变更前</dt><dd class="plain-text">{{ change.before ?? '—' }}</dd></div><div><dt>变更后</dt><dd class="plain-text">{{ change.after ?? '—' }}</dd></div></dl>
            </li>
          </ol>
          <el-empty v-else description="暂无待重审的变更" :image-size="64" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <template #footer>
      <div class="drawer-footer">
        <el-button :disabled="sending" @click="closeDrawer">关闭</el-button>
        <el-button :disabled="sending || detailLoading" @click="refreshDetail()">刷新详情</el-button>
        <el-button v-if="activeTab === 'handle' && selectedAction && actions.includes(selectedAction)" type="primary" :loading="sending" :disabled="!canExecute" @click="handleExecute">{{ approvalActionLabel(selectedAction, context!.flow) }}</el-button>
      </div>
    </template>
  </el-drawer>

  <el-dialog v-model="discardVisible" title="放弃未提交的意见？" width="min(360px, calc(100vw - 24px))" append-to-body class="print-hide" modal-class="approval-discard-overlay print-hide" :close-on-click-modal="false" @close="cancelDiscard">
    <p class="drawer-hint">当前页面仍有未提交的办理意见或目标，确认后将清空。</p>
    <template #footer><el-button @click="cancelDiscard">继续编辑</el-button><el-button type="danger" @click="confirmDiscard">放弃并关闭</el-button></template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { RouterLink, onBeforeRouteLeave, onBeforeRouteUpdate, useRouter } from "vue-router";
import type { InputInstance } from "element-plus";
import { approvalActionLabel, approvalBusinessRoute, approvalContextKey, approvalNodeDescription, approvalNodeLabel, approvalPeriodLabel, approvalStatusLabel, approvalTimelineLabel, formatApprovalTime, requiresApprovalComment } from "./helpers";
import type { ApprovalAction, ApprovalSummary } from "./types";
import { useApprovalDrawer } from "./useApprovalDrawer";

const props = defineProps<{ context: ApprovalSummary | null; initialAction?: ApprovalAction; disabled?: boolean }>();
const visible = defineModel<boolean>({ required: true });
const emit = defineEmits<{ done: [] }>();
const router = useRouter();
const { context, detail, detailLoading, detailReady, detailError, sending, activeTab, actions, selectedAction, form, formError, candidates, targets, optionsLoading, optionsReady, optionsError, canExecute, refreshDetail, loadOptions, executeAction, requestClose } = useApprovalDrawer(props, visible, () => emit("done"));
const heading = ref<HTMLElement | null>(null);
const opinionInput = ref<InputInstance>();
const narrow = ref(false);
const discardVisible = ref(false);
let discardPromise: Promise<boolean> | null = null;
let resolveDiscard: ((confirmed: boolean) => void) | null = null;
let openingFocus: HTMLElement | null = null;
let media: MediaQueryList | undefined;
let viewEpoch = 0;
const commentRequired = computed(() => !!selectedAction.value && requiresApprovalComment(selectedAction.value));
const actionHelp = computed(() => {
  const descriptions: Record<Exclude<ApprovalAction, "SUBMIT">, string> = {
    AGREE: "意见选填；同意后流转到后续节点。",
    RETURN: "退回上一节点；退回到提交节点将结束本轮并恢复编辑。",
    RETURN_TO: "只可选择服务端提供、本轮已走过的更早节点。",
    TRANSFER: "转交不改变节点，所选合格办理人将独占当前任务。",
    WITHDRAW: "撤回本轮申请并恢复业务编辑。",
    UNDO: "撤销本人最近一次审批决定，请填写原因。",
    COMPLETE: context.value?.flow === "YEAR" ? "锁定考核年后该年度不可修改，请先核对业务表。" : "本轮初稿通过；后续变更仍需重新提交审批。",
  };
  return selectedAction.value ? descriptions[selectedAction.value] : "";
});

watch(visible, (open) => {
  viewEpoch += 1;
  cancelDiscard();
  if (open) openingFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
}, { flush: "sync" });

function updateNarrow(): void { narrow.value = media?.matches ?? false; }
onMounted(() => {
  media = window.matchMedia("(max-width: 600px)");
  updateNarrow();
  media.addEventListener("change", updateNarrow);
});
onBeforeUnmount(() => { viewEpoch += 1; media?.removeEventListener("change", updateNarrow); cancelDiscard(); });
watch(() => approvalContextKey(props.context), cancelDiscard, { flush: "sync" });
onBeforeRouteLeave(() => requestClose(askDiscard, true));
onBeforeRouteUpdate(() => requestClose(askDiscard, true));
function focusHeading(): void { heading.value?.focus({ preventScroll: true }); }
function restoreOpeningFocus(): void {
  if (openingFocus?.isConnected && document.activeElement === document.body) openingFocus.focus({ preventScroll: true });
}
function askDiscard(): Promise<boolean> {
  if (discardPromise) return discardPromise;
  discardPromise = new Promise<boolean>((resolve) => { resolveDiscard = resolve; });
  discardVisible.value = true;
  return discardPromise;
}
function settleDiscard(confirmed: boolean): void {
  const resolve = resolveDiscard;
  resolveDiscard = null;
  discardPromise = null;
  discardVisible.value = false;
  resolve?.(confirmed);
}
function cancelDiscard(): void { settleDiscard(false); }
function confirmDiscard(): void { settleDiscard(true); }
async function closeDrawer(): Promise<void> { await requestClose(askDiscard); }
async function beforeClose(done: () => void): Promise<void> {
  if (await requestClose(askDiscard)) done();
}
async function onBusinessLink(event: MouseEvent): Promise<void> {
  if (sending.value) { event.preventDefault(); return; }
  if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
  event.preventDefault();
  const target = context.value && approvalBusinessRoute(context.value);
  if (target && await requestClose(askDiscard, true)) await router.push(target);
}
function nodeStepStatus(state: string): "wait" | "process" | "finish" {
  switch (state) {
    case "done": return "finish";
    case "current": return "process";
    case "wait": return "wait";
    default: return "wait";
  }
}
async function handleExecute(): Promise<void> {
  const epoch = viewEpoch;
  await executeAction();
  if (epoch === viewEpoch && formError.value && visible.value) {
    await nextTick();
    if (epoch === viewEpoch) opinionInput.value?.focus();
  }
}
</script>

<style scoped>
.drawer-heading h2 { margin: 0; font-size: 18px; font-weight: 600; color: var(--text-primary); }
.drawer-heading p { margin: 6px 0 0; color: var(--text-secondary); font-size: 13px; overflow-wrap: anywhere; }
.drawer-content { min-width: 0; color: var(--text-primary); }
.drawer-summary { display: flex; align-items: baseline; flex-wrap: wrap; gap: 8px 12px; padding-bottom: 12px; }
.drawer-summary strong { color: var(--brand-primary); }
.drawer-summary span { flex: 1; color: var(--text-secondary); font-size: 13px; }
.drawer-summary a { color: var(--brand-primary); font-size: 13px; text-underline-offset: 3px; }
.drawer-summary a[aria-disabled="true"] { color: var(--text-muted); pointer-events: none; }
.drawer-meta { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 16px; margin: 0 0 16px; padding-bottom: 16px; border-bottom: 1px solid var(--border-light); font-size: 12px; }
.drawer-meta div, .change-list dl div { min-width: 0; }
.drawer-meta dt, .change-list dt { color: var(--text-secondary); }
.drawer-meta dd { margin: 3px 0 0; overflow-wrap: anywhere; }
.drawer-tabs :deep(.el-tabs__item) { font-size: 13px; height: 38px; }
.action-form :deep(.el-select) { width: 100%; }
.action-form :deep(.el-form-item) { margin-bottom: 16px; }
.drawer-hint { margin: 0 0 16px; color: var(--text-secondary); font-size: 13px; line-height: 1.6; }
.option-error { display: flex; align-items: baseline; flex-wrap: wrap; gap: 8px; margin-bottom: 16px; color: var(--el-color-danger); font-size: 13px; }
.form-error { color: var(--el-color-danger); margin: 0; font-size: 13px; line-height: 1.6; }
.retained-opinion { margin: 12px 0 16px; padding-bottom: 12px; border-bottom: 1px solid var(--border-light); }
.retained-opinion h3 { margin: 0; font-size: 13px; font-weight: 500; color: var(--text-secondary); }
.approval-timeline { padding: 4px 0 0 4px; margin: 0; }
.approval-steps { padding: 8px 4px 0; }
.approval-steps :deep(.el-step__title), .approval-steps :deep(.el-step__description) { overflow-wrap: anywhere; }
.timeline-title { display: flex; align-items: baseline; flex-wrap: wrap; gap: 8px; font-size: 13px; }
.undone-label { color: var(--text-secondary); font-size: 12px; }
.timeline-meta { margin: 5px 0 0; color: var(--text-secondary); font-size: 12px; overflow-wrap: anywhere; }
.plain-text { white-space: pre-wrap; overflow-wrap: anywhere; margin: 8px 0 0; font-size: 13px; line-height: 1.6; }
.change-list { margin: 0; padding: 0; list-style: none; }
.change-list li { padding: 12px 0; border-bottom: 1px solid var(--border-light); }
.change-list strong { font-size: 13px; overflow-wrap: anywhere; }
.change-list dl { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 12px; margin: 10px 0 0; font-size: 12px; }
.change-list dd { margin: 4px 0 0; }
.drawer-footer { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 8px; }
.drawer-footer :deep(.el-button + .el-button) { margin-left: 0; }
@media (max-width: 600px) { .drawer-meta { gap: 8px 12px; } .change-list dl { grid-template-columns: minmax(0, 1fr); } }
@media (prefers-reduced-motion: reduce) { .drawer-content :deep(*) { animation-duration: 0.01ms !important; transition-duration: 0.01ms !important; } }
</style>
