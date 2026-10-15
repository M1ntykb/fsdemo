<template>
  <section v-if="visible" class="flow-card print-hide">
    <button type="button" class="flow-card-head" :aria-expanded="open" @click="open = !open">
      <span class="flow-card-title">审批</span>
      <span class="flow-card-summary">{{ summary }}</span>
      <span class="flow-card-toggle">{{ open ? "收起" : "展开" }}</span>
    </button>
    <div v-show="open" class="flow-card-body">
      <FlowRail :nodes="nodes" />
      <FlowOpinions :rows="opinions" />
      <div v-if="changes && changes.length" class="flow-changes">
        <p>这次只审相对上一版初稿的改动</p>
        <ul>
          <li v-for="item in changes" :key="item.rowId + ':' + item.field">
            {{ item.rowLabel }} · {{ item.fieldLabel }}
          </li>
        </ul>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import type { FlowNodeView, FlowOpinion } from "../api";
import type { SheetChange } from "../types";
import { asFlowState } from "../flowLabels";
import FlowOpinions from "./FlowOpinions.vue";
import FlowRail from "./FlowRail.vue";

const props = withDefaults(
  defineProps<{
    visible: boolean;
    nodes: FlowNodeView[];
    opinions: FlowOpinion[];
    changes?: SheetChange[];
  }>(),
  {
    nodes: () => [],
    opinions: () => [],
    changes: () => [],
  },
);

const open = ref(false);

const summary = computed(() => {
  const changeCount = props.changes?.length ?? 0;
  const current = props.nodes.find((node) => asFlowState(node.state) === "current");
  if (current && changeCount > 0) {
    return `${current.label} · 只审 ${changeCount} 处改动`;
  }
  if (current) {
    return current.label;
  }
  if (changeCount > 0) {
    return `有 ${changeCount} 处改动，可再提交`;
  }
  if (props.nodes.length > 0 && props.nodes.every((node) => asFlowState(node.state) === "done")) {
    return "已办结";
  }
  return "查看办理过程";
});
</script>
