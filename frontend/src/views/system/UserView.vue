<template>
  <section class="sys-page">
    <div class="sys-split">
    <aside class="dept-tree-card">
      <el-input v-model="deptFilter" clearable placeholder="搜索部门" />
      <el-tree
        ref="treeRef"
        :data="tree"
        :props="{ label: 'deptName', children: 'children' }"
        :filter-node-method="filterDept"
        node-key="deptId"
        highlight-current
        default-expand-all
        @node-click="onDept"
      />
    </aside>
    <div class="sys-main">
      <form class="search-panel" @submit.prevent="onSearch">
        <el-form :inline="true">
          <el-form-item label="账号">
            <el-input v-model="userName" clearable />
          </el-form-item>
          <el-form-item label="姓名">
            <el-input v-model="nickName" clearable />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" native-type="submit">搜索</el-button>
            <el-button @click="resetSearch">重置</el-button>
          </el-form-item>
        </el-form>
      </form>
      <div class="action-bar">
        <el-button v-hasPermi="['system:user:add']" type="primary" @click="openAdd">新增</el-button>
      </div>
      <div class="sys-table-card">
        <el-table v-loading="loading" :data="pagedRows" height="100%" empty-text="暂无用户">
          <el-table-column prop="userName" label="账号" width="140" />
          <el-table-column prop="nickName" label="姓名" width="140" />
          <el-table-column prop="deptName" label="部门" min-width="160" />
          <el-table-column prop="roleName" label="角色" width="120" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-switch
                :model-value="row.status === '0'"
                :disabled="row.userId === 1"
                @change="(on: boolean) => onStatus(row, on)"
              />
            </template>
          </el-table-column>
          <el-table-column prop="loginIp" label="最后登录IP" width="140" />
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <div class="table-row-actions">
                <el-tooltip content="修改">
                  <el-button v-hasPermi="['system:user:edit']" link type="primary" :icon="Edit" aria-label="修改" @click="openEdit(row)" />
                </el-tooltip>
                <el-tooltip content="重置密码">
                  <el-button v-hasPermi="['system:user:resetPwd']" link type="primary" :icon="RefreshRight" aria-label="重置密码" @click="onReset(row)" />
                </el-tooltip>
                <el-tooltip content="删除">
                  <el-button v-hasPermi="['system:user:remove']" link type="danger" :icon="Delete" aria-label="删除" :disabled="row.userId === 1" @click="onRemove(row)" />
                </el-tooltip>
              </div>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          layout="total, prev, pager, next"
          :total="filtered.length"
        />
      </div>
    </div>
    </div>
    <el-dialog v-model="visible" :title="form.userId ? '修改用户' : '新增用户'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="账号" prop="userName">
          <el-input v-model="form.userName" :disabled="!!form.userId" />
        </el-form-item>
        <el-form-item label="姓名" prop="nickName">
          <el-input v-model="form.nickName" />
        </el-form-item>
        <el-form-item v-if="!form.userId" label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="部门" prop="deptId">
          <el-tree-select
            v-model="form.deptId"
            :data="tree"
            :props="{ value: 'deptId', label: 'deptName', children: 'children' }"
            check-strictly
          />
        </el-form-item>
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="form.roleId" style="width: 100%">
            <el-option v-for="role in roles" :key="role.roleId" :label="role.roleName" :value="role.roleId" />
          </el-select>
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
import { computed, onMounted, ref, watch } from "vue";
import type { FormInstance, FormRules } from "element-plus";
import { ElMessage, ElMessageBox, ElTree } from "element-plus";
import { Delete, Edit, RefreshRight } from "@element-plus/icons-vue";
import {
  addUser,
  getUser,
  listUser,
  removeUser,
  resetUserPwd,
  treeDept,
  updateUser,
  type SysDept,
  type SysRole,
  type SysUserRow,
} from "../../systemApi";

const loading = ref(false);
const allRows = ref<SysUserRow[]>([]);
const tree = ref<SysDept[]>([]);
const roles = ref<SysRole[]>([]);
const userName = ref("");
const nickName = ref("");
const deptId = ref<number | undefined>(undefined);
const deptFilter = ref("");
const visible = ref(false);
const page = ref(1);
const pageSize = ref(10);
const formRef = ref<FormInstance>();
const treeRef = ref<InstanceType<typeof ElTree>>();
const form = ref<Record<string, unknown>>({ status: "0" });

const rules = computed<FormRules>(() => {
  const base: FormRules = {
    userName: [{ required: true, message: "请输入账号", trigger: "blur" }],
    nickName: [{ required: true, message: "请输入姓名", trigger: "blur" }],
    deptId: [{ required: true, message: "请选择部门", trigger: "change" }],
    roleId: [{ required: true, message: "请选择角色", trigger: "change" }],
  };
  if (!form.value.userId) {
    base.password = [
      { required: true, message: "请输入密码", trigger: "blur" },
      { min: 8, message: "密码至少 8 位", trigger: "blur" },
    ];
  }
  return base;
});

const filtered = computed(() => allRows.value);
const pagedRows = computed(() => {
  const start = (page.value - 1) * pageSize.value;
  return filtered.value.slice(start, start + pageSize.value);
});

onMounted(() => {
  void load();
  void treeDept().then((data) => {
    tree.value = data;
  });
  void getUser(0).then((data) => {
    roles.value = data.roles;
  });
});

watch(deptFilter, (value) => {
  treeRef.value?.filter(value);
});

function filterDept(value: string, data: { deptName?: string }): boolean {
  if (!value) {
    return true;
  }
  return (data.deptName ?? "").includes(value);
}

function onDept(node: SysDept): void {
  deptId.value = node.deptId;
  page.value = 1;
  void load();
}

function resetSearch(): void {
  userName.value = "";
  nickName.value = "";
  deptId.value = undefined;
  page.value = 1;
  void load();
}

function onSearch(): void {
  page.value = 1;
  void load();
}

async function load(): Promise<void> {
  loading.value = true;
  try {
    const data = await listUser({
      userName: userName.value || undefined,
      nickName: nickName.value || undefined,
      deptId: deptId.value,
    });
    allRows.value = data.rows;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "查询失败");
  } finally {
    loading.value = false;
  }
}

function openAdd(): void {
  form.value = { status: "0", password: "", deptId: deptId.value };
  visible.value = true;
}

function openEdit(row: SysUserRow): void {
  form.value = { ...row };
  visible.value = true;
}

async function onSave(): Promise<void> {
  try {
    await formRef.value?.validate();
    if (form.value.userId) {
      await updateUser(form.value);
    } else {
      await addUser(form.value);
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

async function onStatus(row: SysUserRow, on: boolean): Promise<void> {
  try {
    await updateUser({
      userId: row.userId,
      deptId: row.deptId,
      userName: row.userName,
      nickName: row.nickName,
      roleId: row.roleId,
      status: on ? "0" : "1",
    });
    ElMessage.success(on ? "已启用" : "已停用");
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "更新失败");
  }
}

async function onReset(row: SysUserRow): Promise<void> {
  try {
    const { value } = await ElMessageBox.prompt(`重置 ${row.userName} 的密码（至少 8 位）`, "重置密码", {
      inputPattern: /.{8,}/,
      inputErrorMessage: "密码至少 8 位",
    });
    await resetUserPwd(row.userId, String(value));
    ElMessage.success("已重置，该账号需重新登录");
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}

async function onRemove(row: SysUserRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除用户「${row.nickName}」？`, "删除");
    await removeUser(row.userId);
    ElMessage.success("已删除");
    await load();
  } catch (e) {
    if (e instanceof Error && e.message && e.message !== "cancel") {
      ElMessage.error(e.message);
    }
  }
}
</script>
