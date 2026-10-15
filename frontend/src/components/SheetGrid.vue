<template>
  <div class="grid-shell">
    <div class="formula-bar" aria-live="polite">
      <span class="name-box">{{ nameBox }}</span>
      <span class="fx">fx</span>
      <span class="formula-text">{{ formulaText }}</span>
    </div>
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
            :class="[cellClass(col, ci), { 'is-active-col': col.key === activeKey }]"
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
          <td
            v-for="(col, ci) in columns"
            :key="col.key"
            :class="[cellClass(col, ci), { 'is-active': col.key === activeKey && ri === selectedIndex, changed: isChanged(row, col.key) }]"
            :title="col.refText"
            @click.stop="pickCell(ri, col.key)"
          >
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
              :type="col.input === 'date' ? 'date' : 'text'"
              :inputmode="col.input === 'number' ? 'decimal' : undefined"
              :class="{ 'date-empty': col.input === 'date' && str(row[col.key]) === '' }"
              :value="col.input === 'number' ? numberText(row[col.key], col) : str(row[col.key])"
              :aria-label="col.label"
              :list="col.options && col.options.length ? 'opts-' + col.key : undefined"
              @change="onInput(ri, col.key, ($event.target as HTMLInputElement).value, col)"
            />
            <span v-else>{{ col.key === "projectId" ? displayProject(row) : display(row[col.key], col) }}</span>
          </td>
        </tr>
      </tbody>
    </table>
    <datalist v-for="col in columnsWithOptions" :id="'opts-' + col.key" :key="'dl-' + col.key">
      <option v-for="opt in col.options" :key="opt" :value="opt" />
    </datalist>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { ElMessage } from "element-plus";
import type { ExtraColumn, ProjectOption, SheetChange, SheetRow } from "../types";
import {
  CONTRACT_KEY_SET,
  DETAIL_COLUMNS,
  SUMMARY_COLUMNS,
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
    periodYear?: number;
    changes?: SheetChange[];
  }>(),
  {
    schema: "detail",
    projects: () => [],
    columnsOverride: () => [],
    periodYear: 0,
    changes: () => [],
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
    return [...SUMMARY_COLUMNS, ...extra];
  }
  return [DETAIL_COLUMNS[0], PROJECT_PICKER_COLUMN, ...DETAIL_COLUMNS.slice(1), ...extra];
});


const freezeRootStyle = computed(() => {
  const w = columns.value[0]?.width || 120;
  return { "--freeze-col-1-w": `${w}px` };
});

const activeKey = ref("");

const activeColumn = computed(() => columns.value.find((col) => col.key === activeKey.value) ?? null);

const nameBox = computed(() => {
  const index = columns.value.findIndex((col) => col.key === activeKey.value);
  if (index < 0) {
    return "";
  }
  return `${colLetter(index)}${props.selectedIndex + 1}`;
});

const formulaText = computed(() => {
  const col = activeColumn.value;
  if (!col) {
    return "点单元格可看引用。黄底是今年考核要用的数";
  }
  return col.refText || col.label;
});

function freezeColClass(ci: number): string {
  if (ci === 0) return "freeze-col-1";
  if (ci === 1) return "freeze-col-2";
  return "";
}

function cellClass(col: GridColumn, ci: number): Record<string, boolean> {
  const cls: Record<string, boolean> = {
    formula: !!col.formula,
    extra: col.group === "extra",
    assess: col.assess === true,
  };
  const freeze = freezeColClass(ci);
  if (freeze) {
    cls[freeze] = true;
  }
  return cls;
}

function isChanged(row: SheetRow, key: string): boolean {
  const id = String(row.id ?? "");
  return props.changes.some((item) => item.rowId === id && item.field === key);
}

function pickCell(rowIndex: number, key: string): void {
  activeKey.value = key;
  emit("update:selectedIndex", rowIndex);
}

const columnsWithOptions = computed(() => columns.value.filter((col) => col.options && col.options.length > 0));

const groups = computed(() => {
  const result: { name: string; label: string; span: number }[] = [];
  for (const col of columns.value) {
    const last = result[result.length - 1];
    if (last && last.name === col.group) {
      last.span += 1;
    } else {
      const label = col.group === "yearPaid" && props.periodYear > 0
        ? `${props.periodYear}年已结算`
        : (GROUP_LABEL[col.group] ?? col.group);
      result.push({ name: col.group, label, span: 1 });
    }
  }
  return result;
});

function rowClass(row: SheetRow): string {
  const band = String(row.band ?? "");
  if (band === "group") return "is-group";
  if (band === "detail") return "is-detail";
  if (band === "section") return "is-section";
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
  const band = String(row.band ?? "");
  if (band === "section") {
    return false;
  }
  const kind = String(row.rowKind ?? row.kind ?? "DATA");
  if (kind === "TOTAL" || kind === "SUBTOTAL" || kind === "FEE" || kind === "SECTION") {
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
  const no = opt.projectNo?.trim() ?? "";
  const name = opt.projectName?.trim() ?? "";
  const party = opt.partyA?.trim() ?? "";
  const title = name && party ? `${name}（${party}）` : name || party || opt.id;
  return no ? `${no} ${title}` : title;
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

function scaleOf(col?: GridColumn): number {
  if (col?.digits != null && col.digits >= 0) {
    return col.digits;
  }
  return 2;
}

function finiteNumber(v: unknown): number | null {
  if (v === null || v === undefined || v === "") {
    return null;
  }
  const n = typeof v === "number" ? v : Number(String(v).replace(/,/g, "").replace(/%/g, ""));
  return Number.isFinite(n) ? n : null;
}

function moneyText(v: unknown, digits = 2): string {
  const n = finiteNumber(v);
  if (n == null) {
    return v === null || v === undefined || v === "" ? "" : String(v);
  }
  return n.toFixed(digits);
}

function percentText(v: unknown, digits: number): string {
  const n = finiteNumber(v);
  if (n == null) {
    return "";
  }
  return `${(n * 100).toFixed(digits)}%`;
}

function numberText(v: unknown, col?: GridColumn): string {
  if (col?.percent) {
    return percentText(v, scaleOf(col));
  }
  return moneyText(v, scaleOf(col));
}

function parsePercent(raw: string, digits: number): number | null {
  const text = raw.replace(/,/g, "").replace(/%/g, "").trim();
  if (!text) {
    return null;
  }
  const shown = Number(text);
  if (!Number.isFinite(shown)) {
    return null;
  }
  return Number((shown / 100).toFixed(Math.min(digits + 2, 6)));
}

function display(v: unknown, col?: GridColumn): string {
  if (col?.input === "number") {
    return numberText(v, col);
  }
  if (v === null || v === undefined || v === "") {
    return "";
  }
  return String(v);
}

function onInput(index: number, key: string, raw: string, col: GridColumn): void {
  const next = props.rows.map((row, i) => (i === index ? { ...row } : row));
  const row = next[index];
  if (col.input === "number") {
    if (raw.trim() === "") {
      row[key] = null;
    } else if (col.percent) {
      row[key] = parsePercent(raw, scaleOf(col));
    } else {
      const parsed = finiteNumber(raw);
      row[key] = parsed == null ? null : Number(parsed.toFixed(scaleOf(col)));
    }
  } else {
    row[key] = raw;
  }
  emit("update:rows", next);
}

function onSelect(index: number, key: string, raw: string): void {
  onInput(index, key, raw, { key, label: "", width: 0, editable: true, input: "text", group: "" });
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
