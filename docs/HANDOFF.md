# fsdemo 交接对话依据

给**下一场 Cursor 对话、接手同事、自己隔几天再开**用。先读本文再动手；口径细节仍以 [`CONTEXT.md`](CONTEXT.md) 和源码为准。本文会过期，对照实现时打开代码。

**材料日期：** 2026-09-16（第 2 节及更早段落）
**现状总览：** 审批更新于 2026-10-13；考核表与全院总表更新于 2026-10-14。见第 1.1 节。后文冲突时，以该节和源码为准。
**仓库：** `F:\Code\fsdemo`（独立工程，只改这里）  
**对照框架（只读，勿改）：** `F:\Code\RuoYi-Vue-Plus-5.X`

---

## 0. 新会话粘贴块（复制即用）

把下面整段贴进新对话，把最后一行改成这次真正要做的事：

```
仓库 F:\Code\fsdemo。先读 docs/HANDOFF.md（交接依据：现状、技术路线、未完成、后续计划），再读 docs/CONTEXT.md 与 AGENTS.md。

产品：单位内部月度测算台账 + 年度绩效考核 + 独立动态表单。不是局数据平台，不是总账，没有流程设计器。

硬约束：
- 只改本仓库，不改本机 RuoYi-Vue-Plus-5.X
- 不把真实测算/清理表里的合同、客户、金额、单位名写入代码、测试、文档、回复或日志（会话/附件脱敏见 `.cursor/rules/sensitive-data.mdc`）
- 用户没要求则不启动 5173/8088，不 spring-boot:run / npm run dev，不 commit / push
- 不编辑 C:\Users\Mint、\.cursor\plans\ 下的历史方案文件
- PowerShell 用 ; 不用 &&
- TypeScript 联合类型 switch 必须有 never 默认支；import 放文件顶部
- 声称完成前：backend 跑 mvn test，frontend 跑 npx vue-tsc --noEmit

鉴权：Sa-Token 1.44.0（Header Bearer）。**mysql profile**：JWT 简模式 + Redis（Redisson）会话持久化；**h2 profile** 仍可用默认内存会话做本地兜底。完整权限 vs 出纳 orgId 数据范围不变。

不要重开：测算口诀 8=9+10 等；DETAIL/SUMMARY/PROJECT 三表种；项目台账 year/month=0；明细用 projectId 覆盖合同情况 10 字段；出纳仅本公司；机关财务不单开测算子表；主色藏青 #0f4c81；密码 BCrypt（V5），登录页不展示口令。新提交的月报审批是综合员（出纳账号仍可代交）→ 项目运营中心专员 → 部门经理 → 会计 → 财务主任。考核年和更早的月报仍走原链（提交 → 会计 → 副主任 → 主任）。退回可选上一级，回文可回本轮已走过的更早节点（含提交节点）；转交不换节点；主任助理只在副主任节点被转交后办理。考核年提交后不能改数，没到财务主任节点不能锁定。现金流系数乘进调整后可分配利润，人均用调整后作分子；参数在全院总表，缺省 k=0.10、区间内封顶 15%、区间外 20%。三年以上回款扣减和清理率灯仍是两套数。清理率分子是本年清理金额列 col_21 与 col_23，不要改成 col_19/col_20。经营者按人登记；国外保底只提示；职务出勤不算月度金额；人力人数先预览再确认，对不上不猜。内置附表仍走 PerfAnnexMath，现为八张。最前是成本费用调整明细（COST_FEE）。企业编、事业编的工资和统筹已从考核附表拿掉，旧行留在库里，锁定时跳过。已有附表不要改列号。不要改测算口诀。考核表项目编号只跟本单位项目信息，对不上就留空，不要显示内部主键。全院总表 2025 年只显示定稿里有序号的行；备注替代三年以上清理、国外保底、专项奖三列。金额和比率在考核页按两位小数显示。

动态表单是独立模块（Flyway V6 + V7 biz_code，包 com.fsdemo.form），不要塞进 fs_sheet.kind，不要改 MeasureFormulas / XlsxDetailParser。

收入清理 / 清理工单已接内置模板：CLEANUP_SELF / CLEANUP_COOP / CLEANUP_TICKET。行用 projectId 关联各子公司 PROJECT 台账；工单 year/month = 年/0。

下一件要做的事：<在此写任务>
```

---

## 1. 系统是什么

网页里编各子公司**项目信息、未结算收入明细、汇总大表**；另有一套**上传 Excel 生成填报表**的通用模块（验收样例是「未结算收入清理表·自营」结构，但模块本身按任意 `.xls/.xlsx` 识别）。

**不是：** 局数据平台、Excel 引擎、测算口诀的替代实现。局端统计月报表一期不做。

样例必须虚构（「示例委托单位甲 / 示例工程一」、金额用 10/20 这种假数）。桌面上的真实测算表、清理表**只可对照列结构**，禁止拷进仓库。

### 1.1 现状总览（考核与总表更新 2026-10-14）

读这一节即可知道现在系统做到哪。第 2 节是 9 月基线，只作历史。Flyway：H2 与 MySQL 从 V12 起同号。新迁移两套目录同时加、编号对齐。SQL 目录当前到 **V35**（V28 仍是共享 Java 迁移，回填审批历史轮次）。2026-10-14 本机 MySQL `finance` 启动时已迁到 V35。不要改已执行脚本的版本号。

**已经在用的模块**

| 模块 | 现状 |
|---|---|
| 月度测算 | 明细、汇总、项目台账。项目按填报单位各自一份，虚构样例行不再写入新台账，读出时也会剥掉。口诀未改。 |
| 账期 | 每单位每月 `DRAFT` → `SUBMITTED` → `LOCKED`；月报的 `LOCKED` 表示初稿通过，留存基线后仍可修改并重新提交变更。年度 `LOCKED` 才是不可修改终态。收入清理月表沿用月度编辑规则。 |
| 审批 | 独立审批中心（我的待办／我的已办／我发起的）、业务页轻入口和覆盖式共享抽屉已接入月报及年度。新月报保留第 3 版链，年度及在途历史保留原定义；支持回文、转交、撤回申请和撤销本次审批。 |
| 年度考核 | 考核主表、成本调整、八张附表（含成本费用调整明细、利润费用调整明细）、全院总表、工资分档、经营者名单、职务出勤留档、人力人数导入。专项奖菜单已藏。企业编、事业编工资和统筹已从考核附表拿掉。现金流系数已乘进调整后可分配利润。提交后不能改数；没到主任节点不能锁定。2026-10-14 抽查过项目卡片、项目编号列和全院总表列，不是全模块回归。 |
| 动态表单 / 收入清理 | 代码在。自营、合作、清理工单三套内置模板在。浏览器验收和模板编辑页仍缺。 |
| 系统管理 | 部门、用户、角色、在线用户。按钮权限走 `sys_menu`。登录失败 5 次锁 15 分钟；30 分钟无操作要重新登录。 |
| 财务工作台 | 登录后首页。待办跨月都列出，点进去打开对应年月。 |
| 锁定快照 | 锁定月报留汇总快照，锁定考核年留全院总表快照。年度考核菜单下有只读页；出纳没有这个菜单，接口也拒绝。 |

**审批业务（2026-10-13）**

- 公用代码集中在 `com.fsdemo.approval`，月报和年度保留各自业务处理器。统一 `/api/approvals` 提供列表、上下文、详情、提交、动作、回文目标和转交候选人；旧接口仅适配同一协调器。
- 每次重新提交创建新实例／轮次；在途单使用既有定义版本。回文只能选择本轮已走过的更早节点，包括提交节点；回到审批节点后依次重审，旧意见全部保留。
- 撤回申请只限实际发起人且本轮尚无审批决定；转交不算决定。撤销本次审批只限本人最近决定、下游未作新决定、流程仍在进行中。退回提交人并恢复编辑后不能撤销该退回；终审不能撤销。
- 退回、回文、撤销审批必须填写原因，意见为纯文本，上限 1,000 字。兼容撤回接口若实际执行撤销，同样必须由请求提供 `comment`，不代填意见。
- 转交不换节点；目标必须启用并满足节点角色和单位范围。单位节点不跨单位，保留副主任转主任助理的例外。回文／退回重新按节点资格分配，原指定转交人只约束当时待办。
- 表格页仅在既有工具区显示状态、主动作和更多；节点图、完整意见、变更内容仅在抽屉打开后加载。桌面 480px，窄屏全屏，覆盖表格而不分配其宽高，打印隐藏审批控件。
- 提交以已保存数据为准；存在修改时明确确认“保存并提交”，保存失败不得发起审批。抽屉切换业务范围／轮次会隔离请求，意见草稿仅留在组件内存，离开路由需确认丢弃。
- 月报初稿通过留基线并可继续修改；年度完成锁定和快照后不可修改。办理的业务状态、任务、意见、日志、基线／快照同一事务，客户端提交实例／任务／版本，过期返回 409。
- 待办先按权限和指定办理人过滤再分页；已办按申请去重，代表本人办理过，回文后可再次进入待办。本人发起列表按实际发起人过滤。未提交过的历史业务不会自动创建任务。
- Flyway V27 为 H2／MySQL 同号结构迁移；V28 为两库共享 Java 历史回填。无法可靠恢复的历史关联／目标保留空值，模糊历史只读；多条 OPEN 等歧义需人工处理，迁移不会猜测。
- 本次未连接真实 MySQL 或执行真实库迁移。验证证据与命令见 `docs/PLAN_approval_module_2026-10-13.md`；只验收审批首期，动态表单和清理模块原有缺口仍保留。

**考核计算（不要改，除非用户点名）**

- 考核收入 = 收现 + 收入调增 − 收入调减。考核利润 = 收入 × min(毛利率, 预算完成率)。填了账面利润时，已结转成本会被改写成已结算 − 账面利润。
- 现金流系数乘进调整后可分配利润。覆盖率高于 100% 不扣；-100% 到 100%（含两端）按 k×(1−覆盖率) 扣，并不超过封顶；低于 -100% 用区间外定档。缺省是 2025：k=0.10、封顶 15%、区间外 20%。人均考核利润用调整后利润作分子，全院调减系数仍乘在这之后，缺省 1。考核人数两段都空时才用原来的单值。经营者按人登记，正职额度是人均绩效乘 3，其他人按可改的份额乘正职额度。
- 院级预留 = 人均绩效 × 3 × 当年兑现比例，缺省 5%，比例在全院总表按年改。
- 三年以上回款扣减和清理率灯仍是两套数。清理率分子是本年清理的 3-5 年与 5 年以上金额，系统键是 col_21、col_23（中间夹着清理方式列）。未达 10% 时经理扣减 = 正职额度 × 5%。有正职名单时按该人的额度，否则按人均绩效 × 3。只记金额，不从单位可发里自动扣。
- 国外单位在考核页常驻对照最低年收入：正职 40，其他经营者按份额乘 40，员工 20。只提示，不自动补差。职务出勤按月留档，不算职务绩效。人力人数只接受 xls/xlsx，先预览再确认；表名去掉年份和稿次后精确匹配，对不上不猜。

**考核表与全院总表（2026-10-14）**

这几日把年度考核主表、附表和全院总表从「能算」补到「能按定稿看、能改、能对上项目编号」。Flyway V29–V35，H2 与 MySQL 同号。真实合同、客户、金额、单位名不写本文。

考核主表：

- V29：`serial_no`、`year_label`。序号与业务年度分开，年度可以是单年或跨年文字。
- V30：考核利润可按项目调增、调减。调减库存正数，表上以负数显示。
- V32：收入、成本、利润的调增调减拆成往年继承和今年调整；往年已分配利润列在考核利润之后。
- 金额、利润率、毛利润率、预算利润率、现金流系数、份额、专项奖和调整金额在页面上按两位小数显示。库里的原值要等格子改过并保存才回写。
- 侧栏 V31：全院总表在最上，专项奖菜单隐藏（`visible=1`），锁定快照菜单改名为「预览快照」。

附表：

- 内置附表现为八张，仍走 `PerfAnnexMath`，已有列号不要改。最前是「成本费用调整明细」（`COST_FEE`）：序号、项目、方向、金额、计入净额、备注。调减金额填正数。企业编、事业编的工资和统筹不再进考核附表。
- 定稿工作簿只对照列结构后归进对应附表。业务行不写入仓库、不写入本文。

项目编号与项目信息：

- V35：`fs_perf_line.project_no`，最长 64。它不是行主键 `project_id` / `line_key`。改编号不能把考核行对乱。
- 考核主表、产值折减页的「项目编号」只读。要改去该单位的项目信息。
- 读考核表时按本单位项目台账覆盖：先对项目 id；再对去掉空白后的项目名称，同名却编号不同则不对；同一序号的分年行跟随已对上的项目合计行。对不上时，只有形如 `2026-001` 这种 `YYYY-` 加 1 至 6 位序号的已存编号保留，`imp…`、`m…` 一类内部主键清空。
- 「引用 12 月明细」在项目台账有编号时写入考核行。月度明细仍由 `ProjectContracts.overlay` 在读和保存时盖上项目编号，合同情况仍是原来的 10 个字段。
- 项目卡片分组由「项目识别」改为「项目基本信息」。这一组增加「是否封账」，下拉只有「是」「否」，写在项目行 JSON 的 `accountClosed`，没有新列。网格里 identity 分组标题同步改成「项目基本信息」。
- 已知缺口：2025 年考核定稿行和项目信息台账大多不是同一套项目（主键对不上，名称去掉空白和常见后缀后也没有足够长的重合）。这些考核行的项目编号是空的。不要用模糊名称硬对。月度明细里已经挂上 `projectId` 的行，编号与项目信息一致。

全院总表：

- V33：`fs_perf_org.board_json`（H2 为 CLOB，MySQL 为 LONGTEXT）。定稿快照盖住同一列的测算数；快照里没有的键仍留测算值。键在且为空（或 null）时清空该格，避免删掉后又被公式填回来。重算单位结果不覆盖这份展示数。
- V34：`board_note`，`VARCHAR(500)`，非空默认空串。页面备注最多 200 字，失焦保存，`POST /api/perf/rollup-note`。年锁定或审批进行中不可改。它替代原来的「三年以上清理」「国外保底」「专项奖」三列，这三列从总表拿掉。
- 列序：三年以上回款扣减、产值折减、考核利润。产值折减是该单位考核 DATA 行 `outputDeduct` 的合计，单位万元、两位小数。定稿 JSON 里若已有 `outputDeduct`，以定稿为准。
- 2025 年只显示定稿快照里带序号的行。没有序号的行不出现在该年总表，单位档案保留。其他年份仍列出可填报单位。
- 增删改只动该年总表，不改部门主数据上的名称。新增可选尚未在本年总表的部门，或手输新名称（新建 `fillable=0` 的部门）。`sys_dept.dept_id` 没有自增，插入时要显式取当前最大 id 加 1。同一单位重复加入报「该单位已在本年总表中」。删除只从该年总表去掉。
- 接口：`GET /api/perf/rollup-candidates`，`POST /api/perf/rollup-row`，`DELETE /api/perf/rollup-row`。仅机关财务。
- 切换年份必须监听年份值再重新加载。日期控件的 `@change` 可能在 v-model 更新前触发，会把请求打到旧年份上。

同日验证：`mvn test` 与 `npx vue-tsc --noEmit` 通过。浏览器抽查了项目卡片标题、是否封账的是/否、考核主表和产值折减的项目编号列、全院总表「产值折减」列的位置。未做十一张附表和审批全链路的回归。

**明确还没有**

- 总账、凭证、多账簿、发票云、OA 八大模块、图形化流程设计器、可配置门户、字段级权限、移动端重做。
- 收入清理的浏览器验收；动态表单模板编辑页；动态表单开新月带上月。
- 锁定之后不能解锁。HttpOnly Cookie 仍未做，登录态在 `sessionStorage`。
- 考核年未提交过的历史数据，不会自动补一条审批任务。
- 职务绩效的月度金额还没算。新建附表的声明式公式还没接到保存。跨单位联合项目、全院调减自动推导、独立法人上交折减和承包合同分支都没做。
- 2025 年考核定稿行与项目信息台账还没有一一对应。对不上的编号留空，不要用模糊名称硬匹配。
- 十一张附表和审批全链路没有在 2026-10-14 做浏览器回归。动态表单、收入清理的浏览器验收仍缺。

**本机实测留过的未来月份**

2030 年 9 月某出纳单位已走完并锁定，汇总快照当时没有行。2030 年 10 月、11 月做过退回，现为草稿。机关下另有四位虚拟账号：测试会计乙、测试副主任乙、测试助理乙、测试主任乙。口令不写本文。

---

## 2. 现状基线（到 2026-09-15 已落地）

这一节是 9 月基线。10 月以后的审批、考核和快照见第 1.1 节。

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
- 工作流引擎 / 定时任务 / OSS / 短信 / 门户 / TagsView / 设置抽屉（审批是写死节点，不是 Flowable，也没有设计器）
- ~~`sys_menu` 按钮级权限码（本仓库没有菜单表）~~ → **已有** `sys_menu` 与按钮权限。数据范围仍在 Service 里按角色和单位判断。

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
- 无 Spring Security 过滤器链；登录由 Sa-Token 拦截。按钮权限已走 `sys_menu`，数据范围仍在 Service 里按角色和 `orgId` 判断。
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

不要一次全做。下一刀只取用户点名的一项。最新总览见第 1.1 节。

**审批实测（2026-10-10）**

用机关下四位虚拟账号（测试会计乙、测试副主任乙、测试助理乙、测试主任乙）在未来月份走通：出纳提交 → 会计转交另一会计 → 同意到副主任 → 副主任转交助理 → 助理同意到主任 → 主任锁定。副主任节点锁定按钮不可用。转交后原办理人不再能同意。退回只回上一级：副主任退回后账期仍是已提交，出纳不能改；会计再退回才回到草稿。锁定快照出纳不可读。考核年这一轮没有提交、没有锁定。

**建议的下一刀（仍等点名）**

1. ~~考核年提交后冻结改数，并且没有走到主任节点时不能锁定。~~ **2026-10-10 已做。** 未提交不能直接锁定；提交后考核主表、附表、专项奖、成本调整都不能改，退回到提交节点才能改。
2. ~~工作台「等我处理」跟所选月份走。~~ **2026-10-10 已做。** 待办跨月都列出，点进去打开对应年月。
3. ~~锁定快照做成可对照的只读页。~~ **2026-10-10 已做。** 年度考核下「锁定快照」，出纳看不到这个菜单。
4. 收入清理按交接 P0 做浏览器验收；模板编辑页仍缺。
5. 不建总账、凭证、流程设计器，除非单独点名。测算口诀不改。现金流系数已乘进调整后可分配利润；三年以上回款扣减和清理率灯仍是两套数。
6. ~~确认本机 `finance` 前进到 V22、V23。~~ **2026-10-14 启动已到 V35。** 考核页和全院总表做过抽查，八张附表和人力人数导入仍没有完整浏览器回归。
7. 新建附表的声明式公式只接新表；八张内置附表（含成本费用调整明细、利润费用调整明细）仍走 `PerfAnnexMath`。
8. 真实人力表到位后只对照锚点和表名，不把业务行写入仓库。出勤数据齐了再算职务绩效。联合项目、全院调减自动推导、独立法人上交折减仍不排期。

**二期方案甲（2026-10-09 已落地）**

月度明细和汇总按单位账期走 `DRAFT` → `SUBMITTED` → `LOCKED`。出纳提交本公司后进入审批，只有退回到出纳才重新可改。主任锁定后不能改，开新月只带出上月数，上月格子仍只读。项目台账不按月锁。收入清理月表跟随同一账期。年度考核锁定前检查项目名称和附表公式。登录后先到财务工作台。操作日志与测算格子流痕分开。连续 5 次登录失败锁定 15 分钟。空闲 30 分钟会话失效。生产配置 `fsdemo.production=true` 不能和 `h2` 同时启用。

**二期方案乙（2026-10-10 已落地，同日改为四级串行）**

月报和考核年按「出纳提交 → 会计 → 副主任 → 主任」逐级办理，不能跳级。退回只回到上一级：会计退回出纳后账期回到草稿；副主任退回会计、主任退回副主任时，账期仍是已提交。转交不换节点，只把待办交给指定人；主任助理没有自己的节点，只在副主任节点被转交后办理。新提交用定义第 2 版，已经在途的单仍走自己的版本。节点图在大表左侧（与单位树切换），四级意见在大表下方。锁定月度时写汇总快照，锁定考核年时写全院总表快照。没有流程设计器。上午这一段没有改现金流。同日下午已把系数乘进调整后可分配利润，口径以第 1.1 节为准。三年以上回款扣减和清理率灯仍是两套数。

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

- ~~会话持久化 / 主库 H2~~ → **已落地（mysql）**：JWT + Redis 会话、库 `finance`；h2 仅备用。
- 按钮权限已走 `sys_menu`。仍待：HttpOnly Cookie、续期体验。不要夹在填报需求里做一半。

---

## 8. 关键文件（改对应模块时先打开）

| 文件 | 用途 |
|---|---|
| `docs/HANDOFF.md` | 本文：交接对话 |
| `docs/CONTEXT.md` | 口径、API 一览、已知坑 |
| `AGENTS.md` / `.cursor/rules/fsdemo.mdc` | Agent 硬约束 |
| `SheetService.java` | 测算读存算、开新月、项目台账、归档 |
| `FlowService.java` / `PeriodStatusService.java` / `SnapshotService.java` | 四级审批、账期、锁定快照 |
| `PerfService.java` / `PerfWage.java` / `PerfPeopleService.java` / `PerfHrService.java` | 年度考核、现金流系数、经营者额度、人力人数导入、全院总表定稿与增删改、项目编号对齐。回款扣减和清理率灯仍是两套数 |
| `views/perf/PerfAssessView.vue` / `PerfRollupView.vue` / `PerfHrView.vue` / `PerfAnnexView.vue` / `PerfAwardView.vue` / `SnapshotView.vue` | 考核页、人力人数、锁定快照只读页 |
| `views/HomeView.vue` / `components/FlowRail.vue` / `components/FlowOpinions.vue` | 财务工作台、节点图、四级意见 |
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
