# 本机环境与技术路径（fsdemo）

> 整理日期：2026-10-12。对照 RuoYi `backend/script/keys/local-env-accounts.md` 的目录，只保留本仓库用得到的项。
> **口令、JWT、数据库口令不写本文。** 本机凭据只在已 gitignore 的 `backend/script/keys/fsdemo-local.env`。登录页不展示内测口令。

仓库根：`F:\Code\fsdemo`。只改这里。对照框架 `F:\Code\RuoYi-Vue-Plus-5.X` 只读，不要改。

---

## 一、代码仓库

| 远程名 | 地址 | 说明 |
|---|---|---|
| `origin` | `https://github.com/M1ntykb/fsdemo.git` | 私有库。未要求不要 push |

---

## 二、开发工具链（本机路径）

| 工具 | 路径 / 版本 |
|---|---|
| JDK 21 | `D:\Jdk\graalvm-jdk-21.0.10+8.1`（`java.version=21`） |
| Maven | `F:\Code\MAVEN\apache-maven-3.9.2` |
| Node / npm | Node v25.4.0 / npm 11.7.0，`F:\nodejs` |
| MySQL 客户端 | `F:\Code\mysql\bin\mysql.exe` |
| Redis 客户端 | `D:\Redis\redis-cli.exe` |
| 后端工程 | `F:\Code\fsdemo\backend` |
| 前端工程 | `F:\Code\fsdemo\frontend` |

本仓库没有 MinIO、SnailJob、监控中心、OCR。

---

## 三、本机服务与端口

| 服务 | 地址 | 说明 |
|---|---|---|
| 前端 Vite | `http://localhost:5173/` | `frontend` 下 `npm run dev`。`/api` 代理到 `http://localhost:8088` |
| 后端 Spring Boot | `http://localhost:8088/` | 默认 profile `mysql`。上下文路径 `/` |
| 接口前缀 | `http://localhost:5173/api`（经代理）或直连 `http://localhost:8088/api` | 登录 `POST /api/auth/login`，请求头 `Authorization: Bearer <token>` |
| H2 控制台 | `http://localhost:8088/h2-console` | 仅 `h2` profile 打开。默认 mysql 没有这个控制台 |
| MySQL | `127.0.0.1:3306` | 库名 `finance` |
| Redis | `127.0.0.1:6379`，逻辑库 **10** | mysql profile 的会话。口令为空（见 `application-mysql.yml`） |

登录态在前端 `sessionStorage`，不是 HttpOnly Cookie。空闲 30 分钟（`sa-token.active-timeout=1800`）要重新登录。令牌最长 24 小时（`timeout=86400`）。连续 5 次登录失败锁定 15 分钟。

上传上限 15MB（`.xls` / `.xlsx`）。

---

## 四、数据库

### 默认：MySQL（`application-mysql.yml`）

| 项 | 值 |
|---|---|
| 地址 | `127.0.0.1:3306` |
| 库名 | `finance` |
| 字符集 | `utf8mb4` / `utf8mb4_unicode_ci` |
| 账号 | 环境变量 `MYSQL_USER`，缺省 `root` |
| 口令 | 环境变量 `MYSQL_PASSWORD`。本文不记录。缺省配置为空串，本机实际值以 `fsdemo-local.env` 为准 |
| Flyway | `classpath:db/migration-mysql`，`validate-on-migrate: true` |
| 当前脚本 | 仓库脚本到 **V23**。2026-10-10 重启后本机 `finance` 已在 V23。不要改已执行脚本的版本号 |

建库语句（口令用本机环境，不要写进命令历史以外的文档）：

```sql
CREATE DATABASE IF NOT EXISTS finance DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 兜底：H2 文件库（`application-h2.yml`）

| 项 | 值 |
|---|---|
| 启动 | 在 `backend` 目录：`$env:SPRING_PROFILES_ACTIVE='h2'` 后再 `mvn spring-boot:run` |
| 文件 | 相对进程工作目录 `./data/fsdemo`，从 `backend` 启动时即 `backend/data/fsdemo` |
| 账号 | `sa`，口令为空 |
| Flyway | `classpath:db/migration` |
| 会话 | 内存会话，重启掉登录。不接 Redis |
| 限制 | `fsdemo.production=true` 不能和 `h2` 同时启用。mysql profile 里 `production` 为 true |

H2 与 MySQL 从 V12 起同号。方言差异各自保留（例如 `CLOB` / `LONGTEXT`）。新迁移必须两套目录同时加、编号对齐。

### 测试（`application-test.yml`）

内存库 `jdbc:h2:mem:fsdemo-test`，Flyway 走 `db/migration`。`mvn test` 使用，不碰 `finance`。

---

## 五、Redis

| 项 | 值 |
|---|---|
| 地址 | `127.0.0.1:6379` |
| 逻辑库 | `10` |
| 口令 | 配置为空 |
| 用途 | 仅 mysql profile：Sa-Token JWT 简模式 + Redisson 会话。`h2` / `test` 排除 Redisson |

`fsdemo-local.env` 里的 `REDIS_*` 目前没有接到 `application-mysql.yml`，以后端 yml 为准。

---

## 六、应用账户

内测账号只给实施人员备查。登录页不预填、不展示。库内是 BCrypt。**口令不写本文**，既有说明在 `README.md`。新建用户、重置密码、自助改密至少 8 位。

| 账号 | 角色 | 数据范围 |
|---|---|---|
| `kuaiji` | 会计 `ACCOUNTANT` | 机关财务，完整权限 |
| `zhuren` | 主任 `DIRECTOR` | 机关财务，完整权限 |
| `zhuren_assist` | 主任助理 `DIRECTOR_ASSISTANT` | 机关财务，完整权限。没有自己的审批节点，只在副主任节点被转交后办理 |
| `fuzhuren` | 副主任 `DEPUTY_DIRECTOR` | 机关财务，完整权限 |
| `chuna` | 出纳 `CASHIER` | 仅所在可填报单位的明细、项目和本人流痕。看不到全院总表、锁定快照、人力人数 |
| `M1nt` | 超级管理员 `SUPER_ADMIN` | 整站维护。口令不写本文 |

机关下另有四位虚拟账号，昵称是测试会计乙、测试副主任乙、测试助理乙、测试主任乙。登录名以用户管理为准，口令不写本文。

---

## 七、环境变量

本机文件：`backend/script/keys/fsdemo-local.env`（`backend/script/keys/` 与 `**/fsdemo-local.env` 已 gitignore）。

| 变量 | 用途 | 何时需要 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `mysql`（默认）或 `h2` | 启动后端 |
| `MYSQL_USER` | MySQL 账号 | mysql profile |
| `MYSQL_PASSWORD` | MySQL 口令 | mysql profile |
| `JWT_SECRET_KEY` | Sa-Token JWT 签名，至少 32 位 | mysql profile 必设，缺失则启动失败 |
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DATABASE` | 本机 env 文件里有 | **当前 yml 未读取**，地址写死为 `127.0.0.1:3306/finance` |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_DB` / `REDIS_PASSWORD` | 本机 env 文件里有 | **当前 yml 未读取**，写死为 `127.0.0.1:6379` 库 `10`、口令空 |

不要把该 env 文件提交，也不要把变量值贴进聊天、测试或其它文档。

---

## 八、本地路径

| 路径 | 说明 |
|---|---|
| `backend/src/main/resources/application.yml` | 端口 8088、默认 profile、Sa-Token、上传上限 |
| `backend/src/main/resources/application-mysql.yml` | MySQL、Redis、Flyway |
| `backend/src/main/resources/application-h2.yml` | H2 文件库 |
| `backend/src/main/resources/db/migration-mysql/` | MySQL Flyway，当前到 V23 |
| `backend/src/main/resources/db/migration/` | H2 / 测试 Flyway，与 MySQL 从 V12 起同号 |
| `backend/data/` | H2 文件库、`perf-hr` 人力导入原件。已 gitignore |
| `backend/data/perf-hr/` | 人力人数导入留下的附件，文件名是内容指纹，不是用户原名 |
| `frontend/vite.config.ts` | 5173，以及 `/api` → 8088 |
| `docs/MYSQL_MIGRATION.md` | H2 迁到 `finance` 的步骤。其中口令占位不要填成真值再提交 |
| `docs/HANDOFF.md` | 业务交接。端口和库以本文为准时，口径仍以 HANDOFF 第 1.1 节和源码为准 |

---

## 九、启动命令

只在明确要求启动时执行。PowerShell 用 `;`，不用 `&&`。

```powershell
# 在 backend 目录。先载入本机 env（不要把文件内容打到终端回显里）
Get-Content "F:\Code\fsdemo\backend\script\keys\fsdemo-local.env" | ForEach-Object {
  $t = $_.Trim()
  if (-not $t -or $t.StartsWith("#")) { return }
  $eq = $t.IndexOf("=")
  if ($eq -lt 1) { return }
  Set-Item -Path ("Env:" + $t.Substring(0, $eq).Trim()) -Value $t.Substring($eq + 1).Trim().Trim('"')
}
mvn -DskipTests spring-boot:run

# 另开一个终端，在 frontend 目录
npm run dev
```

浏览器打开 `http://localhost:5173/`。

停掉后再开：先结束占用 8088 和 5173 的进程，再执行上面两条。5173 / 5174 / 8088 进程容易残留。
