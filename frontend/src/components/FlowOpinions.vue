<template>
  <table v-if="rows.length" class="opinion-table">
    <tbody>
      <tr v-for="row in rows" :key="row.code">
        <th scope="row">{{ row.label }}</th>
        <td>{{ text(row) }}</td>
      </tr>
    </tbody>
  </table>
</template>

<script setup lang="ts">
import type { FlowOpinion } from "../api";
import { asFlowAction, flowActionLabel } from "../flowLabels";

defineProps<{
  rows: FlowOpinion[];
}>();

function text(row: FlowOpinion): string {
  const action = asFlowAction(row.action);
  const actionText = action ? flowActionLabel(action) : "";
  const parts: string[] = [];
  if (row.displayName) {
    parts.push(row.displayName);
  }
  if (actionText) {
    parts.push(actionText);
  }
  if (row.comment && row.comment !== actionText) {
    parts.push(row.comment);
  }
  if (row.at) {
    parts.push(row.at.replace("T", " ").slice(0, 16));
  }
  return parts.length ? parts.join(" · ") : "—";
}
</script>
