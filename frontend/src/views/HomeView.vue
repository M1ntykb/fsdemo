<template>
  <div class="home-board fs-fade-in">
    <div class="meta print-hide">
      <el-tag type="primary">财务工作台</el-tag>
      <el-date-picker v-model="period" type="month" format="YYYY年MM月" value-format="YYYY-MM" @change="reload" />
    </div>
    <div class="home-cards">
      <article v-for="card in cards" :key="card.code" class="home-card">
        <h2>{{ card.title }}</h2>
        <p>{{ card.detail }}</p>
        <ul v-if="card.items.length">
          <li v-for="item in card.items" :key="`${card.code}-${item.orgId}-${item.month ?? 0}`">
            <button type="button" @click="openItem(item)">
              {{ periodText(item) }} · {{ item.orgName }}<template v-if="item.nodeLabel"> · {{ item.nodeLabel }}</template><template v-if="item.comment"> · {{ item.comment }}</template>
            </button>
          </li>
        </ul>
        <button v-else-if="card.code === 'mine'" type="button" class="home-link" @click="openSheet(card.orgId)">本月月度明细</button>
        <button v-else-if="card.code === 'year'" type="button" class="home-link" @click="openYear">打开年度考核</button>
      </article>
    </div>
    <section class="home-log">
      <h2>最近操作</h2>
      <p v-if="logs.length === 0" class="catalog-hint">还没有操作记录</p>
      <ul v-else>
        <li v-for="row in logs" :key="row.id">
          <span>{{ row.createdAt?.replace("T", " ").slice(0, 16) }}</span>
          <span>{{ row.username }}</span>
          <span>{{ actionLabel(row.action) }}</span>
          <span>{{ row.summary }}</span>
        </li>
      </ul>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { fetchHome, type HomeCard, type HomeCardItem, type OperLogItem } from "../homeApi";

const router = useRouter();
const now = new Date();
const period = ref(`${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}`);
const cards = ref<HomeCard[]>([]);
const logs = ref<OperLogItem[]>([]);

const year = computed(() => Number(period.value.slice(0, 4)));
const month = computed(() => Number(period.value.slice(5, 7)));

onMounted(() => {
  void reload();
});

async function reload(): Promise<void> {
  try {
    const view = await fetchHome(year.value, month.value);
    cards.value = view.cards;
    logs.value = view.logs;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : "加载失败");
  }
}

function openSheet(orgId?: number): void {
  void router.push({
    path: "/month/workbench",
    query: { period: period.value, orgId: orgId == null ? "" : String(orgId), kind: "DETAIL" },
  });
}

function openItem(item: HomeCardItem): void {
  if (!item.month) {
    void router.push({ path: "/perf/rollup", query: item.year ? { year: String(item.year) } : {} });
    return;
  }
  const monthText = String(item.month).padStart(2, "0");
  void router.push({
    path: "/month/workbench",
    query: {
      period: `${item.year ?? year.value}-${monthText}`,
      orgId: String(item.orgId),
      kind: "DETAIL",
    },
  });
}

function periodText(item: HomeCardItem): string {
  if (item.year && !item.month) {
    return `${item.year}年考核`;
  }
  if (item.month) {
    return `${item.year ?? year.value}年${item.month}月`;
  }
  return `${year.value}年${month.value}月`;
}

function openYear(): void {
  void router.push("/perf/assess");
}

function actionLabel(action: string): string {
  switch (action) {
    case "LOGIN_FAIL":
      return "登录失败";
    case "SAVE":
      return "保存";
    case "IMPORT":
      return "导入";
    case "SUBMIT":
      return "提交";
    case "RETURN":
      return "退回";
    case "LOCK":
      return "锁定";
    case "TEMPLATE":
      return "改模板";
    default:
      return action;
  }
}
</script>
