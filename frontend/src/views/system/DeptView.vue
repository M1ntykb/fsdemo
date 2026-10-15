<template>
  <section class="sys-page">
    <form class="search-panel" @submit.prevent="load">
      <el-form :inline="true">
        <el-form-item label="部门名称">
          <el-input v-model="deptName" clearable placeholder="部门名称" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="status" clearable placeholder="部门状态" style="width: 140px">
            <el-option label="正常" value="0" />
            <el-option label="停用" value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit">搜索</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </form>
    <div class="action-bar">
      <el-button v-hasPermi="['system:dept:add']" type="primary" @click="openAdd(0)">新增</el-button>
    </div>
    <div class="sys-table-card">
      <el-table v-loading="loading" :data="rows" row-key="deptId" default-expand-all height="100%" empty-text="暂无部门">
        <el-table-column prop="deptName" label="部门名称" min-width="220" />
        <el-table-column prop="deptCategory" label="类别" width="100" />
        <el-table-column prop="orderNum" label="排序" width="80" />
        <el-table-column label="填报叶子" width="90">
          <template #default="{ row }">{{ row.fillable === 1 ? "是" : "否" }}</template>
        </el-table-column>
        <el-table-column prop="region" label="区域" width="100" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === '1' ? 'info' : 'success'" size="small">{{ row.status === "1" ? "停用" : "正常" }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <div class="table-row-actions">
              <el-tooltip content="修改">
                <el-button v-hasPermi="['system:dept:edit']" link type="primary" :icon="Edit" aria-label="修改" @click="openEdit(row)" />
              </el-tooltip>
              <el-tooltip content="新增下级">
                <el-button v-hasPermi="['system:dept:add']" link type="primary" :icon="Plus" aria-label="新增下级" @click="openAdd(row.deptId as number)" />
              </el-tooltip>
              <el-tooltip content="删除">
                <el-button v-hasPermi="['system:dept:remove']" link type="danger" :icon="Delete" aria-label="删除" @click="onRemove(row)" />
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-dialog v-model="visible" :title="form.deptId ? '修改部门' : '新增部门'" width="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item v-if="form.parentId !== 0" label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="tree"
            :props="{ value: 'deptId', label: 'deptName', children: 'children' }"
            check-strictly
            clearable
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" />
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="form.deptCategory" style="width: 100%">
            <el-option label="分组" value="FOLDER" />
            <el-option label="机关" value="HQ" />
            <el-option label="填报单位" value="LEAF" />
          </el-select>
        </el-form-item>
        <el-form-item label="显示排序">
          <el-input-number v-model="form.orderNum" :min="0" />
        </el-form-item>
        <el-form-item label="区域">
          <el-select v-model="form.region" style="width: 100%">
            <el-option label="无" value="NONE" />
            <el-option label="国内" value="DOMESTIC" />
            <el-option label="国外" value="OVERSEAS" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="可填明细">
          <el-switch v-model="form.fillable" :active-value="1" :inactive-value="0" />
        <p class="catalog-hint">国外项目部类节点应关闭可填。填报归上级可填报单位。明细覆盖项目台账仍只有 10 个合同字段。</p>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="0">正常</el-radio>
            <el-radio value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="onSave">确定</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import type { FormInstance, FormRules } from "element-plus";
import { ElMessage, ElMessageBox } from "element-plus";
import { Delete, Edit, Plus } from "@element-plus/icons-vue";
import { addDept, listDept, removeDept, treeDept, updateDept, type SysDept } from "../../systemApi";

const loading = ref(false);
const rows = ref<SysDept[]>([]);
const tree = ref<SysDept[]>([]);
const deptName = ref("");
const status = ref("");
const visible = ref(false);
const formRef = ref<FormInstance>();
const form = ref<SysDept>({ deptName: "", parentId: 0, orderNum: 0, status: "0", fillable: 0, region: "NONE", deptCategory: "FOLDER" });
const rules: FormRules = {
  deptName: [{ required: true, message: "请输入部门名称", trigger: "blur" }],
};

onMounted(() => {
  void load();
});

async function load(): Promise<void> {
  loading.value = true;
  try {
    const list = await listDept({ deptName: deptName.value || undefined, status: status.value || undefined });
    rows.value = nest(list);
    tree.value = await treeDept();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "查询失败");
  } finally {
    loading.value = false;
  }
}

function nest(list: SysDept[]): SysDept[] {
  const map = new Map<number, SysDept>();
  list.forEach((item) => {
    map.set(item.deptId as number, { ...item, children: [] });
  });
  const roots: SysDept[] = [];
  map.forEach((item) => {
    const parent = item.parentId ? map.get(item.parentId) : undefined;
    if (parent) {
      parent.children = parent.children ?? [];
      parent.children.push(item);
    } else {
      roots.push(item);
    }
  });
  return roots;
}

function reset(): void {
  deptName.value = "";
  status.value = "";
  void load();
}

function openAdd(parentId: number): void {
  form.value = {
    deptName: "",
    parentId,
    orderNum: 0,
    status: "0",
    fillable: 0,
    region: "NONE",
    deptCategory: parentId === 0 ? "FOLDER" : "LEAF",
  };
  visible.value = true;
}

function openEdit(row: SysDept): void {
  form.value = { ...row, children: undefined };
  visible.value = true;
}

async function onSave(): Promise<void> {
  try {
    await formRef.value?.validate();
    if (form.value.deptId) {
      await updateDept(form.value);
    } else {
      await addDept(form.value);
    }
    visible.value = false;
    ElMessage.success("已保存");
    await load();
  } catch (e) {
    if (e instanceof Error && e.message) {
      ElMessage.error(e.message);
    }
  }
}

async function onRemove(row: SysDept): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除部门「${row.deptName}」？`, "删除");
    await removeDept(row.deptId as number);
    ElMessage.success("已删除");
    await load();
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}
</script>
