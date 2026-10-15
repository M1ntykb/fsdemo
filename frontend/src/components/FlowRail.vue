<template>
  <ol v-if="nodes.length" class="flow-rail">
    <li v-for="node in nodes" :key="node.code" :class="railClass(node.state)">
      <span class="flow-dot" />
      <div>
        <strong>{{ node.label }}</strong>
        <p>{{ line(node) }}</p>
      </div>
    </li>
  </ol>
  <p v-else class="catalog-hint">尚未进入审批</p>
</template>

<script setup lang="ts">
import type { FlowNodeView } from "../api";
import { asFlowAction, asFlowState, flowActionLabel, flowStateLabel } from "../flowLabels";

defineProps<{
  nodes: FlowNodeView[];
}>();

function railClass(state: string): string {
  return `is-${asFlowState(state)}`;
}

function line(node: FlowNodeView): string {
  const action = asFlowAction(node.action);
  const state = asFlowState(node.state);
  const parts: string[] = [];
  if (node.displayName) {
    parts.push(node.displayName);
  }
  if (action) {
    parts.push(flowActionLabel(action));
  } else if (state === "current") {
    parts.push(flowStateLabel(state));
  }
  if (node.at) {
    parts.push(node.at.replace("T", " ").slice(0, 16));
  }
  return parts.join(" · ");
}
</script>
