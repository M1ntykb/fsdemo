# 未结算收入明细填报 — 后续工作材料

新会话先读 [`HANDOFF.md`](HANDOFF.md)（交接对话：现状、技术路线、未完成、后续计划），再读本文与 [`AGENTS.md`](../AGENTS.md)。不要从零猜口径。对照实现时打开源码，本文会过期。

**仓库：** `F:\Code\fsdemo`（独立工程）  
**对照框架（只读，勿改）：** `F:\Code\RuoYi-Vue-Plus-5.X`（后端） / `F:\Code\RuoYi-Vue-Plus-5.X\plus-ui-ts`（前端方案 B）  
**材料日期：** 2026-09-14（交接摘要同日写入 HANDOFF）

---

## 1. 系统是什么 / 不是什么

- 本单位**内部月度测算台账**，网页里编各子公司明细、项目信息、汇总大表。
- **不是**局数据平台替代品；局端统计月报表一期不做。
- 样例必须虚构。真实测算 Excel（如桌面 `总2026.8测算表.xlsx`）**只可对照列结构**，禁止把真实合同、客户、金额写入仓库、测试、文档、截图说明。

---

## 2. 新会话开场（可直接粘贴）

完整版（含已拍板口径与动态表单边界）见 [`HANDOFF.md` 第 0 节](HANDOFF.md)。短版：

```
仓库 F:\Code\fsdemo。先读 docs/HANDOFF.md，再读 docs/CONTEXT.md 与 AGENTS.md。
硬约束：不改本机 RuoYi；不把真实测算/清理数据写入仓库或回复；会话/附件按 sensitive-data 规则脱敏；未要求则不启动 5173/8088、不 commit；
不编辑 C:\Users\Mint、\.cursor\plans\；PowerShell 不用 &&；
TypeScript 联合类型 switch 必须有 never 默认支；import 放文件顶部。
下一件要做的事：<在此写任务>。
```

---

## 3. 硬约束（后续任何任务都有效）

| 项 | 约定 |
|---|---|
| 工程边界 | 只改 `fsdemo`，不改 `RuoYi-Vue-Plus-5.X` |
| 真实数据 | 测算/清理附件不进库；样例用「示例委托单位甲」等虚构名。会话与上传附件按 `.cursor/rules/sensitive-data.mdc` 脱敏，禁止把真实合同/客户/金额/单位名写进回复 |
| 启动服务 | 用户没点名启动时，不要 `spring-boot:run` / `npm run dev`；5173/5174/8088 易残留 |
| 计划文件 | 不编辑 `C:\Users\Mint、\.cursor\plans\` 下的历史方案 md |
| 提交 | 用户没要求则不 commit、不 push、不改 git config |
| 终端 | PowerShell 用 `;`，不用 `&&` |
| TypeScript | 对联合类型 / 枚举 `switch` 必须 `default` 里 `never` 检查 |
| 导入 | 模块顶部 import，禁止函数体内 inline import |
| 验证 | 声称完成前跑门禁：后端 `mvn test`，前端 `npx vue-tsc --noEmit` |
| UI 改完 | 若已启动则浏览器走通相关页；未启动则说明未做浏览器验收 |

---

## 4. 已拍板业务（不要重新讨论，除非用户改口）

**账期与表种**

- 账期：年-月。开新月 = 新建该月表并带入上月数据，不做发生额口径。
- `DETAIL`：各单位未结算收入明细（按月）。
- `SUMMARY`：汇总大表，对齐测算「汇总」sheet：一行一单位 + 国内小计 + 国外小计 + 合计 + 总计。机关财务部不单开测算子表。公式行不是部门。
- `PROJECT`：各子公司项目信息台账，账期固定 `year=0, month=0`，开新月跳过。对齐《项目信息》卡片：合同信息（含编号、单位性质、项目性质、区域、完工时间、行业）、结算情况、当年结算及未结算、应收、清理措施、期初存量清理。
- 明细按 `projectId` 引用项目台账并覆盖**合同情况 10 字段**；结算/成本等月度列在明细上改。
- 可用「从项目信息生成明细」：每项目一行；已关联项目的月度列保留；未关联行会丢掉。
- 各表均可自由增删行列（自增列 `extra_*`，最多 12 列，计算不覆盖）。

**合同情况字段（项目台账覆盖到明细的仍是这 10 项）**


> **已确认（P3-2A）**：明细自项目台账覆盖字段**维持约 10 项**，与 `ProjectContracts.FIELD_KEYS` 现状一致，不扩大覆盖。

> **已确认（P3-3A）**：清理类「责任部门」**自由手填**；**不建字典表、不绑定组织树**。


> **已确认（P3-4A）**：清理类「清理方式」为**建议选项 + 可手填**；**不建字典表、不绑定组织树**。

> **已确认（P3-5B）**：汇总区域 **保留 OTHER**（总部/机关等），与 DOMESTIC / OVERSEAS 三档并存；代码已按三档汇总则**不改行为**。

> **已确认（P3-6A）**：同月明细硬唯一——同一 `orgId` + `projectId` + 年月仅一行；冲突时 HTTP 409、业务码 `code=409`，文案：`同一单位同一账期下，同一项目只能有一行明细`。触发：保存 / 拉项目 / 计算落库 / 导入上月 / 导入xlsx / 归档导入（凡写入 DETAIL 的路径）。`fs_measure_line` 已有同键 UNIQUE，应用层先校验。

> **已确认（P3-7A）**：清理类「退出原因」为**全局自由文本**；**不建字典、不按组织隔离**。





`partyA` `projectName` `signDate` `duration` `progress` `contractAmt` `completedOutput` `priorSettled` `outputVat` `settleStatus`

**口诀（不可改）**

`8=9+10`  
`14=15+16=4-5-6-8-11`  
`17=SUM(18:22)`  
`25=17/14`  
`26=27+28=13+16`

实现：`backend/.../MeasureFormulas.java`。小计不强制按签约年插行。

**角色**

| 账号 | 角色 | 部门 | 权限 |
|---|---|---|---|
| `kuaiji` | 会计 ACCOUNTANT | 机关财务部 | 完整 |
| `zhuren` | 主任 DIRECTOR | 机关财务部 | 完整 |
| `zhuren_assist` | 主任助理 DIRECTOR_ASSISTANT | 机关财务部 | 完整 |
| `fuzhuren` | 副主任 DEPUTY_DIRECTOR | 机关财务部 | 完整 |
| `chuna` | 出纳 CASHIER | 勘察公司 deptId=21 | 仅本公司明细/项目信息、本人流痕；无汇总/开新月/系统设置 |

完整权限 = `RoleCode != CASHIER`。内测口令仍为 `123456`（库内 BCrypt）。登录页不展示口令。新建/重置/自助改密至少 8 位。

**组织**

- 机关财务部（约 deptId=2）不填测算子表。
- 出纳树只本公司。国外项目部**已确认非独立**（fillable=0，填报归上级可填报单位）。


> **已确认（P3-1B）**：国外项目部**非独立填报单位**，仅归属/区域；国外文件夹父节点 `fillable=1`，其下项目部类叶子 `fillable=0`；明细与汇总 UNIT 归上级可填报节点；`region=OVERSEAS` 仍参与国外小计。（勿在提交/回传中写真实单位名。）
- 组织/用户/角色表是 RuoYi 口径：`sys_dept` / `sys_user` / `sys_role` / `sys_user_role`（Flyway V4 从 `fs_org`/`fs_user` 迁来）。旧 `FsOrg`/`FsUser` 已删。

---

## 5. 技术栈与运行

| | |
|---|---|
| 后端 | Java 21、Spring Boot **3.5.16**、Sa-Token **1.44.0**（均与本机 RuoYi 对齐）、MyBatis-Plus、Flyway；**默认 mysql（MySQL + Redis）**，h2 文件库可作本地兜底；端口 **8088** |
| 前端 | Vue 3、Vite、Element Plus、TypeScript；`/api` 代理 8088；开发端口 **5173** |
| 鉴权 | Sa-Token：Header `Authorization: Bearer`；**mysql**：JWT + Redis 会话持久化；**h2**：默认内存会话；无 Spring Security 过滤器链；Controller `requireUser` / `requireFullAccess`；数据范围在 `SheetService` / `FormAccess` |
| CORS | 允许 `localhost` / `127.0.0.1` 任意端口 |
| 会话 | 前端仍 `sessionStorage.token` + `sessionStorage.user`（Bearer）；后端 mysql 会话在 Redis，h2 为内存 |
| 版本 | 前后端 `1.0.0`；主色藏青 `#0f4c81`；密码 BCrypt |

启动（仅用户要求时）：

```bash
cd backend
mvn spring-boot:run
```

```bash
cd frontend
npm run dev
```

浏览器：http://localhost:5173  
H2 控制台（**仅 `h2` profile**）：http://localhost:8088/h2-console；默认主库为 MySQL `finance`，勿把 H2 当生产主库。

门禁：

```bash
cd backend
mvn test
```

```bash
cd frontend
npx vue-tsc --noEmit
```

---

## 6. 目录与关键文件

```
fsdemo/
  AGENTS.md
  README.md
  docs/HANDOFF.md          ← 交接对话依据（先读）
  docs/CONTEXT.md          ← 本文（口径与 API）
  backend/
    src/main/java/com/fsdemo/
      auth/                登录、角色
      common/satoken/      Sa-Token 拦截器与 LoginHelper
      system/              部门/用户/角色 CRUD
      monitor/             在线用户强退
      org/                 填报用组织树
      sheet/               测算表核心
      approval/            申请实例、统一流转/查询/权限、V28 历史迁移
      period/              月报业务状态、基线与快照
      perf/                年度考核业务及年度审批处理器
      trail/               过程流痕
      form/                动态表单（上传 Excel 生成填报）
    src/main/resources/db/migration/   H2 SQL V1–V27
    src/main/resources/db/migration-mysql/ MySQL SQL 同号
    src/main/java/com/fsdemo/approval/migration/ V28 共享 Java 迁移
    data/fsdemo*           仅 h2 profile 本地文件库（勿提交；实账在 MySQL finance）
  frontend/src/
    views/MainLayout.vue   浅侧栏 + 白顶栏 + 历史归档
    views/LoginView.vue    正式双栏登录
    views/WorkbenchView.vue 填报工作台
    views/ArchiveView.vue  历史账期归档导入
    views/approval/        审批中心
    approval/              审批 API/类型、轻入口、共享覆盖抽屉
    views/perf/            年度考核及全院总表
    views/form/            动态表单、收入清理、清理工单、模板
    views/system/          部门/用户/角色
    views/monitor/         在线用户
    components/SheetGrid.vue
    components/ProjectCatalog.vue  项目信息卡片
    sheetColumns.ts
    api.ts / http.ts / systemApi.ts / formApi.ts
```

| 文件 | 改测算/权限时先看 |
|---|---|
| `SheetService.java` | 读存算、开新月、项目台账、拉取明细、历史归档 |
| `XlsxDetailParser.java` | 模板/测算表 xlsx 解析与单位别名 |
| `ProjectContracts.java` | 合同字段拷贝/覆盖、虚构目录 |
| `MeasureFormulas.java` | 口诀 |
| `FormTemplateParser.java` / `FormFormulaEngine.java` / `FormService.java` | 动态表单：识别表头、同行公式、模板与填报实例 |
| `SheetController.java` | `/api/sheets*` |
| `AuthService.java` / `LoginHelper.java` / `SaTokenConfig.java` | 登录与 Sa-Token 会话 |
| `PasswordService.java` | BCrypt `matches`，旧明文会回写哈希 |
| `WorkbenchView.vue` / `ArchiveView.vue` / `SheetGrid.vue` / `sheetColumns.ts` | 填报与归档 UI |
| `plus-ui-ts` 的 `_tokens.scss`、`login.vue`、用户页 | 1.0 界面对照（只抄节奏，主色用藏青） |

---

## 7. API 一览

前缀均 `/api`。

**鉴权 / 组织 / 流痕**

- `POST /auth/login`
- `GET /orgs/tree`
- `GET /trails` `POST /trails` `GET /trails/export`

**测算表**

- `GET /sheets` `POST /sheets` `POST /sheets/calculate`
- `GET /sheets/overview`
- `POST /sheets/new-month` `POST /sheets/import-prev`
- `POST /sheets/pull-projects`
- `POST /sheets/import-xlsx` `GET /sheets/import-template`
- `GET /sheets/archives` `POST /sheets/archive-preview` `POST /sheets/archive-import`

表 `kind`：`DETAIL` | `SUMMARY` | `PROJECT`。`PROJECT` 的 year/month 会被服务端改写成 `0,0`。

**审批（2026-10-13）**

- `GET /approvals`：`tab=todo|done|mine`，可筛 `flow/orgId/year/month/status`，`page/pageSize`；返回 `rows,total,page,pageSize`。权限及办理人过滤在数据库分页前执行。
- `GET /approvals/context?flow=MONTH|YEAR&year&month&orgId`：业务状态、当前实例／轮次、任务、版本、`availableActions`。年度固定 `month=0,orgId=0`。
- `GET /approvals/{instanceId}`：`context,nodes,timeline`，完整保留转交、重复审批、撤销和回文。`GET .../targets` 与 `GET .../candidates` 由服务端返回合格目标。
- `POST /approvals/submit`：`flow,year,month,orgId,comment?`；同业务已有活动申请时返回 409，不重置流程。
- `POST /approvals/{instanceId}/actions`：`action,taskId,version,comment?,targetNode?,toUsername?`。动作 `AGREE/RETURN/RETURN_TO/TRANSFER/WITHDRAW/UNDO/COMPLETE`，提交为单独接口。
- 状态 `DRAFT/RUNNING/RETURNED/WITHDRAWN/APPROVED/ARCHIVED`；`ARCHIVED` 表示无法可靠还原的旧历史，只读。月报 `APPROVED` 是初稿通过；年度 `APPROVED` 是已锁定。
- `RETURN/RETURN_TO/UNDO` 的 `comment` 必填，纯文本最大 1,000 字，超长返回 400。`RETURN_TO` 只允许本轮更早的已走节点（包括提交），不允许前跳。
- 旧 `/sheets/period/*`、`/perf/year/*`、`/flows/*` HTTP 办理入口保留响应形状，必须携带 `instanceId,taskId,version`。兼容撤回若执行 `UNDO` 必须同时给 `comment`；旧请求不能绑定新轮次。
- 单位范围、当前数据库账号/角色、节点资格与指定办理人统一校验。业务行锁、活动槽唯一约束及版本 CAS 串行化动作；冲突返回 409，失败不生成额外任务或快照。
- 公用查询不依赖业务服务；`ApprovalCoordinator` 调用 `MonthApprovalHandler/YearApprovalHandler` 完成业务状态、日志和基线／快照回写。业务保存也使用相同的业务行锁。

**动态表单**

- `POST /forms/templates/preview` 上传 xls/xlsx，识别各 sheet 表头（完整权限）
- `GET /forms/templates` `GET /forms/templates/by-code/{code}` `POST /forms/templates` `PUT /forms/templates/{id}` `DELETE /forms/templates/{id}`
- `GET /forms/sheets` `POST /forms/sheets` `POST /forms/sheets/calculate` `POST /forms/sheets/pull-projects`
- `POST /forms/sheets/import-xlsx` `GET /forms/sheets/export`

内置 `biz_code`：`CLEANUP_SELF` / `CLEANUP_COOP`（月表，账期 1–12）、`CLEANUP_TICKET`（工单，`month=0`）。`pull-projects` 仅月表。模板写操作需完整权限。填报实例挂模板 + 年-月 + 部门；出纳仅本公司。内置模板不能删。

**系统（完整权限）**

- `/system/dept` 列表/树/增删改
- `/system/user` 列表/增删改/`PUT .../resetPwd`
- `/system/role` 列表/增删改
- `GET /api/monitor/online/list` `DELETE /api/monitor/online/{tokenId}`
- `PUT /auth/password` 自助改密

列表返回 `total`；用户/角色页前端分页。

---

## 8. 表格数据形状

`fs_sheet.data_json`：

```json
{
  "rows": [{ "id": "...", "kind": "DATA|TOTAL|UNIT|SUBTOTAL", "projectId": "...", "...": "..." }],
  "extraColumns": [{ "key": "extra_xxxxxxxx", "label": "列名", "input": "number|text" }]
}
```

- 明细 `kind=DATA` + 合计 `TOTAL`；汇总单位行 `UNIT`、小计 `SUBTOTAL`。
- 项目台账无强制合计、不算口诀。
- 自增列 key：`^extra_[a-zA-Z0-9]{1,32}$`。

动态表单 `fs_form_template.schema_json` 为字段定义（key/label/group/input/formula）；`fs_form_sheet.data_json` 为 `{ "rows": [...], "meta": {} }`。行 `kind`：`DATA` | `TOTAL`。公式只支持同行 `+ - * /`、括号与 `sum(col_xx,...)`，不走测算口诀。

---

## 9. 界面与安全现状（1.0 已落地）

- 藏青令牌、浅色侧栏胶囊、白顶栏、工作台胶囊页签与分组工具栏
- 正式双栏登录：空表单、无口令 hint
- 系统页：搜索卡 + 工具栏 + 去边框表；用户左树与分页；角色增删；在线会话截断
- 密码 BCrypt（Flyway V5）；`PUT /api/auth/password` 自助改密；新建/重置至少 8 位
- axios 401 清会话回登录

---

## 10. 1.0 已拍板要点（实现对照）

- 主色 **藏青 `#0f4c81`**，辅色 `#1a6bb5`
- 抄 plus-ui-ts 方案 B 的节奏，不抄门户 / TagsView / 设置抽屉
- 勿改已落地的 V1/V4；密码迁移只加 V5
- 公式格黄、合计行蓝保留为数据语义

---

## 11. 对照本机 RuoYi 时

- 视觉真源：`plus-ui-ts/src/assets/styles/_tokens.scss`、`login.vue`、`views/system/user/index.vue`
- 只读参考布局/组件节奏，**主色用藏青，不要把靛蓝整站搬过来**
- 不要把 plus-ui-ts 加进本仓库依赖

---

## 12. 已知坑

- 退出原因等说明字段为**全局自由文本（7A）**，不字典化。


- 同月明细同一 `projectId` **硬唯一（6A）**：拉项目/选项目/保存冲突须展示错误。


- 5173 / 5174 / 8088 进程易残留；未要求启动时先确认再杀。
- 「计算」汇总会按明细重算标准列。
- 已有本地 H2 若已有明细、尚无 `PROJECT`：第一次打开会建虚构项目目录；保存明细会 upsert 项目。不要用真实客户名当样例。
- 已有 H2 里的项目台账若是旧的 10 列，打开卡片后新字段为空，保存即可补齐；不要用真实客户名当样例。
- 历史归档按工作表名匹配单位；测算表里对不上的 sheet（如「旧」「新」）会预览为未匹配，不会写入。
- 归档导入覆盖该月明细，不写入项目台账；公式列按口诀重算。真实测算附件不要放进仓库。
- 上传上限 15MB（既有测算表通常超过旧的 1MB 限制）。
- 动态表单第一期不做跨表汇总；每个工作表一份模板。清理方式是建议选项，允许手填（**已确认 4A**，不升字典）。真实清理附件不要放进仓库；测试夹具为虚构自营表头。
- 收入清理行关联子公司项目台账，不要把桌面《项目信息》或真实清理表写入仓库。工单按年、`month=0`。
- 动态表单公式引擎对同行公式做 8 遍求值，再重算 TOTAL；减遍数会让核对列用到未算完的期末小计。
- 解析金额单位时须排除含「填报单位」的单元格。本月清理第一列是金额、下一列才是清理方式。
- 模板确认 UI 目前只展示第一个勾选 sheet 的字段；勾选多表会各建一份模板，但只有第一张表的列名/类型改动能被看见。`PUT /templates/{id}` 已有，模板页尚无编辑界面。
- 动态表单没有测算那种「开新月带上月」「历史归档」。收入清理/工单/动态表单实现完成时未做浏览器验收（当时未启动 5173/8088）。
- 登录为 Sa-Token：**mysql 已接 JWT + Redis 会话**（重启不丢登录）；**h2** 仍为内存会话（重启需重登）；前端 token 仍在 `sessionStorage`。
- 国外项目部已确认非独立（1B）；明细覆盖维持 10 字段（2A）；组织以 fillable 为准；清理类责任部门手填（3A）、清理方式建议选项可手填（4A）；不建字典、不绑组织树。

后续任务优先级与「明确不做」见 [`HANDOFF.md`](HANDOFF.md) 第 6–7 节。

## P4-B Flyway validate 收口（2026-09-21 10:51 Asia/Shanghai）

**为何曾关：** MySQL 迁库/改脚本期间 history checksum 易与磁盘 V1–V8 漂移，validate 会挡启动；临时 alse 仅内测。

**如何安全打开：**
1. 对照 inance.flyway_schema_history 与 classpath:db/migration-mysql。
2. checksum 漂移时先 **repair**（或按 Flyway 行 CRC32 算法回写 checksum），不改业务表。
3. 确认 validate 通过后设 pplication-mysql.yml → spring.flyway.validate-on-migrate: true。
4. **不要**对已跑过 V1–V8 的库乱改 baseline；新空库正常 migrate。

**本次：** 已将 V1–V7（原 checksum=0）按磁盘脚本回写 CRC32，V8 未变；已打开 validate-on-migrate。

## P4-C2 多端登录策略（2026-09-21 10:51 Asia/Shanghai）

**策略：** 允许多端同时在线（sa-token.is-concurrent: true）。保留在线用户列表与踢人；**不改**前端 token 存储/续期。

**接口：**
- 在线列表：GET /api/monitor/online/list
- 踢人：DELETE /api/monitor/online/{tokenId}

**不做：** D sys_menu。

## P4-D sys_menu button perms (2026-09-21)

- Tables: `sys_menu` / `sys_role_menu` (Flyway V9); types M/C/F; `perms` for buttons.
- Data scope still `fullAccess` + `orgId` (cashier not fullAccess); orthogonal to button perms.
- Login `user.permissions`: fullAccess roles phase1 `["*"]`; cashier `[]`.
- `GET /api/auth/getInfo` -> `{ user, roles, permissions }`.
- Frontend phase1: hardcoded sidebar; `v-hasPermi`; no dynamic routes.
- Codes: `system:user|role|dept:*`, `monitor:online:list|forceLogout`, `form:template:*`, `workbench:sheet:newMonth`, `workbench:archive:import`. No `trail:export` / `system:dict`.

## P4-D2 dynamic routers (2026-09-21)

- `GET /api/system/menu/getRouters` → RuoYi-like tree (M/C only): `name,path,component,redirect,hidden,meta{title,icon,link},children`.
- Top-level C wrapped as `Layout` + child `path=""` + page component.
- Flyway V10: path/component/titles aligned; CASHIER menus = workbench/archive/cleanup/tickets/forms (no templates/system/monitor).
- Frontend: static `/login`(+404); `addRoute` after getRouters; sidebar from tree; buttons still `v-hasPermi`.

## 细权限码（去星号）（2026-09-21）

- 登录 / getInfo 的 permissions 按 sys_role_menu 到 sys_menu.perms 下发具体 C+F 码，不再对 fullAccess 返回 *。
- fullAccess / orgId 数据范围不变。
- CASHIER：仅业务菜单 1-5 的 list 码。
- 补 trail:list / trail:export；GET /api/trails/export 挂 SaCheckPermission trail:export。
- 不做 system:dict（一期无字典页）。
- Flyway：V11__fine_grained_perms.sql。
