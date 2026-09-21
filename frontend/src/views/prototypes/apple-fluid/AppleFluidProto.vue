<template>
  <!-- 方案 A · Apple 流体风原型：仅 /prototypes/apple-fluid，不进侧栏，不影响现网 -->
  <div class="af-root">
    <div class="af-switch">
      <button :class="{ on: view === 'login' }" @click="setView('login')">登录页</button>
      <button :class="{ on: view === 'shell' }" @click="setView('shell')">主框架</button>
    </div>

    <!-- ========== 登录页 ========== -->
    <section v-if="view === 'login'" class="af-login">
      <div class="af-login-card af-reveal">
        <div class="af-logo-mark">测</div>
        <h1>未结算收入填报</h1>
        <p class="sub">内部月度测算台账 · 示例环境</p>
        <el-form class="af-login-form" @submit.prevent="enterShell">
          <el-form-item label="账号">
            <el-input v-model="username" class="af-field" placeholder="请输入账号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="password" class="af-field" type="password" show-password placeholder="请输入密码" />
          </el-form-item>
          <el-button class="af-btn af-submit" native-type="submit">登 录</el-button>
        </el-form>
        <p class="af-note">内测环境 · 账号由管理员分配（原型演示，点登录直接进主框架）</p>
      </div>
    </section>

    <!-- ========== 主框架 ========== -->
    <section v-else class="af-shell">
      <aside class="af-side">
        <div class="af-side-brand">
          <div class="af-logo-mark sm">测</div>
          <div><b>fsdemo 台账</b><span>月度测算 · 内测</span></div>
        </div>
        <div class="af-nav-label">填报</div>
        <button v-for="item in navMain" :key="item.label" class="af-nav-item" :class="{ on: item.label === '填报工作台' }">
          <span class="af-ico" v-html="item.icon"></span>{{ item.label }}
        </button>
        <div class="af-nav-label">系统管理</div>
        <button v-for="item in navAdmin" :key="item.label" class="af-nav-item">
          <span class="af-ico" v-html="item.icon"></span>{{ item.label }}
        </button>
      </aside>

      <div class="af-main">
        <div class="af-topbar">
          <span class="crumb">填报工作台</span>
          <span class="dept">示例填报单位甲</span>
          <span class="af-user-chip"><span class="af-avatar">会</span>示例会计</span>
        </div>

        <div class="af-content">
          <div class="af-greet af-reveal">
            <h1>下午好，示例会计</h1>
            <p>2026 年 9 月账期 · 示例填报单位甲 · 数据全部虚构</p>
          </div>

          <div class="af-stats">
            <div class="af-glass af-stat af-reveal af-d1">
              <div class="label">本月明细行数</div>
              <div class="value num">12</div>
              <div class="foot">较上月 <b>+2</b></div>
            </div>
            <div class="af-glass af-stat af-reveal af-d2">
              <div class="label">待核对项目</div>
              <div class="value num">3</div>
              <div class="foot">核对列不为零</div>
            </div>
            <div class="af-glass af-stat af-reveal af-d3">
              <div class="label">示例未结算余额</div>
              <div class="value num">20 <span class="unit">万元</span></div>
              <div class="foot">虚构口径，仅演示</div>
            </div>
          </div>

          <div class="af-glass af-search af-reveal af-d4">
            <div class="af-search-field">
              <label>账期</label>
              <el-select v-model="period" class="af-field sm" :teleported="false">
                <el-option label="2026-09" value="2026-09" />
                <el-option label="2026-08" value="2026-08" />
              </el-select>
            </div>
            <div class="af-search-field">
              <label>填报单位</label>
              <el-select v-model="org" class="af-field sm" :teleported="false">
                <el-option label="示例填报单位甲" value="a" />
                <el-option label="示例填报单位乙" value="b" />
              </el-select>
            </div>
            <el-button class="af-btn af-query">查询</el-button>
          </div>

          <div class="af-glass af-table-card af-reveal af-d4">
            <div class="af-table-head"><h2>本月未结算收入明细</h2><span>共 {{ rows.length }} 行（虚构样例）</span></div>
            <el-table :data="rows" class="af-table">
              <el-table-column prop="idx" label="序号" width="70" />
              <el-table-column prop="party" label="对方单位" min-width="150" />
              <el-table-column prop="project" label="项目名称" min-width="140" />
              <el-table-column prop="amount" label="合同额（万元）" width="130" />
              <el-table-column label="状态" width="120">
                <template #default="{ row }: { row: DemoRow }">
                  <span class="af-pill" :class="row.statusKind">{{ row.status }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>

          <p class="af-foot af-reveal">方案 A · Apple 流体风原型 — 毛玻璃 / 弹簧感动效 / 负字距大字标题（Vue 验证版）</p>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";

type ProtoView = "login" | "shell";
type StatusKind = "brand" | "green" | "amber";
interface DemoRow {
  idx: number;
  party: string;
  project: string;
  amount: number;
  status: string;
  statusKind: StatusKind;
}
interface NavItem {
  label: string;
  icon: string;
}

const view = ref<ProtoView>("login");
const username = ref("");
const password = ref("");
const period = ref("2026-09");
const org = ref("a");

function setView(v: ProtoView): void {
  switch (v) {
    case "login":
    case "shell":
      view.value = v;
      break;
    default: {
      const exhaustive: never = v;
      throw new Error(`未知原型视图: ${String(exhaustive)}`);
    }
  }
}

function enterShell(): void {
  setView("shell");
}

const ico = (paths: string): string =>
  `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">${paths}</svg>`;

const navMain: NavItem[] = [
  { label: "填报工作台", icon: ico('<rect x="3" y="3" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="3" width="7.5" height="7.5" rx="2"/><rect x="3" y="13.5" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="2"/>') },
  { label: "收入清理", icon: ico('<path d="M20 12a8 8 0 1 1-2.34-5.66"/><path d="M20 4v4h-4"/>') },
  { label: "清理工单", icon: ico('<rect x="5" y="3" width="14" height="18" rx="2"/><path d="M9 8h6M9 12h6M9 16h4"/>') },
  { label: "动态表单", icon: ico('<path d="M9 6h11M9 12h11M9 18h11"/><circle cx="4.5" cy="6" r="1.2"/><circle cx="4.5" cy="12" r="1.2"/><circle cx="4.5" cy="18" r="1.2"/>') },
  { label: "历史归档", icon: ico('<rect x="3" y="4" width="18" height="5" rx="1.5"/><path d="M5 9v9a1.5 1.5 0 0 0 1.5 1.5h11A1.5 1.5 0 0 0 19 18V9"/><path d="M10 13h4"/>') },
];
const navAdmin: NavItem[] = [
  { label: "部门管理", icon: ico('<rect x="4" y="3.5" width="16" height="17" rx="1.5"/><path d="M8.5 8h2M13.5 8h2M8.5 12h2M13.5 12h2M10 20.5v-4h4v4"/>') },
  { label: "用户管理", icon: ico('<circle cx="12" cy="8" r="3.5"/><path d="M5 20c1.2-3.2 3.9-5 7-5s5.8 1.8 7 5"/>') },
  { label: "角色管理", icon: ico('<path d="M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z"/>') },
  { label: "在线用户", icon: ico('<circle cx="12" cy="12" r="8.5"/><path d="M7 12h3l1.5-3 2 6 1.5-3h2"/>') },
];

const rows: DemoRow[] = [
  { idx: 1, party: "示例委托单位甲", project: "示例工程一", amount: 10, status: "填报中", statusKind: "brand" },
  { idx: 2, party: "示例委托单位乙", project: "示例工程二", amount: 20, status: "已核对", statusKind: "green" },
  { idx: 3, party: "示例委托单位丙", project: "示例工程三", amount: 10, status: "待提交", statusKind: "amber" },
  { idx: 4, party: "示例委托单位丁", project: "示例工程四", amount: 20, status: "填报中", statusKind: "brand" },
];
</script>

<style scoped>
.af-root {
  --af-brand: #0f4c81;
  --af-brand-2: #1a6bb5;
  --af-ink: #1d1d1f;
  --af-ink-2: #6e6e73;
  --af-ink-3: #8e8e93;
  --af-bg: #f5f5f7;
  --af-glass: rgba(255, 255, 255, 0.72);
  --af-fill: rgba(118, 118, 128, 0.12);
  --af-hairline: rgba(0, 0, 0, 0.06);
  --af-spring: cubic-bezier(0.32, 0.72, 0, 1);
  min-height: 100vh;
  background: var(--af-bg);
  color: var(--af-ink);
  font-size: 14px;
  line-height: 1.5;
}
.num { font-variant-numeric: tabular-nums; }

@keyframes af-rise { from { opacity: 0; transform: translateY(14px); } to { opacity: 1; transform: none; } }
@keyframes af-fade { from { opacity: 0; } to { opacity: 1; } }
.af-reveal { animation: af-rise 0.55s var(--af-spring) both; }
.af-d1 { animation-delay: 0.05s; } .af-d2 { animation-delay: 0.1s; }
.af-d3 { animation-delay: 0.15s; } .af-d4 { animation-delay: 0.2s; }

/* ---------- 原型切换条（不属方案） ---------- */
.af-switch {
  position: fixed; bottom: 22px; left: 50%; transform: translateX(-50%);
  display: flex; gap: 4px; z-index: 60;
  background: rgba(29, 29, 31, 0.82); backdrop-filter: blur(12px);
  padding: 4px; border-radius: 999px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.22);
}
.af-switch button {
  border: 0; background: transparent; color: rgba(255, 255, 255, 0.75);
  font-size: 12px; padding: 6px 14px; border-radius: 999px; cursor: pointer;
  transition: background 150ms ease, color 150ms ease;
}
.af-switch button.on { background: #fff; color: #111; font-weight: 600; }

/* ================= 登录页 ================= */
.af-login {
  min-height: 100vh; display: grid; place-items: center; padding: 32px;
  background:
    radial-gradient(560px 420px at 14% 18%, rgba(26, 107, 181, 0.14), transparent 62%),
    radial-gradient(620px 460px at 86% 82%, rgba(15, 76, 129, 0.11), transparent 60%),
    var(--af-bg);
}
.af-login-card {
  width: min(400px, 100%);
  background: var(--af-glass);
  backdrop-filter: blur(20px) saturate(180%);
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.1);
  padding: 36px;
}
.af-logo-mark {
  width: 52px; height: 52px; border-radius: 14px;
  background: linear-gradient(135deg, var(--af-brand) 0%, var(--af-brand-2) 100%);
  color: #fff; display: grid; place-items: center;
  font-size: 22px; font-weight: 700;
  box-shadow: 0 10px 24px rgba(15, 76, 129, 0.28);
}
.af-logo-mark.sm { width: 30px; height: 30px; border-radius: 9px; font-size: 14px; box-shadow: none; }
.af-login-card h1 { margin-top: 20px; font-size: 26px; font-weight: 700; letter-spacing: -0.02em; line-height: 1.15; }
.af-login-card .sub { margin-top: 6px; color: var(--af-ink-2); font-size: 14px; }
.af-login-form { margin-top: 24px; }
.af-note { margin-top: 18px; text-align: center; font-size: 13px; color: var(--af-ink-3); }

/* Element Plus 覆写：填充式输入框 */
.af-field :deep(.el-input__wrapper) {
  background: var(--af-fill);
  box-shadow: none;
  border-radius: 12px;
  min-height: 46px;
  padding: 0 14px;
  transition: background 150ms ease, box-shadow 150ms ease;
}
.af-field :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 4px rgba(15, 76, 129, 0.18);
}
.af-field.sm :deep(.el-input__wrapper) { min-height: 40px; border-radius: 10px; }
.af-root :deep(.el-form-item__label) { font-size: 13px; font-weight: 500; color: var(--af-ink-2); }

/* Element Plus 覆写：藏青主按钮 */
.af-btn.el-button {
  height: 40px; padding: 0 22px; border: 0; border-radius: 12px;
  background: var(--af-brand); color: #fff; font-weight: 600; font-size: 14px;
  transition: background 150ms ease, transform 100ms ease-out;
}
.af-btn.el-button:hover, .af-btn.el-button:focus { background: var(--af-brand-2); color: #fff; }
.af-btn.el-button:active { transform: scale(0.97); }
.af-submit.el-button { width: 100%; height: 46px; font-size: 15px; }

/* ================= 主框架 ================= */
.af-shell { display: grid; grid-template-columns: 248px 1fr; height: 100vh; }
.af-side {
  background: rgba(246, 246, 248, 0.72);
  backdrop-filter: blur(24px) saturate(180%);
  border-right: 1px solid var(--af-hairline);
  padding: 14px 12px; overflow: auto;
}
.af-side-brand { display: flex; align-items: center; gap: 10px; padding: 4px 10px 14px; }
.af-side-brand b { font-size: 14px; letter-spacing: -0.01em; }
.af-side-brand span { font-size: 11px; color: var(--af-ink-3); display: block; line-height: 1.2; }
.af-nav-label { font-size: 11px; font-weight: 600; color: var(--af-ink-3); padding: 14px 10px 4px; letter-spacing: 0.02em; }
.af-nav-item {
  display: flex; align-items: center; gap: 10px;
  width: 100%; padding: 7px 10px; border: 0; border-radius: 10px;
  background: transparent; color: var(--af-ink); font-size: 14px; text-align: left;
  cursor: pointer; transition: background 150ms ease;
}
.af-ico { display: inline-flex; width: 17px; height: 17px; flex-shrink: 0; }
.af-ico :deep(svg) { width: 17px; height: 17px; }
.af-nav-item:hover { background: rgba(0, 0, 0, 0.04); }
.af-nav-item.on { background: rgba(15, 76, 129, 0.1); color: var(--af-brand); font-weight: 600; }

.af-main { overflow: auto; }
.af-topbar {
  position: sticky; top: 0; z-index: 10;
  display: flex; align-items: center; gap: 12px;
  padding: 12px 28px;
  background: rgba(245, 245, 247, 0.68);
  backdrop-filter: blur(20px) saturate(180%);
}
.af-topbar .crumb { font-size: 15px; font-weight: 600; letter-spacing: -0.01em; }
.af-topbar .dept { font-size: 13px; color: var(--af-ink-2); }
.af-user-chip {
  margin-left: auto; display: flex; align-items: center; gap: 9px;
  padding: 5px 12px 5px 5px; border-radius: 999px;
  background: rgba(255, 255, 255, 0.66); border: 1px solid var(--af-hairline);
  font-size: 13px;
}
.af-avatar {
  width: 26px; height: 26px; border-radius: 50%;
  background: linear-gradient(135deg, var(--af-brand), var(--af-brand-2));
  color: #fff; display: grid; place-items: center; font-size: 12px; font-weight: 600;
}

.af-content { max-width: 1060px; margin: 0 auto; padding: 30px 28px 96px; display: grid; gap: 18px; }
.af-greet h1 { font-size: 26px; font-weight: 700; letter-spacing: -0.02em; }
.af-greet p { margin-top: 4px; color: var(--af-ink-2); font-size: 14px; }

.af-glass {
  background: var(--af-glass);
  backdrop-filter: blur(20px) saturate(180%);
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 20px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.06);
}
.af-stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.af-stat { padding: 20px 22px; }
.af-stat .label { font-size: 13px; color: var(--af-ink-2); }
.af-stat .value { margin-top: 6px; font-size: 32px; font-weight: 700; letter-spacing: -0.02em; line-height: 1.1; }
.af-stat .value .unit { font-size: 14px; font-weight: 500; color: var(--af-ink-2); }
.af-stat .foot { margin-top: 6px; font-size: 12px; color: var(--af-ink-3); }
.af-stat .foot b { color: var(--af-brand); font-weight: 600; }

.af-search { padding: 16px 18px; display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; }
.af-search-field label { display: block; font-size: 13px; font-weight: 500; color: var(--af-ink-2); margin-bottom: 5px; }
.af-search-field .af-field { width: 168px; }

.af-table-card { overflow: hidden; }
.af-table-head { display: flex; align-items: baseline; gap: 10px; padding: 16px 20px 10px; }
.af-table-head h2 { font-size: 16px; font-weight: 600; letter-spacing: -0.01em; }
.af-table-head span { font-size: 12px; color: var(--af-ink-3); }
.af-table :deep(.el-table) {
  --el-table-border-color: transparent;
  --el-table-header-bg-color: transparent;
  --el-table-header-text-color: var(--af-ink-2);
  --el-table-row-hover-bg-color: rgba(0, 0, 0, 0.025);
  --el-table-tr-bg-color: transparent;
  background: transparent;
}
.af-table :deep(.el-table__inner-wrapper::before) { display: none; }
.af-table :deep(.el-table th.el-table__cell) { font-size: 12px; font-weight: 500; border-bottom: 1px solid var(--af-hairline); }
.af-table :deep(.el-table td.el-table__cell) { border-bottom: 1px solid var(--af-hairline); }
.af-pill { display: inline-block; padding: 3px 10px; border-radius: 999px; font-size: 12px; font-weight: 500; }
.af-pill.brand { background: rgba(15, 76, 129, 0.1); color: var(--af-brand); }
.af-pill.green { background: rgba(16, 185, 129, 0.12); color: #0b8a5f; }
.af-pill.amber { background: rgba(245, 158, 11, 0.13); color: #92600a; }
.af-foot { text-align: center; font-size: 12px; color: var(--af-ink-3); padding-top: 4px; }

@media (prefers-reduced-motion: reduce) {
  .af-reveal { animation: af-fade 0.2s ease-out both; }
  .af-btn.el-button:active { transform: none; }
}
</style>
