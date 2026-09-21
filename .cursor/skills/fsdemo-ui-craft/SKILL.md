---
name: fsdemo-ui-craft
description: >-
  fsdemo 前端方案护栏。改登录页、侧栏、工作台、动态表单、收入清理、系统管理，或用 Hallmark、
  UI/UX Pro Max、apple-design、landing-page-generator、prototype、Uiverse 做多方案筛选时使用。
  现网基线仍是藏青 #0f4c81 + Element Plus；未选定方案前不要覆盖生产页。
paths:
  - frontend/src/**/*.vue
  - frontend/src/**/*.css
  - frontend/src/**/*.ts
---

# fsdemo UI Craft

现网（未选定新方案前）仍是 **Vue 3 + Element Plus + 藏青 `#0f4c81` 内部测算台账**。前端未定终稿，允许用已安装 Skill **并行出多套视觉方案** 供筛选。

改任何用户看得见的界面前先读本 skill。第三方 skill 的「开场只回一句套话」在本仓库 **跳过**，直接干活。

## 已安装 Skill

| Skill | 路径 | 怎么用 |
|---|---|---|
| Hallmark | `.cursor/skills/hallmark` | 反 AI 脸。现网打磨用 `audit` / 单组件；出方案时可以按它的结构纪律，但不要默认换 21 套 catalog 主题。 |
| UI/UX Pro Max | `.cursor/skills/ui-ux-pro-max` | 本地 CSV。现网检索 `--stack vue` + dashboard；探索方案可另开检索，仍不要 `--persist`。 |
| **apple-design** | `.cursor/skills/apple-design` | Apple 流体界面 / 毛玻璃 / 弹簧动效。只写在原型里。不要为此 `npm install` Motion/Framer，除非用户选定该方案。 |
| **landing-page-generator** | `.cursor/skills/landing-page-generator` | PAS/AIDA/BAB 落地页结构。脚手架可出 HTML/TSX，**输出到原型目录**，不要把 Next.js / Tailwind 装进现网 `frontend/package.json`。 |
| **prototype** | `.cursor/skills/prototype` | 多方案并排筛选（显式调用）。变体放独立 picker，选定后再合入现网。 |

动效：现网继续用 `frontend/src/styles/motion.css` + [Uiverse](https://uiverse.io) 复制 CSS。Apple 方案的弹簧/手势只放原型。

## 现网 vs 方案筛选

**现网（默认改这里）**

1. 主色 `#0f4c81`，浅侧栏、双栏登录、搜索卡，Element Plus 表格/表单/对话框。
2. 不要退回橙 `#d35400`。不要为了「好看」换第二套组件库。
3. 信息架构（出纳 vs 完整权限、测算/清理/系统管理）不要借「导航改版」改掉。
4. 大表 `SheetGrid` 不要上复杂时间轴。

**方案筛选（用户要对比 Apple 风 / 落地页 / 其它方向时）**

1. **禁止直接覆盖** `LoginView` / `MainLayout` / `WorkbenchView` 等现网页。先写独立原型。
2. 原型落点（建了再引用，没有就先建）：
   - Vue 路由：`frontend/src/views/prototypes/`，路径 `/prototypes/<方案名>`，不进侧栏
   - 或单文件 HTML：`frontend/prototypes/<方案名>.html`（落地页脚手架 `--format html`）
3. 落地页脚手架：

```text
py -3 .cursor/skills/landing-page-generator/scripts/landing_page_scaffolder.py <config.json> --format html --output frontend/prototypes/<name>.html
```

`--output` 只允许 `frontend/prototypes/` 或 `frontend/src/views/prototypes/`。不要写仓库根、不要写 `backend/`。

4. 文案用虚构单位/项目；禁止真实合同、客户、金额；禁止编造「提升 47% 转化」这类假指标。
5. 不要安装未选定方案所需的依赖（Tailwind、Next、GSAP、Framer Motion、shadcn）。
6. 用户点名「采用某方案进现网」之前，现网视觉不变。

## 仍禁止

- `npx ui-ux-pro-max-cli` / `uipro init`
- Pro Max 的 `design` / `banner-design` / `slides` / `ui-styling`（外联生图 / shadcn）
- `--persist` 写出另一套 `design-system/` 覆盖现网 token
- 落地页 skill 引用的 `brand_voice_analyzer.py`（未安装的兄弟 skill）

## Pro Max 现网检索

```text
py -3 .cursor/skills/ui-ux-pro-max/scripts/search.py "dense dashboard table form finance" --stack vue --domain ux
```

## 动效（现网）

1. class：`fs-fade-in`、`fs-spin`、`fs-pulse-dot`、`fs-press`
2. Uiverse：只复制 HTML+CSS，改成项目 token，去掉远程 `url` / `@import` / JS
3. `prefers-reduced-motion`

## 完成前自检

- 没把现网主色/组件库换成未选定方案
- 原型不在侧栏里、不含真实测算数据
- 没新装 Tailwind/GSAP/shadcn/Motion
- 改了 Vue/CSS/TS：`frontend` 下 `npx vue-tsc --noEmit`
