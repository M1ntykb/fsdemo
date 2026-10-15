# fsdemo — Agent 入口

未结算收入明细填报。独立仓库，对照 RuoYi 只读。

**先读：** [docs/HANDOFF.md](docs/HANDOFF.md)（交接：现状、技术路线、未完成、后续计划），再读 [docs/CONTEXT.md](docs/CONTEXT.md)（口径、文件图、API）。

## 栈

- 后端：Java 21 / Spring Boot 3.5.16 / Sa-Token 1.44.0（与本机 RuoYi 对齐）/ MyBatis-Plus / Flyway / MySQL（默认）或 H2，端口 8088
- 前端：Vue 3 / Vite / Element Plus / TS，端口 5173，代理 `/api` → 8088

## 命令

```bash
cd backend
mvn test
```

```bash
cd frontend
npx vue-tsc --noEmit
```

未要求不要 `spring-boot:run` / `npm run dev`。

## Cloud Agent 环境

Cloud Agent 开机后会拉起本机 MySQL（库 `finance`）、Redis、后端 `8088` 和前端 `5173`。连接参数在 `/etc/fsdemo/dev.env`，不要打印、不要提交。`/usr/local/bin/mvn` 会读入该文件，直接跑上面的 `mvn test` / `mvn spring-boot:run` 即可。服务已在听端口时不要再起一套。

`mvn test` 使用 H2。`db/migration/V8__overseas_non_fillable_leaves.sql` 里的 `UPDATE ... JOIN` 是 MySQL 写法，H2 会语法失败。这是迁移脚本方言问题，不影响已经启动的 MySQL 应用。

## 约定

- 测算口诀与合同字段以源码和 CONTEXT 为准，不要改口诀
- 样例必须虚构；真实测算/清理 Excel 只对照列结构。会话、附件、历史记录按 `.cursor/rules/sensitive-data.mdc` 脱敏，禁止把真实合同/客户/金额/单位名写进回复或仓库
- 只改本仓库，不改 `F:\Code\RuoYi-Vue-Plus-5.X`
- PowerShell 用 `;`；TS 联合类型 `switch` 必须 `never` 默认支；import 放文件顶
- 用户没要求不 commit
- 完成前用上面两条门禁；不要在没有跑过命令时声称通过

## 当前基线

藏青 1.0 已落地：主色 `#0f4c81`，密码 BCrypt，正式登录。鉴权用 Sa-Token（mysql：JWT+Redis；h2：内存会话）。动态表单第一期（Flyway V6）与收入清理/工单（V7 内置模板）代码已合入，浏览器验收与模板编辑 UI 仍缺。下一刀见 HANDOFF 第 7 节，不要重做解析器除非任务点名。大体框架对照本机 RuoYi：抄栈与鉴权节奏，不搬多模块/门户/TagsView。前端未定终稿：改现网用 `fsdemo-ui-craft`；Apple 风 / 落地页等多方案放原型目录，选定前不要覆盖生产页。
