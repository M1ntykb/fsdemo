<template>
  <ApprovalEntry
    ref="entry"
    :context="context"
    :loading="loading || submitting"
    :disabled="disabled || submitting"
    @submit="onSubmit"
    @done="refresh"
  />
</template>

<script setup lang="ts">
import { nextTick, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import ApprovalEntry from "./ApprovalEntry.vue";
import { fetchApprovalContext, submitApproval } from "./api";
import type { ApprovalSummary } from "./types";

const props = withDefaults(defineProps<{
  year: number;
  disabled?: boolean;
  prepare?: () => Promise<void>;
}>(), { disabled: false });

const emit = defineEmits<{ changed: []; "update:context": [ApprovalSummary | null] }>();
const route = useRoute();
const context = ref<ApprovalSummary | null>(null);
const entry = ref<InstanceType<typeof ApprovalEntry> | null>(null);
const loading = ref(false);
const submitting = ref(false);
let requestId = 0;
let opened = "";

watch(context, (value) => emit("update:context", value));

async function load(): Promise<void> {
  const year = props.year;
  if (!Number.isInteger(year) || year < 2000 || year > 2100) {
    context.value = null;
    return;
  }
  const request = ++requestId;
  loading.value = true;
  try {
    const next = await fetchApprovalContext({ flow: "YEAR", year, month: 0, orgId: 0 });
    if (request !== requestId || year !== props.year) return;
    context.value = next;
    await nextTick();
    const id = typeof route.query.approval === "string" ? route.query.approval : "";
    const key = String(year) + ":" + id;
    if (id && String(next.instanceId) === id && opened !== key) {
      opened = key;
      entry.value?.open();
    }
  } catch (error) {
    if (request === requestId) ElMessage.error(error instanceof Error ? error.message : "审批状态加载失败");
  } finally {
    if (request === requestId) loading.value = false;
  }
}

async function refresh(): Promise<void> {
  await load();
  emit("changed");
}

async function onSubmit(): Promise<void> {
  if (submitting.value || !context.value?.availableActions.includes("SUBMIT")) return;
  const year = props.year;
  submitting.value = true;
  try {
    await ElMessageBox.confirm(
      "提交本考核年已保存的数据。审批期间经营单位考核、附表、人力导入和总表参数都只读，退回后才能再改。",
      "提交年度申请",
      { confirmButtonText: "提交申请", cancelButtonText: "取消" },
    );
    if (year !== props.year) throw new Error("年度已切换，请重新提交");
    if (props.prepare) await props.prepare();
    if (year !== props.year) throw new Error("年度已切换，请重新提交");
    await submitApproval({ flow: "YEAR", year, month: 0, orgId: 0 });
    ElMessage.success("已提交年度申请");
    if (year === props.year) await refresh();
  } catch (error) {
    if (error !== "cancel" && error !== "close") ElMessage.error(error instanceof Error ? error.message : "提交失败");
  } finally {
    submitting.value = false;
  }
}

watch(() => [props.year, route.query.approval], () => { void load(); }, { immediate: true });
</script>
