# fsdemo 交接对话依据

给**下一场 Cursor 对话、接手同事、自己隔几天再开**用。先读本文再动手；口径细节仍以 [`CONTEXT.md`](CONTEXT.md) 和源码为准。本文会过期，对照实现时打开代码。

**材料日期：** 2026-09-16  
**仓库：** `F:\Code\fsdemo`（独立工程，只改这里）  
**对照框架（只读，勿改）：** `F:\Code\RuoYi-Vue-Plus-5.X`

---

## 0. 新会话粘贴块（复制即用）

把下面整段贴进新对话，把最后一行改成这次真正要做的事：

```
仓库 F:\Code\fsdemo。先读 docs/HANDOFF.md（交接依据：现状、技术路线、未完成、后续计划），再读 docs/CONTEXT.md 与 AGENTS.md。

产品：单位内部月度测算台账 + 独立动态表单模块。不是局数据平台。

硬约束：
- 只改本仓库，不改本机 RuoYi-Vue-Plus-5.X
- 不把真实测算/清理表里的合同、客户、金额、单位名写入代码、测试、文档、回复或日志（会话/附件脱敏见 `.cursor/rules/sensitive-data.mdc`）
- 用户没要求则不启动 5173/8088，不 spring-boot:run / npm run dev，不 commit / push
- 不编辑 C:\Users\Mint、\.cursor\plans\ 下的历史方案文件
- PowerShell 用 ; 不用 &&
- TypeScript 联合类型 switch 必须有 never 默认支；import 放文件顶部
- 声称完成前：backend 跑 mvn test，frontend 跑 npx vue-tsc --noEmit

鉴权：Sa-Token 1.44.0（Header Bearer）。**mysql profile**：JWT 简模式 + Redis（Redisson）会话持久化；**h2 profile** 仍可用默认内存会话做本地兜底。完整权限 vs 出纳 orgId 数据范围不变。

不要重开：测算口诀 8=9+10 等；DETAIL/SUMMARY/PROJECT 三表种；项目台账 year/month=0；明细用 projectId 覆盖合同情况 10 字段；出纳仅本公司；机关财务不单开测算子表；主色藏青 #0f4c81；密码 BCrypt（V5），登录页不展示口令。

动态表单是独立模块（Flyway V6 + V7 biz_code，包 com.fsdemo.form），不要塞进 fs_sheet.kind，不要改 MeasureFormulas / XlsxDetailParser。

收入清理 / 清理工单已接内置模板：CLEANUP_SELF / CLEANUP_COOP / CLEANUP_TICKET。行用 projectId 关联各子公司 PROJECT 台账；工单 year/month = 年/0。

下一件要做的事：<在此写任务>
```

---

## 1. 系统是什么

网页里编各子公司**项目信息、未结算收入明细、汇总大表**；另有一套**上传 Excel 生成填报表**的通用模块（验收样例是「未结算收入清理表·自营」结构，但模块本身按任意 `.xls/.xlsx` 识别）。

**不是：** 局数据平台、Excel 引擎、测算口诀的替代实现。局端统计月报表一期不做。

样例必须虚构（「示例委托单位甲 / 示例工程一」、金额用 10/20 这种假数）。桌面上的真实测算表、清理表**只可对照列结构**，禁止拷进仓库。

---

## 2. 现状基线（到 2026-09-15 已落地）

### 2.1 测算工作台 1.0

- 账期年-月。开新月 = 新建该月表并带入上月数据（不是发生额口径）。
- `DETAIL` 按月明细；`SUMMARY` 汇总（一行一单位 + 国内/国外小计 + 合计 + 总计）；`PROJECT` 跨月项目台账（`year=0, month=0`，开新月跳过）。
- 项目卡片已按《项目信息》附件分组（合同、结算、当年结算及未结算、应收、清理、期初存量等）。**覆盖到明细的仍是合同情况 10 字段。**
- 可用「从项目信息生成明细」。
- 各表可自由增删行列（自增列 `extra_*`，最多 12 列，计算不覆盖）。
- 历史归档：按账期导入既有测算 xlsx，列结构与工作台明细相同。
- 角色：会计/主任/主任助理/副主任 = 完整权限；出纳仅本公司明细与项目。机关财务部不填测算子表。
- 界面：藏青 `#0f4c81`，浅侧栏、双栏登录、搜索卡；不抄门户/TagsView。
- 密码 BCrypt（Flyway V5）。登录页空表单、不展示默认口令。

### 2.2 系统管理

部门 / 用户 / 角色 / 在线用户（含强退），RuoYi 口径表 `sys_dept` / `sys_user` / `sys_role`（Flyway V4 从旧 `fs_org`/`fs_user` 迁来）。仅完整权限可见。右上角可改本人密码。

### 2.3 动态表单第一期（代码已合入，浏览器端到端未跑）

独立模块，不改测算工作台、不改口诀。

| 层 | 落地位置 |
|---|---|
| 库 | Flyway **V6**：`fs_form_template`、`fs_form_sheet`（唯一键模板+年+月+部门） |
| 后端 | `backend/src/main/java/com/fsdemo/form/` |
| 前端 | `/forms` 填报（全员）、`/forms/templates` 模板（仅完整权限） |
| 网格 | `SheetGrid.vue` 的 `columnsOverride`，不要再复制一整份网格 |
| 测试 | `FormTemplateParserTest` / `FormFormulaEngineTest` / `FormAccessTest`；虚构夹具 `backend/src/test/resources/form/ziying-sample.xlsx`（测试缺失时会生成） |

能力：上传工作簿 → 列出 sheet → 勾选生成模板 → 可改列名/类型/公式 → 默认**不**导入业务行 → 按模板+部门+账期增删改查、计算、导入、导出。支持 `.xls` 与 `.xlsx`，上限 15MB。

权限：模板写操作 `requireFullAccess()`；填报实例出纳只能读写本人 `orgId`（与测算同一套口径）。

实现完成时门禁曾通过（`mvn test`、`npx vue-tsc --noEmit`）。**改代码后必须重跑，不要沿用这次记录当证据。** 当时按仓库约定未启动 5173/8088，**动态表单没有浏览器验收。**

### 2.4 收入清理月表 + 清理工单（代码已合入，浏览器未跑）

不改测算 `kind`，复用 `fs_form_*`。启动时 `CleanupTemplateSeeder` 若库里还没有对应 `biz_code`，会插入三份内置模板（已有则不覆盖用户改过的 schema）。

| 路径 | 用途 |
|---|---|
| `/cleanup` 收入清理 | 月度大表；页签自营/合作；「从项目信息生成」；身份列只读，由项目台账覆盖 |
| `/cleanup/tickets` 清理工单 | 只选年（`month=0`）；左侧项目、右侧卡片改慢变字段 |

口径：

- 行用 `projectId` 关联该子公司 `PROJECT`（`year=0,month=0`），不要把桌面《项目信息》xlsx 拷进库。
- `projectNature` 含「合作」→ 合作表，其余（含空）→ 自营，每个项目只进一张月表。
- 工单字段：年初四档账龄、形成原因、清理方案、责任部门/人、风险等级。月度「从项目信息生成」会覆盖身份列和同年工单字段，保留已填的本年/本月清理金额。
- 汇总 sheet、跨表轧差、表单组钉页签：第一期仍不做。
- 内置模板禁止删除。

---

## 3. 技术路线（接话时不要另起一套）

### 3.1 为什么是独立仓库

对照本机 RuoYi **只改本仓库**：抄大体框架与技术栈（Java 21、Spring Boot 3.5.16、MyBatis-Plus、Sa-Token、Vue 3 / Vite / Element Plus、系统管理表 `sys_*`、浅侧栏/双栏登录节奏）。不把 plus-ui-ts 加进依赖，不改 RuoYi 源码。

**跟 RuoYi 对齐、本仓库要有的**

- 鉴权：Sa-Token 拦截器 + Header `Authorization: Bearer`
- 角色：`sys_role.role_key` → `RoleCode`；出纳 vs 完整权限两档
- 页面节奏：浅侧栏、双栏登录、搜索卡；主色仍是藏青 `#0f4c81`

**明确不搬过来的**

- Maven 多模块（`ruoyi-admin` / `ruoyi-common-*` 拆仓）
- HttpOnly Cookie 会话、多租户（**注**：mysql 已接 Redis 会话 + Sa-Token JWT 简模式；仍不接 HttpOnly Cookie / 多租户）
- 工作流 / 定时任务 / OSS / 短信 / 门户 / TagsView / 设置抽屉
- `sys_menu` 按钮级权限码（本仓库没有菜单表）

MyBatis-Plus / POI 版本未强制与 RuoYi 逐字相同。数据范围（出纳仅本公司）仍由 `SheetService` / `FormAccess` 判断，不要做成半套 RuoYi 数据权限。

### 3.2 两套表、两套公式，不要混

```
测算：fs_sheet.kind = DETAIL | SUMMARY | PROJECT
      口诀写死在 MeasureFormulas.java
      解析写死在 XlsxDetailParser.java

动态表单：fs_form_template.schema_json + fs_form_sheet.data_json
          公式在 FormFormulaEngine.java（只做同行 + - * /、括号、sum）
          解析在 FormTemplateParser.java
```

不要把动态表单塞进 `fs_sheet.kind`。不要让动态表单调用 `MeasureFormulas`。不要为了清理表去改测算导入。

### 3.3 动态表单数据形状

模板 `schema_json` 合同优先形状：

```json
{
  "title": "未结算收入清理表（自营）",
  "unit": "万元",
  "meta": [{ "key": "reportUnit", "label": "填报单位", "input": "text" }],
  "columns": [
    {
      "key": "col_09",
      "label": "年初未结算收入余额 / 小计",
      "group": "openBal",
      "input": "number",
      "editable": false,
      "formula": "col_10+col_11+col_12+col_13"
    }
  ]
}
```

列 key 用稳定 `col_{Excel列序号}`，确认页可改显示名，**不要改 key**（否则已有实例对不上）。

实例 `data_json`：`{ "rows": [...], "meta": {} }`。行 `kind`：`DATA` | `TOTAL`。

### 3.4 解析规则（针对自营，也按这个泛化）

`FormTemplateParser`：

1. 前 30 行扫描「序号」等锚点；锚点以上当标题/元信息。
2. 合并单元格：子列标签 = 父合并标题 + 本格标题。
3. 全空列丢弃；最多 80 列、2000 行。
4. 类型推断：样本行数值 → `number`，短日期 → `date`，其余 `text`；唯一值少且短的文本带 `options`（建议下拉，**可手填，不要做成死枚举**）。
5. 只收**同行**公式，转成 key 表达式。第 6 行口诀文字作对照，以单元格公式为准。
6. 含「合计/小计/总计」且无项目名的行标成 `TOTAL`，不作为字段。

`FormFormulaEngine` 对公式列做 **8 遍**求值（期末小计依赖期末账龄列，核对列再依赖小计），然后对 DATA 数值列求和重算 TOTAL。不要减遍数除非先补测试。

识别金额单位时，排除含「填报单位」的单元格，否则会把「填报单位：某某」误当成单位。

### 3.5 鉴权与会话

- **Sa-Token 1.44.0**（与本机 RuoYi `satoken.version` 对齐）：登录 `StpUtil.login`，`LoginHelper` 把 `LoginUser` 放进 token session。
- 拦截器：`/api/**` 必须登录，排除 `POST /api/auth/login` 与 OPTIONS。
- 没有 Spring Security 过滤器链；密码仍用 `spring-security-crypto` 的 BCrypt。
- **mysql profile**：Sa-Token JWT 简模式 + `SaTokenDaoRedis`（Caffeine 短缓存 + Redisson）；重启后端会话可保留（视 Redis/TTL）。**h2 profile**：不装配 Redis DAO，仍为默认内存会话，重启会掉登录。
- 分级：`requireFullAccess()`（非出纳）+ 测算/动态表单的 `orgId` 数据范围。会计与主任系列权限相同。
- 前端仍是 `sessionStorage.token` + `sessionStorage.user`，请求头 `Authorization: Bearer`。

### 3.6 栈与门禁

| | |
|---|---|
| 后端 | Java 21、Spring Boot 3.5.16、Sa-Token 1.44.0、MyBatis-Plus、Flyway；**默认 mysql profile（MySQL + Redis）**，h2 可作本地兜底；端口 **8088** |
| 前端 | Vue 3、Vite、Element Plus、TS，端口 **5173**，`/api` → 8088 |
| 迁移 | **V1–V7 已落地不要改**；新表从 V8 起 |
| 门禁 | `cd backend` → `mvn test`；`cd frontend` → `npx vue-tsc --noEmit` |

---

## 4. 已拍板、不要重新讨论

除非用户改口：

- 内部月度测算，不是局平台；局端月报一期不做。
- 口诀：`8=9+10`，`14=15+16=4-5-6-8-11`，`17=SUM(18:22)`，`25=17/14`，`26=27+28=13+16`。
- 合同情况覆盖到明细的 10 字段：`partyA` `projectName` `signDate` `duration` `progress` `contractAmt` `completedOutput` `priorSettled` `outputVat` `settleStatus`。
- 出纳仅本公司；会计及主任系列完整。机关不单开测算子表。
- 国外项目部**非独立填报单位**（fillable=0）；填报归上级可填报单位。
- 项目台账覆盖到明细仍仅合同情况 **10** 字段（2A）。
- 清理工单责任部门**继续手填**（3A）；清理方式**建议选项可手填**（4A）。
- 动态表单第一期：每个 sheet 一份独立模板；**不做**跨 sheet 汇总（汇总 ≠ 自营+合作自动轧差）。
- 清理方式：建议选项 + 可手填。常见取值（文档可用，代码不要写死唯一合法值）：实际收款、开票结算、预收结转、结算减少、预收转收入、其他。附件里也有把金额写进该格的脏数据。
- 主色藏青 `#0f4c81`，不要退回橙或三套主色。
- 登录页与表单不要预填或展示默认口令。

---

## 5. 动态表单验收真源（脱敏，只谈结构）

工作簿常见 4 个 sheet：汇总、自营、合作、可跳过的 `Sheet1`。**验收以自营为准。**

- 第 1–2 行：标题/元信息（表名、填报单位、填报时间、单位：万元），不是字段。
- 第 3–5 行：三层合并表头；第 6 行：列号与口诀提示；数据从第 7 行起。末列大约到第 47 列。
- 逻辑分组：基础信息 → 年初未结算（小计+4 档账龄）→ 形成原因/清理方案 → **本年清理**（小计 + 每档「金额+清理方式」成对）→ **本月清理**（同样 4 档对列，**没有小计、不进口诀编号**）→ 期末未结算 → 预计回款/责任部门/人/备注 → 核对列 → 风险等级。
- 同行口诀（表内第 6 行编号，清理方式列不编号）：
  - `9 = 10+11+12+13` 年初小计
  - `16 = 17+18+19+20` 本年清理小计（只加金额列）
  - `21 = 22+23+24+25` 期末小计
  - `22=10-17` 等：期末该档 = 年初该档 − 本年该档清理
  - 核对：期初 − 本年清理 − 期末，同行应为 0

本月清理第一列是金额，下一列才是清理方式（测试里不要把列号写反）。

---

## 6. 未完成 / 缺口 / 明确不做

### 6.1 动态表单：第一期方案里已写、代码还没齐的

| 项 | 现状 |
|---|---|
| 浏览器走通 | 动态表单、收入清理、清理工单均未做。需用户允许启动后再验。 |
| 收入清理/工单联调 | 代码已合入：内置三模板、从项目生成、工单 year/month=年/0。未在浏览器点过。 |
| 保存后改模板 | 后端有 `PUT /api/forms/templates/{id}`，模板页只有删除/去填报，没有编辑 schema 的界面。 |
| 确认页改分组名 | 方案写了可改分组名；UI 只改了列名、类型、公式。 |
| 多 sheet 各自确认 | 勾选多表会循环各建一份模板，但字段表只展示**第一个**勾选 sheet。 |
| 表单组页签 | 明确第一期不做：自营/合作/汇总钉成一套页签。 |
| 跨表/跨行公式、透视、宏 | 明确不做。 |
| 开新月带上月 | 测算有；动态表单没有。 |
| 历史归档 | 测算有；动态表单没有。 |
| 冻结窗格 | Excel 冻在第 6 行、前 2 列；网页网格未复刻。 |

### 6.2 测算侧仍挂着的业务待确认

- **国外项目部是否独立单位** — **已拍板（1B）：非独立**。海外「项目部」节点 fillable=0，填报归上级可填报单位。


> **已确认（P3-1B）**：国外项目部**非独立填报单位**，仅归属/区域；国外文件夹父节点 `fillable=1`，其下项目部类叶子 `fillable=0`；明细与汇总 UNIT 归上级可填报节点；`region=OVERSEAS` 仍参与国外小计。（勿在提交/回传中写真实单位名。）
- 项目卡片覆盖到明细 — **已拍板（2A）**：维持合同情况 10 字段（与 `ProjectContracts.FIELD_KEYS` / 前端 `CONTRACT_FIELD_KEYS` 一致），不要自行扩大。


> **已确认（P3-2A）**：明细自项目台账覆盖字段**维持约 10 项**，与 `ProjectContracts.FIELD_KEYS` 现状一致，不扩大覆盖。


> **已确认（P3-3A）**：清理工单「责任部门」**继续手填**，不绑定组织树。

> **已确认（P3-4A）**：「清理方式」保持**建议选项 + 可手填**，不升系统字典、不做死枚举。

> **已确认（P3-5B）**：汇总区域 **保留 OTHER**（总部/机关等），与 DOMESTIC / OVERSEAS 三档并存；代码已按三档汇总则**不改行为**。

> **已确认（P3-6A）**：同月明细硬唯一——同一 `orgId` + `projectId` + 年月仅一行；冲突时 HTTP 409、业务码 `code=409`，文案：`同一单位同一账期下，同一项目只能有一行明细`。触发：保存 / 拉项目 / 计算落库 / 导入上月 / 导入xlsx / 归档导入（凡写入 DETAIL 的路径）。`fs_measure_line` 已有同键 UNIQUE，应用层先校验。




> **已确认（P3-7A）**：退出原因（及同类说明字段）为**全局自由文本**，不做成字典/死枚举。

### 6.3 工程债（知道即可，不要顺手大改）

- ~~会话仅内存 / 未接 Redis~~ → **mysql 已落地** JWT + Redis 会话；h2 profile 仍为内存会话。
- ~~仅 H2~~ → **mysql 已落地**；h2 可作本地兜底。
- 无 Spring Security 过滤器链；登录由 Sa-Token 拦截，完整权限与出纳 `orgId` 仍在 Service 里判断（未做 `sys_menu` 按钮级）。
- 前端仍用 `sessionStorage` 存 Bearer token（非 HttpOnly Cookie）；401 清会话回登录。
- 5173 / 5174 / 8088 进程易残留。

### 6.4 明确不做（避免做成另一套产品）

- 局数据平台、局端统计月报表。
- 把动态表单并进测算 `kind`。
- 改测算口诀或 `XlsxDetailParser`。
- 解析跨表公式、把附件真实数据写进仓库。
- 编辑 `C:\Users\Mint、\.cursor\plans\` 里的历史方案（含「通用动态表单」那份）。口径以本文 + CONTEXT + 源码为准。

---

## 7. 建议后续计划（按优先级，等用户点名再做）

不要一次全做。下一刀只取用户点名的一项。

**P0 验收（用户允许启动服务时）**

1. 用虚构自营同构 xlsx：预览字段（含本年/本月「金额+清理方式」对列、四条口诀）。
2. 保存模板 → 挂到某填报部门某月 → 增行改数 → 计算后小计/期末/核对符合口诀 → 再打开仍在。
3. 出纳读别人 `orgId` 返回 403。
4. 会计能看全部动态表单实例；出纳侧栏无「表单模板」。
5. 工作台先给某子公司建虚构自营/合作项目 → 「收入清理」从项目信息生成，合作项目只出现在合作页签 → 填本月清理金额并计算。
6. 「清理工单」改形成原因后，再生成该年某月清理表，原因被带入、本月金额仍在。

**P1 动态表单好用一点**

- 模板保存后的编辑页（走已有 PUT）。
- 确认页可改分组名；多 sheet 切换后再保存，避免只改了第一张表。
- 需要时再做「表单组」页签（清理表自营/合作/汇总一套）。

**P2 动态表单对齐测算习惯**

- 开新月带上月 `data_json`。
- 按账期查看历史实例（不必做成测算那套归档导入，除非用户要）。

**P3 业务确认后再动**

- ~~国外项目部是否独立单位~~ → **已定 1B 非独立**（见 6.2 / Flyway V8）。
- ~~明细覆盖字段是否扩大~~ → **已定 2A 维持 10 项**。
- ~~责任部门 / 清理方式是否字典、是否绑组织~~ → **已定 3A 责任部门手填；4A 清理方式建议选项可手填**（不建字典、不绑组织树）。
- ~~清理方式是否升成字典~~ → **已定 4A：建议选项可手填**（不做死枚举/系统字典）。
- ~~汇总 region=OTHER~~ → **已定 5B：保留 OTHER**（仍参与汇总分组/排序，不删除该桶）。
- ~~同月明细 projectId~~ → **已定 6A：硬唯一**（同单位同月明细同一项目只能一行；冲突须提示，勿静默吞）。
- ~~退出原因~~ → **已定 7A：全局自由文本**（不字典化、不绑枚举）。

**P4 工程债（A/B 进行中，C/D 待派）**

- ~~会话持久化 / 主库 H2~~ → **已落地（mysql）**：JWT + Redis 会话、库 `finance`；h2 仅备用。剩余：文档对齐、Flyway validate；鉴权加固与 sys_menu 另立项。
- 仍待：鉴权加固（如 HttpOnly Cookie、续期 UX、按钮级权限/`sys_menu` 等——**未做**，用户点名再开）。单独立项，不要夹在填报需求里做一半。

---

## 8. 关键文件（改对应模块时先打开）

| 文件 | 用途 |
|---|---|
| `docs/HANDOFF.md` | 本文：交接对话 |
| `docs/CONTEXT.md` | 口径、API 一览、已知坑 |
| `AGENTS.md` / `.cursor/rules/fsdemo.mdc` | Agent 硬约束 |
| `SheetService.java` | 测算读存算、开新月、项目台账、归档 |
| `MeasureFormulas.java` | 测算口诀（不可改语义） |
| `XlsxDetailParser.java` | 测算 xlsx（不要为动态表单去改） |
| `FormTemplateParser.java` / `FormFormulaEngine.java` / `FormService.java` / `FormController.java` | 动态表单 |
| `CleanupCodes.java` / `CleanupSchemas.java` / `CleanupLink.java` / `CleanupTemplateSeeder.java` | 内置清理表与项目关联 |
| `db/migration/V7__cleanup_form.sql` | 模板 `biz_code` |
| `AuthService.java` / `LoginHelper.java` / `SaTokenConfig.java` | 登录、Sa-Token 会话、拦截器 |
| `FormAccess.java` | 动态表单出纳隔离 |
| `WorkbenchView.vue` / `ArchiveView.vue` / `SheetGrid.vue` / `ProjectCatalog.vue` | 测算 UI |
| `views/form/TemplateView.vue` / `FormFillView.vue` / `CleanupFillView.vue` / `CleanupTicketView.vue` / `formApi.ts` | 动态表单与收入清理 UI |
| `db/migration/V6__dynamic_form.sql` | 动态表单表结构；其后新迁移从 V8 起 |
| `.cursor/skills/fsdemo-ui-craft` | 本仓库 UI 护栏（现网 vs 方案筛选） |
| `.cursor/skills/hallmark` | 反 AI 味 |
| `.cursor/skills/ui-ux-pro-max` | Vue + dashboard 本地检索；不要跑 uipro CLI |
| `.cursor/skills/apple-design` | Apple 流体界面；只用于原型 |
| `.cursor/skills/landing-page-generator` | 落地页结构/文案；输出到原型目录 |
| `.cursor/skills/prototype` | 多方案 picker；显式调用 |
| `frontend/src/styles/motion.css` | 现网微动效；Uiverse 片段改 token 后往这里收 |

API 前缀：测算 `/api/sheets*`；动态表单 `/api/forms*`；错误体仍用 `ApiResult`。完整列表见 CONTEXT 第 7 节。

---

## 9. 门禁与启动

**声称完成前（每次改代码都要）：**

```bash
cd backend
mvn test
```

```bash
cd frontend
npx vue-tsc --noEmit
```

**启动（仅用户明确要求时）：** 后端 `mvn spring-boot:run`（8088），前端 `npm run dev`（5173）。浏览器 http://localhost:5173。

内测账号仅实施人员备查，**登录页不展示**：`kuaiji` / `zhuren` / `zhuren_assist` / `fuzhuren` / `chuna`，口令见 README（库内已哈希）。出纳部门是勘察公司。

---

## 10. 给接手的人：开场检查

1. 打开本文 + CONTEXT，确认任务落在「测算 / 动态表单 / 系统管理 / 文档」哪一块。
2. 不要用真实附件当测试数据；需要样例就用虚构 xlsx 或让测试生成 `ziying-sample.xlsx`。会话/附件脱敏见 `.cursor/rules/sensitive-data.mdc`。
3. 改动态表单不要动测算口诀；改测算不要顺手改 Form 解析。
4. 用户没说启动就不要起服务；没说 commit 就不要提交。
5. 做完用门禁说话，不要用「上次已经过了」代替。
6. 若任务是继续动态表单：默认下一刀是 **P0 浏览器验收**（含收入清理/工单）或用户点名的 P1 缺口，而不是重做解析器。
7. 改前端：先读 `.cursor/skills/fsdemo-ui-craft`。现网仍是藏青 + Element Plus。多方案（Apple 风、落地页等）写原型，选定前不要覆盖现网页。Pro Max 用 `--stack vue`，不要 `--persist`、不要装 `design`/`ui-styling`。

---

## 11. 本机 Skill 安审与本仓库已装设计 Skill（2026-09-16）

Cursor 当前会加载的用户 Skill 在 `F:\AgentSkills\cursor-skills`（junction：`~/.cursor/skills`），**只有 10 个工程向 markdown skill**，无脚本、无外联。产品内置在 `~/.cursor/skills-cursor`。本仓库原先没有项目 Skill。

Codex 侧 `F:\AgentSkills\codex-skills` 约 227 个，**Cursor 默认不加载**（2026-08-14 已把 `~/.agents/skills` 掏空并关掉 thirdParty 导入）。其中值得标风险、但不要为了本项目去启用的：

| Skill | 风险 | 建议 |
|---|---|---|
| `watch` | 脚本会装 yt-dlp/ffmpeg；Whisper 把音轨送到 Groq/OpenAI | 别在测算仓库对真实附件跑 |
| `gstack-setup-browser-cookies` / `gstack-pair-agent` | 导入浏览器 Cookie；ngrok 隧道；可选远程 telemetry | 保持关 |
| `gstack-*` 多数 | 本地 `~/.gstack/analytics` + 可选 `gstack-telemetry-log` | telemetry 维持 off |
| Pro Max 整包里的 `design` | 调 Gemini / Atlas Cloud / MuAPI 生图，要 API Key | **未安装** |
| Pro Max `ui-styling` | 会走 shadcn CLI，和 Element Plus 冲突 | **未安装** |

本仓库已安装（`.cursor/skills/`，未 commit 除非用户点名）：

| 名称 | 来源 commit | 用途 |
|---|---|---|
| `fsdemo-ui-craft` | 本仓库编写 | 现网护栏 + 多方案筛选规则 |
| `hallmark` | Nutlope/hallmark `13ac0ec7` | 反模板味 |
| `ui-ux-pro-max` | nextlevelbuilder `15de38fb` | 本地 CSV 检索 |
| `apple-design` | emilkowalski/skills `85e8e236` | Apple 风；markdown，无脚本 |
| `landing-page-generator` | alirezarezvani/claude-skills `19392f7a` | 落地页；stdlib 脚手架只写 `--output` |
| `prototype` | emilkowalski/skills `85e8e236` | 并排筛选变体；需显式调用 |

未装：Open Design 桌面端、PencilPlaybook、GSAP 官方 skill、Cinematic UI、Claude Design/baoyu-design、design-md-chrome、Pro Max 的 `design`/`ui-styling`。

前端未定终稿。Apple / 落地页方案放 `frontend/prototypes/` 或 `/prototypes/*`，选定前不覆盖现网。落地页脚手架不要把 Next/Tailwind 加进 `frontend/package.json`。

Uiverse 是网站组件库（https://uiverse.io），不是 Skill；下一步做动效时复制 CSS，不要把 `uiverse-io/galaxy` 整仓拷进来。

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
