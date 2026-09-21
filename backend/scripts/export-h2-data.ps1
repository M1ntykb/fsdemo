# 从 H2 文件库导出业务数据（只读）。需本机 Java 与 ~/.m2 中的 h2 jar。
# 用法：在 backend 目录执行 .\scripts\export-h2-data.ps1
$ErrorActionPreference = "Stop"
$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
if (-not (Test-Path "$PSScriptRoot\..\data\fsdemo.mv.db")) {
  # script lives in backend/scripts
}
$backend = Resolve-Path (Join-Path $PSScriptRoot "..")
$dataDir = Join-Path $backend "data"
$outDir = Join-Path $PSScriptRoot "out"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$h2 = Get-ChildItem "$env:USERPROFILE\.m2\repository\com\h2database\h2" -Recurse -Filter "h2-*.jar" |
  Sort-Object FullName -Descending | Select-Object -First 1
if (-not $h2) { throw "h2 jar not found in local m2" }

# 确保无其它进程占用；若有 lock 请先停后端
$url = "jdbc:h2:file:$($dataDir -replace '\\','/')/fsdemo;MODE=MySQL;IFEXISTS=TRUE;ACCESS_MODE_DATA=r"
$scriptFile = Join-Path $outDir "h2-full-script.sql"
Write-Host "Exporting SCRIPT to $scriptFile ..."
& java -cp $h2.FullName org.h2.tools.Script -url $url -user sa -password "" -script $scriptFile
Write-Host "Done. 请人工去掉 flyway_schema_history 相关语句，并将 CLOB/方言残差按 docs/MYSQL_MIGRATION.md 处理后再导入 finance。"
