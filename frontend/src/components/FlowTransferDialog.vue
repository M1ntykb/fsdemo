<template>
  <el-dialog v-model="open" title="转交" width="420px" append-to-body>
    <p v-if="loaded && people.length === 0" class="catalog-hint">没有可转交的人</p>
    <el-form v-else label-position="top">
      <el-form-item label="转交给">
        <el-select v-model="toUsername" placeholder="选择办理人" style="width: 100%">
          <el-option v-for="person in people" :key="person.username" :label="person.displayName" :value="person.username" />
        </el-select>
      </el-form-item>
      <el-form-item label="说明">
        <el-input v-model="comment" type="textarea" maxlength="200" placeholder="选填" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :loading="sending" :disabled="!loaded || people.length === 0" @click="confirm">转交</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { fetchFlowBoard, fetchFlowCandidates, transferFlow, type FlowKind, type FlowExpectation } from "../api";

const open = defineModel<boolean>({ required: true });

const props = defineProps<{
  flow: FlowKind;
  year: number;
  month: number;
  orgId: number;
}>();

const emit = defineEmits<{ done: [] }>();

const expected = ref<FlowExpectation | null>(null);
const people = ref<{ username: string; displayName: string }[]>([]);
const toUsername = ref("");
const comment = ref("");
const sending = ref(false);
const loaded = ref(false);

watch(open, (value) => {
  if (!value) {
    return;
  }
  toUsername.value = "";
  comment.value = "";
  loaded.value = false;
  void loadPeople();
});

async function loadPeople(): Promise<void> {
  try {
    const board = await fetchFlowBoard(props.flow, props.year, props.month, props.orgId);
    if (board.instanceId == null || board.taskId == null || board.version == null) throw new Error("当前没有待办申请");
    expected.value = { instanceId: board.instanceId, taskId: board.taskId, version: board.version };
    people.value = await fetchFlowCandidates(props.flow, props.year, props.month, props.orgId);
  } catch (error) {
    people.value = [];
    ElMessage.error(error instanceof Error ? error.message : "加载失败");
  } finally {
    loaded.value = true;
  }
}

async function confirm(): Promise<void> {
  if (!toUsername.value) {
    ElMessage.warning("请选择转交人");
    return;
  }
  sending.value = true;
  try {
    if (!expected.value) throw new Error("请刷新审批详情后再转交");
    await transferFlow(props.flow, props.year, props.month, props.orgId, toUsername.value, comment.value, expected.value);
    ElMessage.success("已转交");
    open.value = false;
    emit("done");
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "转交失败");
  } finally {
    sending.value = false;
  }
}
</script>
