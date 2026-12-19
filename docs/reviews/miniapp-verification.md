# 小程序验证记录（任务 16）

> 验证日期：2026-12-19　│　项目：`miniapp/`（原生微信小程序，CommonJS，13 页面 / 5 组件）

## 1. 静态校验（`scripts/miniapp-verify.sh`）

执行命令：

```bash
bash scripts/miniapp-verify.sh
```

实际输出：

```text
miniapp-verify: json=22 js=24 wxml=18 pages=13 components=5
PASS
EXIT=0
```

校验项（`scripts/miniapp-verify.js`）：

| 序号 | 校验内容 | 结果 |
|---|---|---|
| 1 | 全部 `*.json` 可被 `JSON.parse` 解析（22 个） | 通过 |
| 2 | `app.json` 基础字段（`window` / `style` / `sitemapLocation` / 标题「轻舟进销存」）与 pages / tabBar 对应文件存在（13 个页面 + 4 个 tab） | 通过 |
| 3 | 全部 `*.js` 用 `node --check` 校验语法（24 个，CommonJS） | 通过 |
| 4 | 页面/组件 `usingComponents` 引用路径存在（5 个组件：`mini-chart`、`order-card`、`product-card`、`stat-card`） | 通过 |
| 5 | WXML 标签简单配对检查（18 个，忽略自闭合与注释） | 通过 |
| 6 | `wx.navigateTo / switchTab / reLaunch` 路由目标均在 `app.json` pages 中注册 | 通过 |

结构统计：

- 页面（13）：`pages/login/login`、`pages/home/index`、`pages/stock/index`、`pages/order/list`、`pages/mine/index`、`pages/stock/detail`、`pages/stock/in`、`pages/stock/out`、`pages/sale/create`、`pages/check/list`、`pages/check/detail`、`pages/order/detail`、`pages/report/brief`
- TabBar（4）：首页 / 库存 / 单据 / 我的
- 组件（5）：`mini-chart`、`order-card`、`product-card`、`stat-card`
- 配置：`appid: touristappid`（游客模式）、`libVersion: 3.4.0`、`urlCheck: false`、`baseUrl: http://localhost:8080/api`（`app.js` / `utils/request.js`）

## 2. 接口级跨端验证（Playwright `frontend/e2e/07-mini-api.spec.js`）

真实启动后端（`--spring.profiles.active=e2e`，`lighterp.wechat.mock=true`）与 Vite 代理，经 `request` API 验证 6 个用例全部通过（2026-12-19，见 `scripts/e2e.sh` 全量运行 44/44）：

| 用例 | 验证点 | 结果 |
|---|---|---|
| dev-login | 正确账号返回 token / roles / perms；错误密码 400 | 通过 |
| 仓管员 profile / home / options | profile 含角色与默认仓库；home 含 7 个统计字段与 7 天趋势；仓库/供应商/客户/商品下拉仅启用项 | 通过 |
| 扫码入库跨端一致 | `/mini/scan/in` 生成已审核采购单 `CG…`；PC 端 `/api/inventory/stocks` 与小程序 `/api/mini/stocks` 库存一致 +2；`/mini/orders?bizGroup=purchase` 列表、详情、条码查询（存在 200 / 不存在 404） | 通过 |
| 销售员移动开单 | `/mini/sale-orders` 生成销售出库单 `XS…`，库存 -1；销售员调 `/mini/scan/out` 403（需 `mini:stock:scan`） | 通过 |
| 权限隔离 | 销售员扫码入库 403；仓管员简报 403；老板简报 200 且字段完整；未带 token 401 | 通过 |
| 盘点与作废限制 | `/mini/checks` 创建→录实盘→审核成功；`/mini/orders/check/{id}/void` 固定 400「盘点单不支持作废」 | 通过 |

后端集成测试（任务 15 已提交）：`./scripts/mvn.sh -f backend/pom.xml test -Dtest='Mini*IT'` → 17/17 通过（`MiniAuthIT` 6、`MiniApiIT` 8、`MiniPermissionIT` 2、`MiniDevLoginDisabledIT` 1）。

## 3. 微信开发者工具 CLI 打开尝试

执行命令：

```bat
F:\wexinkaifa\微信web开发者工具\cli.bat open --project F:\2\erp\miniapp
```

实际输出（失败，属工具侧配置限制，非项目代码问题）：

```text
- initialize

(node:22500) [DEP0040] DeprecationWarning: The `punycode` module is deprecated. ...
✖ initialize

[error] IDE service port disabled. To use CLI Call, please enter y to confirm enabling CLI capability, or manually open IDE -> Settings -> Security Settings, and set Service Port On.
[error] 工具的服务端口已关闭。要使用命令行调用工具，请手动打开工具 -> 设置 -> 安全设置，将服务端口开启。

[info] 退出
```

结论：开发者工具已安装且可执行，但「服务端口」处于关闭状态，CLI 无法远程打开项目；按提示需人工在 IDE 中开启服务端口后才能自动化。未修改开发者工具用户配置，改由下方人工验收步骤覆盖真机模拟器验证。

## 4. 人工验收步骤清单（微信开发者工具）

> 前置：① 启动 Redis 虚拟机（`check-env.sh` Redis PASS）；② 启动后端 `bash scripts/dev-backend.sh`（默认 `dev` profile，库 `lighterp`，`wechat.mock=true`，端口 8080）；③ `miniapp/utils/request.js` 的 `BASE_URL` 为 `http://localhost:8080/api`，开发者工具已勾选「不校验合法域名」（`project.config.json` 已设 `urlCheck: false`）。

1. **打开项目**：微信开发者工具 → 导入项目 → 目录选 `F:\2\erp\miniapp`，AppID 选「测试号」（`touristappid`），点「导入」。
2. **编译检查**：点击「编译」，控制台无编译错误；`app.js` 加载正常；底部 4 个 tab（首页 / 库存 / 单据 / 我的）显示。
3. **登录（开发模式）**：
   - 未登录应自动进入 `pages/login/login`；
   - 点击「开发模式账号密码登录」，输入 `warehouse` / `123456` → 进入首页（tab 首页）；
   - 错误密码应 toast 提示「用户名或密码错误」；故意输错 5 次锁定 10 分钟（`sys_login_log` 有失败记录）。
4. **工作台（首页）**：显示今日销售/采购、库存预警数、库存总值、近 7 天趋势图（`mini-chart`）与快捷入口；入口按角色权限过滤（仓管员可见扫码入库/出库、盘点；销售员可见移动开单）。
5. **库存查询**：tab「库存」→ 关键字搜索 `P001` 有结果；点击商品进入 `pages/stock/detail` 展示各仓库存与最近流水；条码 `6900000000001` 可定位到商品。
6. **扫码入库**：
   - 首页 →「扫码入库」→ 选供应商（S001 广州盛达…）、仓库（主仓库）→ 输入/模拟扫码商品 `P001`、数量 `2`、单价 `22` → 提交；
   - 提示成功后「单据」页采购分组出现新单 `CG…`；PC 端「库存查询」中主仓库 P001 数量 +2。
7. **扫码出库（仓管员）**：扫码出库选客户、仓库、商品 P001 数量 1 → 提交成功；库存 -1。
8. **移动开单（销售员）**：退出改用 `sales` / `123456` 登录 → 首页「移动开单」→ 选客户 C001、主仓库、商品 P002、数量 1、价格 48 → 提交成功；销售单列表可见。
9. **盘点**：
   - 仓管员登录 →「盘点」→ 新建盘点单（门店仓）→ 进入详情录入实盘数量 → 保存 → 审核；
   - 审核后 PC 端库存与实盘一致；对盘点单执行作废应提示「盘点单不支持作废」。
10. **单据**：单据 tab 支持采购/销售/库存分组切换与状态筛选；点击卡片进入详情；已审核采购单可作废（作废后库存回退，PC 端核对）。
11. **经营简报**：改用 `boss` / `123456` 登录 → 首页可见「经营简报」→ 展示今日/本月销售、毛利、库存总值、应收应付与 Top5；`warehouse` 角色不应看到该入口（后端 403 兜底）。
12. **我的（个人中心）**：显示昵称、角色、默认仓库；修改密码流程可用（改后旧 token 失效，需重新登录）；退出登录后回到登录页。
13. **真机预览（可选）**：开发者工具「预览」生成二维码，微信扫码真机打开；真机不能访问 `localhost`，需把 `miniapp/utils/request.js` 的 `BASE_URL` 临时改为宿主局域网 IP（如 `http://192.168.16.99:8080/api`）并在手机端允许明文 HTTP。

验收结论（人工填写）：□ 通过　□ 不通过（备注：__________）
