# H2 → MySQL(`finance`) 迁移手册（凭据到位后执行）

## 0. 前置
- MySQL `127.0.0.1:3306`，账号密码已确认
- Redis `127.0.0.1:6379`
- 已备份 `backend/data/` → `backend/data-backup-YYYYMMDD/`
- 停掉占用 H2 的后端进程（删除/忽略 `fsdemo.lock.db`）

## 1. 建库
```sql
CREATE DATABASE IF NOT EXISTS finance DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

## 2. 导出 H2（在 backend 目录）
```powershell
.\scripts\export-h2-data.ps1
```
产物：`scripts/out/h2-data.sql`（不含 flyway_schema_history）

## 3. 空库跑 MySQL Flyway schema
```powershell
$env:SPRING_PROFILES_ACTIVE = "mysql"
$env:MYSQL_USER = "..."
$env:MYSQL_PASSWORD = "..."
$env:JWT_SECRET_KEY = "..."   # ≥32
# 仅启动到 Flyway 完成可用：mvn -DskipTests spring-boot:run
# 或 flyway-maven-plugin（若已配）
```
确认 `finance` 中表已建、`flyway_schema_history` 到 V7。

## 4. 导入数据
若 Flyway 已写入 seed，先按需 TRUNCATE 业务表（保留 flyway_schema_history），再：
```powershell
mysql -h127.0.0.1 -P3306 -u... -p finance < scripts\out\h2-data.sql
```

## 5. 校验
对关键表 COUNT(*) 对比 H2 vs MySQL；抽查 JSON 字段；演示账号登录。

## 6. 切流
长期：`SPRING_PROFILES_ACTIVE=mysql`。回滚：改回 `h2`，还原 `data-backup-*`。
