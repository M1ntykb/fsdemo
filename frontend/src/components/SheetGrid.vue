<template>
  <div class="grid-wrap">
    <table class="sheet" :style="freezeRootStyle">
      <thead>
        <tr class="letters">
          <th class="corner">#</th>
          <th
            v-for="(col, ci) in columns"
            :key="'L' + col.key"
            :class="freezeColClass(ci)"
            :style="{ minWidth: col.width + 'px' }"
          >
            {{ colLetter(ci) }}
          </th>
        </tr>
        <tr>
          <th class="corner freeze-idx"></th>
          <th
            v-for="(g, gi) in groups"
            :key="g.name + gi"
            :colspan="g.span"
            class="group-h"
            :class="{ extra: g.name === 'extra' }"
          >
            {{ g.label }}
          </th>
        </tr>
        <tr>
          <th class="corner freeze-idx"></th>
          <th
            v-for="(col, ci) in columns"
            :key="col.key"
            :style="{ minWidth: col.width + 'px' }"
            :class="[{ extra: col.group === 'extra' }, freezeColClass(ci)]"
          >
            {{ col.label }}
          </th>
        </tr>
      </thead>
      <tbody>
        <tr
          v-for="(row, ri) in rows"
          :key="String(row.id ?? ri)"
          :class="[rowClass(row), { 'is-selected': ri === selectedIndex }]"
          @click="emit('update:selectedIndex', ri)"
        >
          <td class="idx">{{ ri + 1 }}</td>
          <td v-for="(col, ci) in columns" :key="col.key" :class="[{ formula: col.formula, extra: col.group === 'extra' }, freezeColClass(ci)]">
            <select
              v-if="col.key === 'projectId' && canEdit(row, col)"
              :value="str(row.projectId)"
              :aria-label="col.label"
              @change="onProjectPick(ri, ($event.target as HTMLSelectElement).value)"
            >
              <option value="">请选择项目</option>
              <option v-for="opt in projects" :key="opt.id" :value="opt.id">{{ projectLabel(opt) }}</option>
            </select>
            <select
              v-else-if="col.input === 'select' && canEdit(row, col)"
              :value="str(row[col.key])"
              :aria-label="col.label"
              @change="onSelect(ri, col.key, ($event.target as HTMLSelectElement).value)"
            >
              <option value="">请选择</option>
              <option v-for="opt in selectOptions(col)" :key="opt" :value="opt">{{ opt }}</option>
            </select>
            <input
              v-else-if="canEdit(row, col)"
              :type="col.input === 'number' ? 'number' : col.input === 'date' ? 'date' : 'text'"
              :value="str(row[col.key])"
              :aria-label="col.label"
              :list="col.options && col.options.length ? 'opts-' + col.key : undefined"
              @change="onInput(ri, col.key, ($event.target as HTMLInputElement).value, col.input)"
            />
            <span v-else>{{ col.key === "projectId" ? displayProject(row) : display(row[col.key]) }}</span>
          </td>
        </tr>
      </tbody>
    </table>
    <datalist v-for="col in columnsWithOptions" :id="'opts-' + col.key" :key="'dl-' + col.key">
      <option v-for="opt in col.options" :key="opt" :value="opt" />
    </datalist>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { ElMessage } from "element-plus";
import type { ExtraColumn, ProjectOption, SheetRow } from "../types";
import {
  CONTRACT_KEY_SET,
  DETAIL_COLUMNS,
  PROJECT_COLUMNS,
  PROJECT_PICKER_COLUMN,
  colLetter,
  extraGridColumn,
  GROUP_LABEL,
  PROGRESS_OPTIONS,
  type GridColumn,
} from "../sheetColumns";

const props = withDefaults(
  defineProps<{
    rows: SheetRow[];
    extraColumns: ExtraColumn[];
    readonly: boolean;
    selectedIndex: number;
    schema?: "detail" | "project" | "summary";
    projects?: ProjectOption[];
    columnsOverride?: GridColumn[];
  }>(),
  {
    schema: "detail",
    projects: () => [],
    columnsOverride: () => [],
  },
);

const emit = defineEmits<{
  (e: "update:rows", rows: SheetRow[]): void;
  (e: "update:selectedIndex", index: number): void;
}>();

const progressOptions = PROGRESS_OPTIONS;

const columns = computed<GridColumn[]>(() => {
  if (props.columnsOverride.length > 0) {
    return props.columnsOverride;
  }
  const extra = props.extraColumns.map((col) => extraGridColumn(col.key, col.label, col.input));
  if (props.schema === "project") {
    return [...PROJECT_COLUMNS, ...extra];
  }
  if (props.schema === "summary") {
    return [...DETAIL_COLUMNS, ...extra];
  }
  return [DETAIL_COLUMNS[0], PROJECT_PICKER_COLUMN, ...DETAIL_COLUMNS.slice(1), ...extra];
});


const freezeRootStyle = computed(() => {
  const w = columns.value[0]?.width || 120;
  return { "--freeze-col-1-w": `${w}px` };
});

function freezeColClass(ci: number): string {
  if (ci === 0) return "freeze-col-1";
  if (ci === 1) return "freeze-col-2";
  return "";
}

const columnsWithOptions = computed(() => columns.value.filter((col) => col.options && col.options.length > 0));

const groups = computed(() => {
  const result: { name: string; label: string; span: number }[] = [];
  for (const col of columns.value) {
    const last = result[result.length - 1];
    if (last && last.name === col.group) {
      last.span += 1;
    } else {
      result.push({ name: col.group, label: GROUP_LABEL[col.group] ?? col.group, span: 1 });
    }
  }
  return result;
});

function rowClass(row: SheetRow): string {
  const kind = String(row.kind ?? "DATA");
  if (kind === "TOTAL" || kind === "SUBTOTAL") {
    return "is-total";
  }
  if (kind === "UNIT") {
    return "is-unit";
  }
  return "";
}

function canEdit(row: SheetRow, col: GridColumn): boolean {
  if (props.readonly || col.formula || !col.editable) {
    return false;
  }
  const kind = String(row.kind ?? "DATA");
  if (kind === "TOTAL" || kind === "SUBTOTAL") {
    return false;
  }
  if (props.columnsOverride.length === 0 && props.schema === "detail" && CONTRACT_KEY_SET.has(col.key) && row.projectId) {
    return false;
  }
  return true;
}

function selectOptions(col: GridColumn): string[] {
  if (col.options && col.options.length > 0) {
    return col.options;
  }
  return progressOptions;
}

function projectLabel(opt: ProjectOption): string {
  const name = opt.projectName?.trim() ?? "";
  const party = opt.partyA?.trim() ?? "";
  if (name && party) {
    return `${name}（${party}）`;
  }
  return name || party || opt.id;
}

function displayProject(row: SheetRow): string {
  const id = row.projectId;
  if (!id) {
    return "";
  }
  const found = props.projects.find((item) => item.id === id);
  return found ? projectLabel(found) : id;
}

function str(v: unknown): string {
  if (v === null || v === undefined) {
    return "";
  }
  return String(v);
}

function display(v: unknown): string {
  if (v === null || v === undefined || v === "") {
    return "";
  }
  if (typeof v === "number") {
    return Number.isInteger(v) ? String(v) : v.toFixed(2);
  }
  return String(v);
}

function onInput(index: number, key: string, raw: string, input: GridColumn["input"]): void {
  const next = props.rows.map((row, i) => (i === index ? { ...row } : row));
  const row = next[index];
  if (input === "number") {
    row[key] = raw === "" ? null : Number(raw);
  } else {
    row[key] = raw;
  }
  emit("update:rows", next);
}

function onSelect(index: number, key: string, raw: string): void {
  onInput(index, key, raw, "text");
}

function onProjectPick(index: number, projectId: string): void {
  if (projectId && props.schema === "detail") {
    const dup = props.rows.some((row, i) => {
      if (i === index) return false;
      const kind = String(row.kind ?? "DATA");
      if (kind === "TOTAL" || kind === "SUBTOTAL" || kind === "UNIT") return false;
      return String(row.projectId ?? "") === projectId;
    });
    if (dup) {
      ElMessage.error("同一单位同一账期下，同一项目只能有一行明细");
      return;
    }
  }
  const project = props.projects.find((item) => item.id === projectId);
  const next = props.rows.map((row, i) => (i === index ? { ...row } : row));
  const row = next[index];
  row.projectId = projectId || undefined;
  if (project) {
    for (const key of CONTRACT_KEY_SET) {
      row[key] = project[key as keyof ProjectOption] ?? null;
    }
  }
  emit("update:rows", next);
}
</script>
