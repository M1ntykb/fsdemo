<template>
  <div v-if="visible" class="period-bar print-hide" role="status">
    <span
      v-for="step in steps"
      :key="step.code"
      class="period-step"
      :class="{ on: step.code === active }"
    >{{ step.label }}</span>
    <span class="period-hint">{{ hint }}</span>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = defineProps<{
  status: string;
  hint: string;
  mode?: "month" | "year";
}>();

const visible = computed(() => {
  const hint = props.hint.trim();
  return hint !== "" && hint !== "草稿，可以修改" && hint !== "该考核年度未锁定，可以修改";
});

const steps = computed(() => {
  if (props.mode === "year") {
    return [
      { code: "OPEN", label: "未锁定" },
      { code: "LOCKED", label: "已锁定" },
    ];
  }
  return [
    { code: "DRAFT", label: "草稿" },
    { code: "SUBMITTED", label: "初审中" },
    { code: "LOCKED", label: "初稿已通过" },
  ];
});

const active = computed(() => {
  if (props.mode === "year") {
    return props.status === "LOCKED" ? "LOCKED" : "OPEN";
  }
  if (props.status === "SUBMITTED" || props.status === "LOCKED") {
    return props.status;
  }
  return "DRAFT";
});
</script>
