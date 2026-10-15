# Feature request: 会话空态的选择器里缺「不在项目中工作」入口

> 可直接提交到 deepseek-ai/deepseek-harness 的 issue 草稿。事实部分都标注了文件与行号。

**标题**：`Desktop/Web: the hero workspace picker offers no "work without a project" target`

**影响版本**：DSH Desktop `0.2.0-rc.2`（源码头 `0.1.5-rc.2` 亦同样缺少该入口）

---

## 1. 问题

新会话的空态里，项目选择器（`fsdemo ▾` 那个 chip 展开的菜单）**只能选择已注册的 Workspace**，
没有「不在项目中工作」这一项。而 Codex 桌面版有这一项，用于处理不属于任何项目的日常任务。

对一个只有三个项目的用户来说，想干点杂活（整理下载目录、临时脚本、看个文件）就必须二选一：
要么把杂活塞进某个项目里，要么把杂活目录注册成「第四个项目」——后者会让项目列表被污染，
而这正是「不在项目中工作」想避免的。

## 2. 复现

1. 桌面版打开任一新会话空态；
2. 点击 composer 上方的项目 chip（截图里的 `fsdemo ▾`）；
3. 观察菜单：只有已注册 Workspace +「添加工作区…」。

**实际**：菜单里无法产生「不归属任何 Workspace」的会话。
**预期**：菜单里有一个「不在项目中工作」目标，选中后以某个中性目录为 `cwd` 直接开会话。

## 3. 关键事实：服务端本来就支持，缺的只是 GUI 入口

会话真正的绑定是它的 `cwd`（创建时写进不可变的 `SessionHeader`），沙箱的 workspace-write
边界也是这个 `cwd`；Workspace 只是「目录 → 记录」的分组账本，**不是**权限边界。而
`session.create` 的请求本来就接受「只给 `cwd`、不给 `workspaceId`」：

- `packages/api/session-controller/src/commands.ts:88` —— 拒绝同时给 `workspaceId` 和 `cwd`；
- `packages/api/session-controller/src/commands.ts:101` —— `const cwd = workspace?.path ?? request.cwd ?? this.defaultCwd`；
  即两者都不给时才回落到进程 cwd（`packages/api/session-controller/src/index.ts:124` 传入 `process.cwd()`）；
- `packages/api/session-controller/src/types.ts:265` 的 `SessionCreateRequest` 里两个字段都是可选；
- 客户端 `sessions.create({ cwd })` 同样已支持：
  `packages/api/session-controller/src/client/sessions/manager.ts:561`。

「不属于任何 Workspace 的会话」在 UI 里也早有归宿——侧边栏的「未分组」分组：

- `packages/client/ui-workspace/src/client/locales.ts:9` —— `'group.ungrouped': '未分组'`；
- `packages/client/ui-workspace/src/client/tree.ts:67` —— `workspaceId` 缺失即 ungrouped 桶；
- `packages/client/ui-workspace/tests/rows.client.spec.tsx:387,419` —— `cwd: undefined` 的会话行渲染为 Ungrouped。

所以这不是「能力缺失」，而是**唯一入口被写死成 Workspace** 的产品层疏漏。

## 4. 为什么现在无法从外部补上：两处硬编码

**(a) 新建会话必须先解析到一个 Workspace**

`packages/client/ui-workspace/src/client/navigation.ts:154`：

```ts
startSession(workspaceId?: WorkspaceId): void {
  ...
  const target = workspaceId ?? currentWorkspaceId ?? recent   // 164
  if (target === undefined) {                                  // 165
    this.sessions.clear()
    this.ctx.layout.selectPanel(null)
    return                                                     // 没有任何 Workspace 时直接清空，不建会话
  }
  void this.openWorkspace(target)...
}
```

**(b) 选择器菜单只列 Workspace，且 pick 回调只回传 `workspaceId`**

- 菜单项构造：`packages/client/ui-workspace/src/client/WorkspacePicker.tsx:101-113`（`addEntries` /
  `pinAdd` / `items`），菜单只有「已注册 Workspace」+「添加工作区…」；
- owner 契约：`packages/client/ui-conversation/src/client/skeleton/ConversationRoot.tsx:302-314`，
  `renderSlot('conversation.hero.workspace', { open, anchorRef, selectedId, onPick(workspaceId), onClose })`
  —— **`onPick` 的类型只有 `WorkspaceId`，没有任何「不选项目」的表达方式**；
- 槽契约：`packages/client/ui-workspace/src/client/contract/slots.ts`（`conversation.hero.workspace`
  的 owner props 与 `WorkspacePickerProps`），`startSession(workspaceId?)` 同样只认 WorkspaceId
  （同文件 `WorkspaceBrowserInjected`）。

第三方插件也补不上：slot 是 `single`，外部只能**整体占位**——而第三方客户端 bundle 既不能
`require` `@deepseek-ai/dsh-client-ui-workspace`（它不在浏览器模块表的 seed 词里），
该包也没有导出 picker 组件，于是只能 vendored 复制一份菜单（维护成本高，且会随上游漂移）。
自动化的「新建会话」路径（`SidebarRoot.tsx:235` 与 `:188` 的 `startSession()`）同样落在 (a) 上。

## 5. 建议的最小改动

**服务端**：无需改动（`cwd`-only 创建已可用）。若希望语义更明确，可为 `SessionCreateRequest`
加一个可选的 `target: 'workspace' | 'none'`，但据 `commands.ts:101` 现有优先级并不必要。

**客户端（两部分，都很小）**：

1. `WorkspacePicker` 菜单加一行「不在项目中工作」（`WorkspacePicker.tsx:107` 的 `items` 里插一个
   哨兵 id，例如 `::no-project`），并把 owner 契约从 `onPick(workspaceId)` 扩展为
   `onPick(target: { kind: 'workspace', workspaceId } | { kind: 'none', cwd?: string })`；
2. `startSession` 支持该目标（`navigation.ts:154`）：`kind === 'none'` 时调用
   `sessions.create({ cwd })` 后 `open()`，不触碰 `workspaces`/`attachSession`。

中性目录的来源建议：默认 `$DSH_HOME/scratch`（首次使用时创建），并在菜单项里允许临时选择目录
（复用已有的目录选择交互）。

**验收标准**：

- 新会话空态的选择器里出现「不在项目中工作」；
- 选中后产生一个 `header.cwd` = 该中性目录、且不属于任何 Workspace 的会话；
- 该会话出现在侧边栏「未分组」，**不**出现在任何项目分组里；
- 该会话的 workspace-write 边界是那个中性目录（不是 `/`，也不是当前进程 cwd）；
- 既有的「选项目」路径行为完全不变（含 `SidebarRoot` 的快捷键路径）。

## 6. 现有版本的可用替代

把要干杂活的目录注册成一个 Workspace，每次在那里新建会话。功能上等价（同样是「读随便读、
写限制在该目录」），差别只是它会占用项目列表里的一行——这也是 issue 想解决的点。

## 7. 附：本次排查顺带发现的一条第三方插件硬约束

在尝试用第三方插件自行补这个入口时，遇到一个会**静默失效**的陷阱，可能值得写进插件文档
（它也能解释某些第三方插件「装上后毫无反应、也不报错」）：

> **包内任何嵌套 `package.json` 都不得重复包的 `name`。**

宿主端的客户端模块扫描（`@deepseek-ai/dsh-client-modules`）用「从解析出的模块文件向上走、
取第一个 `name` 匹配的 `package.json`」来定位这一行属于哪个包。如果包里存在一个
`{"name": "<本包名>", "type": "module"}` 之类的嵌套标记文件，扫描会停在那里；而它没有
`dsh.client` 声明、也没有 `./client` 导出，于是整行被**静默丢弃**（无日志、无报错、
插件面板里仍显示已启用）。在 `0.1.5-rc.2` 上不会复现（那时匹配不上会继续向上走），
在 `0.2.0-rc.2` 上会——即这是一个**版本相关的静默失败**。

复现方式（不需要启动 app，用其自带运行时即可）：

```powershell
$env:ELECTRON_RUN_AS_NODE="1"
& "<安装目录>\DeepSeek Harness.exe" <check>.mjs   # 脚本内用 app 的 dsh-client-modules 真跑一遍扫描
# 断言 composed client rows 里出现该第三方包，并打印它解析到的 bundle 路径
```

建议：或让扫描在 `name` 匹配但缺少 `dsh.client` 时**继续向上走**，或在丢弃一行时至少
`logger.warn` 一次——当前「静默丢弃」是这类问题极难定位的直接原因。
