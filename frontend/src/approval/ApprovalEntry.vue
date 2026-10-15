<template>
  <div class="approval-entry print-hide" :aria-busy="loading">
    <span v-if="context" class="entry-status" role="status">{{ approvalStatusLabel(context) }}<template v-if="context.currentNodeLabel"> · {{ approvalNodeLabel(context.flow, context.currentNode, context.currentNodeLabel) }}</template></span>
    <el-button :type="primaryAction ? 'primary' : 'default'" size="small" :loading="loading" :disabled="disabled || loading || !context" @click="onPrimary">{{ primaryLabel }}</el-button>
    <el-button v-if="context && primaryAction" size="small" link type="primary" :disabled="disabled || loading" @click="open()">查看审批</el-button>
    <el-dropdown v-if="moreActions.length" class="entry-more" popper-class="approval-entry-menu print-hide" trigger="click" :disabled="disabled || loading" @command="onMoreAction">
      <el-button size="small" link type="primary" :disabled="disabled || loading" aria-label="更多审批操作">更多 <span aria-hidden="true">▾</span></el-button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item v-for="action in moreActions" :key="action" :command="action">{{ approvalActionLabel(action, context!.flow) }}</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </div>
  <ApprovalDrawer v-model="drawerOpen" :context="context" :initial-action="initialAction" :disabled="disabled || loading" @done="emit('done')" />
</template>

<script setup lang="ts">
import { computed, ref, watch } from "vue";
import ApprovalDrawer from "./ApprovalDrawer.vue";
import { approvalActionLabel, approvalContextKey, approvalMoreActions, approvalNodeLabel, approvalStatusLabel, primaryApprovalAction } from "./helpers";
import type { ApprovalAction, ApprovalSummary } from "./types";

const props = withDefaults(defineProps<{ context: ApprovalSummary | null; loading?: boolean; disabled?: boolean }>(), { loading: false, disabled: false });
const emit = defineEmits<{ submit: []; done: [] }>();
const drawerOpen = ref(false);
const initialAction = ref<ApprovalAction>();
const primaryAction = computed(() => primaryApprovalAction(props.context));
const moreActions = computed(() => approvalMoreActions(props.context));
const primaryLabel = computed(() => props.context && primaryAction.value ? approvalActionLabel(primaryAction.value, props.context.flow) : "审批详情");

function open(action?: ApprovalAction): void {
  if (!props.context || props.loading || props.disabled) return;
  initialAction.value = action;
  drawerOpen.value = true;
}
function onPrimary(): void {
  if (!props.context || props.loading || props.disabled) return;
  if (primaryAction.value === "SUBMIT") emit("submit");
  else open(primaryAction.value);
}
function onMoreAction(command: unknown): void {
  const action = moreActions.value.find((candidate) => candidate === command);
  if (action) open(action);
}
watch(() => approvalContextKey(props.context), () => { drawerOpen.value = false; initialAction.value = undefined; }, { flush: "sync" });
defineExpose({ open });
</script>

<style scoped>
.approval-entry { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; min-width: 0; }
.entry-status { color: var(--text-secondary); font-size: 12px; overflow-wrap: anywhere; }
.approval-entry :deep(.el-button + .el-button) { margin-left: 0; }
.entry-more :deep(.el-button) { padding-right: 0; padding-left: 0; }
@media print { .approval-entry { display: none !important; } }
</style>
