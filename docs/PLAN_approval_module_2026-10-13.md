# 审批模块实施记录（2026-10-13）

## 目标与约束
独立审批中心 + 业务页轻入口 + 共享抽屉。首期 MONTH/月报、YEAR/年度考核。保留月报初稿通过后的变更重审、年度最终锁定、旧在途定义版本。保留工作区已有改动，不 commit/push，不改计算与解析器。

## 工作清单
- [x] 后端回归测试（先验证现有越权与新接口缺失）
- [x] V27 双库结构与历史轮次回填；审批模块及业务处理器
- [x] 统一读/动作接口、权限、并发冲突与兼容入口
- [x] 审批中心、共享抽屉、轻入口
- [x] 月报/年度业务页接入，保存失败不得提交
- [x] 全量后端测试、前端类型检查、浏览器验收、文档更新

## 公共 API 合同
所有响应沿用 {code,message,data}。
- GET /api/approvals/context?flow=MONTH|YEAR&year&month&orgId -> ApprovalSummary
- GET /api/approvals?tab=todo|done|mine&flow?&orgId?&year?&month?&status?&page=1&pageSize=20 -> {rows: ApprovalSummary[],total,page,pageSize}
- GET /api/approvals/{instanceId} -> {context:ApprovalSummary,nodes:FlowNodeView[],timeline:ApprovalTimelineItem[]}
- GET /api/approvals/{instanceId}/targets -> {code,label}[]
- GET /api/approvals/{instanceId}/candidates -> {username,displayName}[]
- POST /api/approvals/submit body {flow,year,month,orgId,comment?} -> ApprovalSummary
- POST /api/approvals/{instanceId}/actions body {action,taskId,version,comment?,targetNode?,toUsername?} -> ApprovalSummary

ApprovalAction: SUBMIT | AGREE | RETURN | RETURN_TO | TRANSFER | WITHDRAW | UNDO | COMPLETE。
ApprovalSummary: {flow:'MONTH'|'YEAR',year:number,month:number,orgId:number,orgName:string,instanceId:number|null,round:number,defVersion:number,status:'DRAFT'|'RUNNING'|'RETURNED'|'WITHDRAWN'|'APPROVED'|'ARCHIVED',businessStatus:string,currentNode:string|null,currentNodeLabel:string|null,handlerName:string|null,initiatedBy:string|null,initiatorName:string|null,startedAt:string|null,finishedAt:string|null,taskId:number|null,version:number|null,availableActions:ApprovalAction[],changes:SheetChange[]}。
ApprovalTimelineItem: {id:number,action:string,nodeCode:string,nodeLabel:string,targetNodeCode:string|null,targetNodeLabel:string|null,displayName:string|null,roleName:string|null,targetDisplayName:string|null,comment:string|null,createdAt:string,taskId:number|null,undone:boolean}。
FlowNodeView 复用 frontend/src/api.ts。YEAR 的 month/orgId 必须为 0。评论纯文本最大1000字。RETURN/RETURN_TO/UNDO原因必填。动作409表示任务已变化，刷新详情而不丢意见。

## 已定规则
WITHDRAW只限实际发起人、本轮没有过审批决定（TRANSFER不计）。UNDO只限本人最近决定、仍RUNNING、下游未新决定，已恢复编辑/已完成不能UNDO。RETURN上一节点；RETURN_TO仅本轮走过且顺序早于当前的节点。到SUBMIT结束本轮并恢复编辑；重新提交新轮次。TRANSFER节点不变、指定合格人独占、本单位节点不跨单位、保留副主任转主任助理。

## 实施裁定
- 重用当前带有大量既有改动的 checkout，已创建 codex/approval-module 分支，不另建缺少当前未跟踪代码的 worktree。
- 后端核心与前端共享组件可依公共API合同独立实施；核心后端与业务页接入由主任务负责。
- 兼容接口保留响应结构，统一进入协调器。新版动作强制 taskId/version；兼容入口也使用相同事务和角色/范围校验，HTTP 办理必须携带 instanceId/taskId/version，撤销必须携带用户填写的 comment。

## 实际实现
- 公用 `com.fsdemo.approval`：实例与轮次、定义、任务流转、追加意见、权限、统一查询；业务协调器与月报／年度处理器保持单向依赖。
- H2／MySQL V27 同号新增结构、约束、索引和审批菜单；共享 Java V28 回填轮次并保留旧在途定义。轨迹时间交叉时不猜关闭任务归属；多个 OPEN 时拒绝迁移。
- 审批中心提供我的待办／我的已办／我发起的、业务类型／单位／账期／状态筛选及分页。已办按申请去重，回文后可再次成为本人待办。
- 月报及年度总表改用共享轻入口，不常驻意见、节点图及变更列表。审批抽屉桌面 480px／窄屏全屏，覆盖而不调整表格容器；有办理权默认办理，无办理权默认意见记录。
- 旧 HTTP 接口保留响应形状并转入统一协调器，办理强制预期实例／任务／版本；不接受对新轮次的旧请求。兼容撤销也要求用户原因，不生成默认意见。
- 保存与审批共享业务行锁；完成时的业务状态、日志、基线／快照同事务。年度 GET 不重算写回，未建立年度也不在 GET 创建状态行，避免并行读取初始化冲突。
- 单位、角色和指定办理人校验覆盖读取、候选及写入；账号角色／单位在数据库已变化的旧会话会被拒绝。待办过滤在 COUNT／LIMIT 前，超过 50 条仍能查到本人的较早待办。
- 抽屉旧响应不能覆盖新申请；409 保留意见并刷新版本，切换单据按范围／实例／轮次隔离内存草稿，离开路由有丢弃确认。

## 验证方法
后端测试仅使用 H2 内存库和虚构夹具。覆盖所有既有定义版本完整流转、回文／重审、撤回／撤销边界、指定转交与单位隔离、旧会话降权、重复提交与旧请求重放、同意／退回真实并发、快照故障同事务回滚、历史迁移的歧义／时间交叉及年度读取无回写。

- 后端门禁：`cd backend; mvn -q test`。
- 前端类型门禁：`cd frontend; npx --no-install vue-tsc --noEmit`。
- 审批前端状态／请求回归：`node --test src/approval/helpers.test.mjs src/approval/drawerState.test.mjs`。
- 显式浏览器入口：`ApprovalBrowserTest` + `tools/approval-browser-smoke.mjs`；需要 `approval.browserTest=true` 及本机已安装 Playwright／Chromium 的路径。随机后端／Vite 端口，H2 内存库，虚构账号经 stdin 传入，不输出凭据；退出关闭服务和浏览器。无需新增 npm 依赖。
- 浏览器覆盖月报保存失败不发起审批、取消提交、提交、从中心办理、回文与完整意见、已办去重、年度提交撤回、抽屉不改变表格宽高、390px 全屏位置及只读默认页签、无 Vue 运行时告警。截图位于忽略目录 `.local/approval-browser/`。

## 启用与限制
- 本次保留当前工作区已有改动，位于 `codex/approval-module` 分支；未 commit、push、启动固定 8088／5173 服务或连接真实 MySQL。
- 新版代码启动时 Flyway 会顺序运行尚未执行的 V27/V28；已执行的旧迁移不修改。在测试库先核对迁移和菜单授权，迁移后重新登录刷新权限／路由。遇到多 OPEN 或定义无法对应的在途历史，需要先核对历史数据，不应手工伪造目标／姓名来绕过。
- 两份 V27 SQL 在隔离 H2 MySQL 兼容模式中验证过；真实 MySQL 迁移、锁竞争及现有数据升级未实测。此次不代表已部署到真实运行环境。
- 不新增清理工单／动态表单审批链、加签、并行审批、抄送、催办或流程设计器；计算口径及其他模块原缺口不在本次验收范围内。

## 最终验证结果（2026-10-13）

| 验证 | 结果 |
|---|---|
| `mvn -q test` 全量后端 | 149 项：148 通过，0 失败，0 错误；1 项显式浏览器测试默认跳过 |
| 显式 `ApprovalBrowserTest` 全栈验收 | 单独启用通过；随机端口、H2 内存库与虚构账号，含稳定截图和窄屏位置断言 |
| `npx --no-install vue-tsc --noEmit` | 退出码 0 |
| Node 审批前端回归 | 28/28 通过，含只读默认页签、候选懒加载、409 意见保留、请求隔离与草稿保护 |
| 本任务已跟踪改动的 `git diff --check` | 通过；仓库原有其他改动保留 |

专项静态复核覆盖了业务完成权限、旧会话降权、数据库过滤再分页、旧 HTTP 预期任务及年度冻结边界；复核发现的问题已加入回归并修复。浏览器验收中发现的新年度并行 GET 初始化竞争也已修复。
