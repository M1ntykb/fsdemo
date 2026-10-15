import assert from "node:assert/strict";
import { mkdir } from "node:fs/promises";
import { resolve } from "node:path";
import { pathToFileURL } from "node:url";

// 测试夹具经stdin传入；不输出账号凭据、Token或业务行内容。
let input = "";
for await (const chunk of process.stdin) input += chunk;
const config = JSON.parse(input);
const root = resolve(import.meta.dirname, "..");
const artifacts = resolve(root, ".local/approval-browser");
await mkdir(artifacts, { recursive: true });
const modulePath = process.env.APPROVAL_PLAYWRIGHT;
if (!modulePath) throw new Error("需要显式提供已安装的Playwright模块路径");
const { chromium } = await import(pathToFileURL(modulePath).href);
const { createServer } = await import(pathToFileURL(resolve(root, "frontend/node_modules/vite/dist/node/index.js")).href);
const server = await createServer({ root: resolve(root, "frontend"), configFile: resolve(root, "frontend/vite.config.ts"), server: { host: "127.0.0.1", port: 0, proxy: { "/api": { target: config.backendUrl, changeOrigin: true } } }, logLevel: "error" });
await server.listen();
const address = server.httpServer.address();
const url = "http://127.0.0.1:" + address.port;
let browser;
const failures = [];
const contexts = [];
try {
  browser = await chromium.launch({ headless: true, ...(process.env.APPROVAL_CHROMIUM ? { executablePath: process.env.APPROVAL_CHROMIUM } : {}) });
  const actors = new Map();
  for (const actor of config.actors) {
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    contexts.push(context);
    const page = await context.newPage();
    page.on("pageerror", (e) => failures.push(e.message));
    page.on("console", message => { if (message.type() === "warning" && message.text().includes("[Vue warn]")) failures.push(message.text()); });
    await page.goto(url + "/login");
    await page.getByPlaceholder("请输入账号").fill(actor.username);
    await page.getByPlaceholder("请输入密码").fill(actor.password);
    await page.getByRole("button", { name: "登录", exact: true }).click();
    await page.waitForURL((u) => u.pathname !== "/login");
    await page.waitForLoadState("networkidle");
    actors.set(actor.role, page);
  }
  const applicant = actors.get("COMPREHENSIVE");
  const ops = actors.get("OPS_SPECIALIST");
  const manager = actors.get("DEPT_MANAGER");
  const accountant = actors.get("ACCOUNTANT");
  const businessUrl = url + "/month/workbench?period=2050-02&orgId=21&kind=DETAIL";
  await applicant.goto(businessUrl);
  await applicant.waitForLoadState("networkidle");
  await applicant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).waitFor();
  assert.equal(await applicant.locator(".flow-card, .period-bar").count(), 0);
  // 未保存修改触发“保存并提交”；保存失败不得发起申请。
  let submissionRequests = 0;
  applicant.on("request", request => {
    if (request.method() === "POST" && request.url().endsWith("/api/approvals/submit")) submissionRequests += 1;
  });
  await applicant.route("**/api/sheets", async route => {
    if (route.request().method() === "POST") {
      await route.fulfill({ status: 500, contentType: "application/json", body: JSON.stringify({ code: 500, message: "示例保存失败", data: null }) });
    } else await route.continue();
  });
  await applicant.getByRole("button", { name: "增行", exact: true }).click();
  await applicant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).click();
  const failedSave = applicant.waitForResponse(response => response.url().endsWith("/api/sheets") && response.request().method() === "POST");
  await applicant.locator(".el-message-box").getByRole("button", { name: "保存并提交", exact: true }).click();
  assert.equal((await failedSave).status(), 500);
  await applicant.locator(".el-message--error").first().waitFor();
  await applicant.locator(".approval-entry button:not([disabled])").first().waitFor();
  assert.equal(submissionRequests, 0, "保存失败不得发送审批提交请求");
  await applicant.unroute("**/api/sheets");
  await applicant.reload();
  await applicant.waitForLoadState("networkidle");
  await applicant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).waitFor();
  // 直接提交已保存的数据，取消后不得提交。
  await applicant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).click();
  await applicant.locator(".el-message-box").getByRole("button", { name: "取消", exact: true }).click();
  await applicant.locator(".el-message-box").waitFor({ state: "hidden" });
  await applicant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).click();
  await applicant.locator(".el-message-box").getByRole("button", { name: "提交申请", exact: true }).click();
  await applicant.getByText("已提交申请", { exact: true }).waitFor();
  const submittedTable = await applicant.locator(".sheet-pane").boundingBox();
  await applicant.getByRole("button", { name: "更多", exact: false }).click();
  await applicant.getByRole("menuitem", { name: "撤回申请", exact: true }).click();
  const drawer = applicant.locator(".approval-drawer");
  await drawer.waitFor();
  await drawer.getByRole("button", { name: "撤回申请", exact: true }).waitFor();
  const tableDuring = await applicant.locator(".sheet-pane").boundingBox();
  assert.equal(tableDuring.height, submittedTable.height, "审批抽屉不得改变表格容器高度");
  assert.equal(tableDuring.width, submittedTable.width, "审批抽屉不得改变表格容器宽度");
  await applicant.screenshot({ path: resolve(artifacts, "month-drawer.png"), fullPage: true, animations: "disabled" });
  await drawer.getByRole("button", { name: "关闭", exact: true }).click();
  await ops.goto(url + "/approvals");
  await ops.waitForLoadState("networkidle");
  await ops.getByRole("button", { name: "办理", exact: true }).first().click();
  await ops.locator(".approval-drawer").waitFor();
  await ops.locator(".approval-drawer").getByRole("button", { name: "同意", exact: true }).click();
  await ops.getByText("审批办理完成", { exact: true }).waitFor();
  await manager.goto(businessUrl);
  await manager.waitForLoadState("networkidle");
  await manager.getByRole("button", { name: "更多", exact: false }).click();
  await manager.getByRole("menuitem", { name: "回文", exact: true }).click();
  const managerDrawer = manager.locator(".approval-drawer");
  await managerDrawer.waitFor();
  await managerDrawer.getByLabel("办理意见，最多1000字").fill("示例回文意见");
  const targetField = managerDrawer.locator(".el-form-item").filter({ hasText: "回文目标" });
  const targetWrapper = targetField.locator(".el-select__wrapper:not(.is-disabled)");
  await targetWrapper.click();
  await manager.getByRole("option", { name: "项目运营中心专员", exact: true }).click();
  await managerDrawer.getByText("项目运营中心专员", { exact: true }).waitFor();
  await managerDrawer.getByRole("button", { name: "回文", exact: true }).click();
  await manager.getByText("审批办理完成", { exact: true }).waitFor();
  await managerDrawer.waitFor({ state: "hidden" });
  await manager.locator(".approval-entry").getByRole("button", { name: "审批详情", exact: true }).click();
  await managerDrawer.getByRole("tab", { name: "意见记录", exact: true }).click();
  await managerDrawer.getByText("示例回文意见", { exact: true }).waitFor();
  await manager.screenshot({ path: resolve(artifacts, "return-timeline.png"), fullPage: true, animations: "disabled" });
  await managerDrawer.getByRole("button", { name: "关闭", exact: true }).click();
  await ops.goto(url + "/approvals");
  await ops.waitForLoadState("networkidle");
  const doneResponse = ops.waitForResponse(response => {
    const requestUrl = new URL(response.url());
    return requestUrl.pathname === "/api/approvals" && requestUrl.searchParams.get("tab") === "done";
  });
  await ops.getByRole("tab", { name: "我的已办", exact: true }).click();
  assert.equal((await doneResponse).status(), 200);
  await ops.locator("[role=tab][aria-selected=true]").filter({ hasText: "我的已办" }).waitFor();
  await ops.getByRole("button", { name: "查看", exact: true }).first().waitFor();
  assert.equal(await ops.getByRole("button", { name: "查看", exact: true }).count(), 1, "同一申请已办去重");
  const statusTag = ops.locator(".approval-list .el-tag").first();
  await statusTag.getByText("审批中", { exact: true }).waitFor();
  assert.equal(await statusTag.isVisible(), true, "审批中心必须显示当前审批状态");
  await ops.screenshot({ path: resolve(artifacts, "approval-center.png"), fullPage: true, animations: "disabled" });
  await accountant.goto(url + "/perf/rollup?year=2050");
  await accountant.waitForLoadState("networkidle");
  assert.equal(await accountant.locator(".flow-card, .period-bar").count(), 0);
  await accountant.locator(".approval-entry").getByRole("button", { name: "提交申请", exact: true }).click();
  await accountant.locator(".el-message-box").getByRole("button", { name: "提交申请", exact: true }).click();
  await accountant.getByText("已提交年度申请", { exact: true }).waitFor();
  await accountant.getByRole("button", { name: "更多", exact: false }).click();
  await accountant.getByRole("menuitem", { name: "撤回申请", exact: true }).click();
  await accountant.locator(".approval-drawer").getByRole("button", { name: "撤回申请", exact: true }).click();
  await accountant.getByText("审批办理完成", { exact: true }).waitFor();
  await accountant.locator(".approval-drawer").waitFor({ state: "hidden" });
  // 窄屏抽屉覆盖整页，关闭恢复原视图。
  await applicant.setViewportSize({ width: 390, height: 844 });
  await applicant.reload();
  await applicant.waitForLoadState("networkidle");
  await applicant.getByRole("button", { name: "审批详情", exact: true }).click();
  const mobileDrawer = applicant.locator(".approval-drawer");
  await mobileDrawer.waitFor();
  await mobileDrawer.locator("[role=tab][aria-selected=true]").filter({ hasText: "意见记录" }).waitFor();
  await applicant.waitForFunction(() => Math.abs(document.querySelector(".approval-drawer").getBoundingClientRect().x) < 1);
  assert.equal(Math.round((await mobileDrawer.boundingBox()).width), 390);
  assert.equal(Math.round((await mobileDrawer.boundingBox()).x), 0, "窄屏抽屉必须完整覆盖视口");
  await applicant.screenshot({ path: resolve(artifacts, "mobile-drawer.png"), fullPage: true, animations: "disabled" });
  assert.deepEqual(failures, []);
  console.log("approval-browser: passed");
} catch (error) {
  for (let i=0;i<contexts.length;i++) {
    const p=contexts[i].pages()[0];
    if (p && !p.isClosed()) await p.screenshot({path:resolve(artifacts,"failure-"+i+".png"),fullPage:true}).catch(()=>{});
  }
  throw error;
} finally {
  for (const context of contexts) await context.close();
  if (browser) await browser.close();
  await server.close();
}
