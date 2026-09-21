<template>
  <div class="workbench">
    <div class="meta print-hide">
      <el-date-picker v-model="yearText" type="year" format="YYYY年" value-format="YYYY" @change="reloadSheet" />
      <span class="unit">{{ schema?.unit || "单位：万元" }}</span>
      <span class="catalog-hint">只改一年变动很少的字段：年初四档账龄、形成原因、清理方案、责任部门/人、风险等级。月度清理金额请到「收入清理」。</span>
    </div>
    <div class="toolbar print-hide">
      <div class="tool-group">
        <el-button @click="reloadSheet">刷新</el-button>
        <el-button type="primary" :disabled="!canEdit" @click="onSave">保存</el-button>
        <el-button :disabled="!canEdit" @click="onCalc">计算</el-button>
      </div>
    </div>
    <div class="body">
      <aside class="sider print-hide">
        <el-input v-model="filter" placeholder="搜索单位" size="small" />
        <el-tree
          ref="treeRef"
          :data="tree"
          :props="{ label: 'name', children: 'children' }"
          :filter-node-method="filterNode"
          highlight-current
          default-expand-all
          node-key="id"
          @node-click="onNode"
        />
      </aside>
      <main class="main">
        <div class="sheet-title">{{ title }}</div>
        <div class="project-catalog">
          <aside class="project-index" aria-label="项目列表">
            <div class="index-head">项目列表</div>
            <button
              v-for="item in listed"
              :key="String(item.row.id ?? item.index)"
              type="button"
              class="index-item"
              :class="{ on: item.index === selectedIndex }"
              @click="selectedIndex = item.index"
            >
              <span class="idx">{{ item.row.col_01 ?? item.row.seq ?? item.index + 1 }}</span>
              <span class="name">{{ textOf(item.row, "col_04") || "未命名项目" }}</span>
              <span class="sub">{{ textOf(item.row, "col_06") }}</span>
            </button>
            <p v-if="listed.length === 0" class="empty-hint">请先在工作台「项目信息」维护本单位项目</p>
          </aside>
          <div v-if="current" class="project-card">
            <header class="proj-hero">
              <p class="org-line">{{ textOf(current, "col_04") || "未选择项目" }}</p>
              <p class="org-line">对方单位：{{ textOf(current, "col_06") || "—" }}</p>
            </header>
            <section v-for="group in fieldGroups" :key="group.name" class="proj-block">
              <h4>{{ group.name }}</h4>
              <div class="proj-grid">
                <label
                  v-for="col in group.columns"
                  :key="col.key"
                  class="proj-field"
                  :class="{ wide: isWide(col) }"
                >
                  {{ col.label }}
                  <el-select
                    v-if="col.options && col.options.length"
                    :model-value="textOf(current, col.key)"
                    :disabled="!canEdit || !col.editable || Boolean(col.formula)"
                    filterable
                    allow-create
                    default-first-option
                    clearable
                    placeholder="可选手填"
                    @change="(v: unknown) => onText(col.key, v == null ? '' : String(v))"
                  >
                    <el-option v-for="opt in col.options" :key="opt" :label="opt" :value="opt" />
                  </el-select>
                  <el-input
                    v-else-if="fieldKind(col.input) === 'number'"
                    :model-value="textOf(current, col.key)"
                    :disabled="!canEdit || !col.editable || Boolean(col.formula)"
                    type="number"
                    @update:model-value="(v: string) => onNumber(col.key, v)"
                  />
                  <el-date-picker
                    v-else-if="fieldKind(col.input) === 'date'"
                    :model-value="textOf(current, col.key)"
                    :disabled="!canEdit || !col.editable || Boolean(col.formula)"
                    type="date"
                    value-format="YYYY-MM-DD"
                    placeholder="选择日期"
                    @update:model-value="(v: unknown) => onText(col.key, v == null ? '' : String(v))"
                  />
                  <el-input
                    v-else
                    :model-value="textOf(current, col.key)"
                    :disabled="!canEdit || !col.editable || Boolean(col.formula)"
                    type="textarea"
                    :autosize="isWide(col) ? { minRows: 2, maxRows: 6 } : { minRows: 1, maxRows: 3 }"
                    @update:model-value="(v: string) => onText(col.key, v)"
                  />
                </label>
              </div>
            </section>
          </div>
          <p v-else class="catalog-hint" style="padding: 24px">左侧选择一个项目后填写工单字段。</p>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElTree } from "element-plus";
import { fetchOrgTree } from "../../api";
import {
  calculateFormSheet,
  fetchFormSheet,
  fetchTemplateByCode,
  saveFormSheet,
  type FormColumn,
  type FormSchema,
} from "../../formApi";
import type { LoginUser, OrgNode, SheetRow } from "../../types";

const TICKET_CODE = "CLEANUP_TICKET";

const router = useRouter();
const user = ref<LoginUser | null>(null);
const tree = ref<OrgNode[]>([]);
const treeRef = ref<InstanceType<typeof ElTree>>();
const filter = ref("");
const templateId = ref<number>();
const yearText = ref("2026");
const currentOrgId = ref<number>(1);
const currentName = ref("请选择单位");
const currentFillable = ref(false);
const rows = ref<SheetRow[]>([]);
const selectedIndex = ref(0);
const schema = ref<FormSchema | null>(null);

const year = computed(() => Number(yearText.value));
const listed = computed(() =>
  rows.value
    .map((row, index) => ({ row, index }))
    .filter((item) => item.row.kind !== "TOTAL"),
);
const current = computed(() => rows.value[selectedIndex.value] ?? null);
const canEdit = computed(() => {
  if (!user.value || !templateId.value || !currentFillable.value) {
    return false;
  }
  return user.value.fullAccess || currentOrgId.value === user.value.orgId;
});
const title = computed(() => `清理工单 · ${currentName.value} · ${year.value}年`);
const fieldGroups = computed(() => {
  const groups: { name: string; columns: FormColumn[] }[] = [];
  for (const col of schema.value?.columns ?? []) {
    if (col.key === "col_01") {
      continue;
    }
    const name = col.group || "基础";
    const last = groups[groups.length - 1];
    if (last && last.name === name) {
      last.columns.push(col);
    } else {
      groups.push({ name, columns: [col] });
    }
  }
  return groups;
});

onMounted(async () => {
  const raw = sessionStorage.getItem("user");
  if (!raw) {
    await router.push("/login");
    return;
  }
  user.value = JSON.parse(raw) as LoginUser;
  tree.value = await fetchOrgTree();
  const first = findFillable(tree.value, user.value);
  if (first) {
    currentOrgId.value = first.id;
    currentName.value = first.name;
    currentFillable.value = first.fillable;
  }
  try {
    const tpl = await fetchTemplateByCode(TICKET_CODE);
    templateId.value = tpl.id;
    schema.value = tpl.schema;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法打开清理工单模板");
    return;
  }
  await reloadSheet();
});

watch(filter, (value) => {
  treeRef.value?.filter(value);
});

function fieldKind(input: FormColumn["input"]): "text" | "number" | "date" {
  switch (input) {
    case "text":
      return "text";
    case "number":
      return "number";
    case "date":
      return "date";
    default: {
      const neverInput: never = input;
      return neverInput;
    }
  }
}

function isWide(col: FormColumn): boolean {
  return col.label.includes("原因") || col.label.includes("方案") || col.label.includes("备注");
}

function textOf(row: SheetRow | null | undefined, key: string): string {
  const value = row?.[key];
  if (value === null || value === undefined) {
    return "";
  }
  return String(value);
}

function patchCurrent(key: string, value: unknown): void {
  const i = selectedIndex.value;
  if (i < 0 || !rows.value[i] || rows.value[i].kind === "TOTAL") {
    return;
  }
  rows.value = rows.value.map((row, idx) => (idx === i ? { ...row, [key]: value } : row));
}

function onText(key: string, value: string): void {
  patchCurrent(key, value);
}

function onNumber(key: string, raw: unknown): void {
  if (raw === "" || raw === null || raw === undefined) {
    patchCurrent(key, null);
    return;
  }
  patchCurrent(key, Number(raw));
}

function filterNode(value: string, data: { name?: string }): boolean {
  if (!value) {
    return true;
  }
  return (data.name ?? "").includes(value);
}

function findFillable(nodes: OrgNode[], login: LoginUser): OrgNode | null {
  for (const node of nodes) {
    if (node.fillable && (login.fullAccess || node.id === login.orgId)) {
      return node;
    }
    const child = findFillable(node.children ?? [], login);
    if (child) {
      return child;
    }
  }
  return null;
}

function onNode(data: OrgNode): void {
  if (!data.fillable) {
    if (data.nodeType === "LEAF") {
      ElMessage.info("该节点非独立填报单位，请选择上级可填报单位。");
    }
    return;
  }
  currentOrgId.value = data.id;
  currentName.value = data.name;
  currentFillable.value = true;
  void reloadSheet();
}

async function reloadSheet(): Promise<void> {
  if (!templateId.value || !currentOrgId.value) {
    return;
  }
  try {
    const data = await fetchFormSheet(templateId.value, year.value, 0, currentOrgId.value);
    schema.value = data.schema;
    rows.value = data.rows ?? [];
    const firstData = rows.value.findIndex((row) => row.kind !== "TOTAL");
    selectedIndex.value = firstData >= 0 ? firstData : 0;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "无法打开清理工单");
  }
}

async function onSave(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    const data = await saveFormSheet({
      templateId: templateId.value,
      year: year.value,
      month: 0,
      orgId: currentOrgId.value,
      rows: rows.value,
    });
    rows.value = data.rows;
    const firstData = rows.value.findIndex((row) => row.kind !== "TOTAL");
    if (rows.value[selectedIndex.value]?.kind === "TOTAL" || selectedIndex.value >= rows.value.length) {
      selectedIndex.value = firstData >= 0 ? firstData : 0;
    }
    ElMessage.success("已保存");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "保存失败");
  }
}

async function onCalc(): Promise<void> {
  if (!templateId.value) {
    return;
  }
  try {
    const data = await calculateFormSheet({
      templateId: templateId.value,
      year: year.value,
      month: 0,
      orgId: currentOrgId.value,
      rows: rows.value,
    });
    rows.value = data.rows;
    ElMessage.success("已按模板公式计算");
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "计算失败");
  }
}
</script>
