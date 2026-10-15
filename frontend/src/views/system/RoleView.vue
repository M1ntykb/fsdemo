<template>
  <section class="sys-page">
    <form class="search-panel" @submit.prevent="onSearch">
      <el-form :inline="true">
        <el-form-item label="角色名称">
          <el-input v-model="roleName" clearable />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>
    </form>
    <div class="action-bar">
      <el-button v-hasPermi="['system:role:add']" type="primary" @click="openAdd">新增</el-button>
    </div>
    <div class="sys-table-card">
      <el-table v-loading="loading" :data="pagedRows" height="100%" empty-text="暂无角色">
        <el-table-column prop="roleName" label="角色名称" width="140" />
        <el-table-column prop="roleKey" label="权限字符" width="180" />
        <el-table-column label="数据范围" width="140">
          <template #default="{ row }">{{ row.dataScope === "3" ? "本部门" : "全部" }}</template>
        </el-table-column>
        <el-table-column prop="roleSort" label="排序" width="80" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === '1' ? 'info' : 'success'" size="small">{{ row.status === "1" ? "停用" : "正常" }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="200" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <div class="table-row-actions">
              <el-tooltip content="修改">
                <el-button v-hasPermi="['system:role:edit']" link type="primary" :icon="Edit" aria-label="修改" @click="openEdit(row)" />
              </el-tooltip>
              <el-tooltip content="删除">
                <el-button v-hasPermi="['system:role:remove']" link type="danger" :icon="Delete" aria-label="删除" :disabled="(row.roleId ?? 0) <= 9" @click="onRemove(row)" />
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        layout="total, prev, pager, next"
        :total="rows.length"
      />
    </div>
    <el-dialog v-model="visible" :title="form.roleId ? '修改角色' : '新增角色'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" />
        </el-form-item>
        <el-form-item label="权限字符" prop="roleKey">
          <el-select v-model="form.roleKey" :disabled="!!form.roleId" style="width: 100%">
            <el-option label="出纳" value="CASHIER" />
            <el-option label="综合员" value="COMPREHENSIVE" />
            <el-option label="项目运营中心专员" value="OPS_SPECIALIST" />
            <el-option label="部门经理" value="DEPT_MANAGER" />
            <el-option label="会计" value="ACCOUNTANT" />
            <el-option label="主任助理" value="DIRECTOR_ASSISTANT" />
            <el-option label="副主任" value="DEPUTY_DIRECTOR" />
            <el-option label="主任" value="DIRECTOR" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.roleSort" :min="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" />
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
import { computed, onMounted, ref } from "vue";
import type { FormInstance, FormRules } from "element-plus";
import { ElMessage, ElMessageBox } from "element-plus";
import { Delete, Edit } from "@element-plus/icons-vue";
import { addRole, listRole, removeRole, updateRole, type SysRole } from "../../systemApi";

const loading = ref(false);
const rows = ref<SysRole[]>([]);
const roleName = ref("");
const visible = ref(false);
const page = ref(1);
const pageSize = ref(10);
const formRef = ref<FormInstance>();
const form = ref<SysRole>({ roleName: "", roleKey: "CASHIER", roleSort: 99, status: "0" });
const rules: FormRules = {
  roleName: [{ required: true, message: "请输入角色名称", trigger: "blur" }],
  roleKey: [{ required: true, message: "请选择权限字符", trigger: "change" }],
};

const pagedRows = computed(() => {
  const start = (page.value - 1) * pageSize.value;
  return rows.value.slice(start, start + pageSize.value);
});

onMounted(() => {
  void load();
});

function onSearch(): void {
  page.value = 1;
  void load();
}

function resetSearch(): void {
  roleName.value = "";
  page.value = 1;
  void load();
}

async function load(): Promise<void> {
  loading.value = true;
  try {
    const data = await listRole({ roleName: roleName.value || undefined });
    rows.value = data.rows;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "查询失败");
  } finally {
    loading.value = false;
  }
}

function openAdd(): void {
  form.value = { roleName: "", roleKey: "CASHIER", roleSort: 99, status: "0" };
  visible.value = true;
}

function openEdit(row: SysRole): void {
  form.value = { ...row };
  visible.value = true;
}

async function onSave(): Promise<void> {
  try {
    await formRef.value?.validate();
    if (form.value.roleId) {
      await updateRole(form.value);
    } else {
      await addRole(form.value);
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

async function onRemove(row: SysRole): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除角色「${row.roleName}」？`, "删除");
    await removeRole(row.roleId as number);
    ElMessage.success("已删除");
    await load();
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}
</script>
