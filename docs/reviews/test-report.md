# LightERP 测试报告（任务 17）

- 报告日期：2026-12-19
- 测试环境：Windows 11 + Git Bash；Java 17.0.8.1（OpenJDK）；Node v24.9.0；Maven（本地 `.tools/maven`，经 `scripts/mvn.sh`）；MySQL 9.5.0（127.0.0.1:3306，`root`）；Redis 6.2.6（VM 192.168.8.131:6379，认证已通过）；Chrome（Playwright `channel: 'chrome'`）；微信开发者工具 CLI（`F:\wexinkaifa\微信web开发者工具\cli.bat`，服务端口关闭，见 `docs/reviews/miniapp-verification.md` 人工验收清单）。
- 环境预检：`bash scripts/check-env.sh` → **ALL PASS**（Java/Node/Maven/MySQL/Redis 可连接；端口 8080、5173 空闲）。
- 所有日志与中间产物落 `F:/2/erp/.cache/tmp/`（不落 C 盘、不入库）。

## 一、总览

| 层级 | 命令 | 用例数 | 通过 | 失败/错误/跳过 | 通过率 | 证据 |
| --- | --- | --- | --- | --- | --- | --- |
| 后端单元 + 集成测试 | `bash scripts/mvn.sh -f backend/pom.xml test -Dtest='*Test,*IT'` | 188 | 188 | 0 / 0 / 0 | 100% | `.cache/tmp/verify-backend.log`、`backend/target/surefire-reports/*.txt` |
| 前端单元测试（Vitest） | `cd frontend && npm run test:run` | 83（14 个文件） | 83 | 0 | 100% | `.cache/tmp/verify-frontend.log` |
| 前端生产构建 | `cd frontend && npx vite build` | — | 通过（2362 modules，built in 1.07s） | — | — | `.cache/tmp/verify-frontend.log` |
| E2E（Playwright） | `bash scripts/e2e.sh` | 44（8 个 spec 文件） | 44 | 0 | 100% | `.cache/tmp/verify-e2e.log`、`docs/demo/screenshots/` |
| 小程序静态校验 | `bash scripts/miniapp-verify.sh` | json=22 js=24 wxml=18 pages=13 components=5 | PASS | 0 | 100% | `.cache/tmp/verify-miniapp.log` |
| 一键回归汇总 | `bash scripts/verify.sh` | 上述四项 | `VERIFY ALL PASS` | — | — | `.cache/tmp/verify-summary.log` |

`scripts/verify.sh` 汇总输出（本次运行）：

```
[PASS] backend-tests    exit=0  [INFO] BUILD SUCCESS
[PASS] frontend         exit=0  ✓ built in 1.07s
[PASS] e2e              exit=0  == E2E 结束：exit code = 0 ==
[PASS] miniapp          exit=0  PASS
VERIFY ALL PASS
```

> 说明：`scripts/verify.sh` 的 E2E 步骤会重新截图（`screenshots.spec.js` 写 `docs/demo/screenshots/`），运行后用 `git checkout -- docs/demo/screenshots` 还原为已提交版本（截图内容差异来自演示数据/时间戳，非功能变化）。

## 二、后端测试明细（188 项，37 个测试类）

| 测试类 | 用例数 | 关注点 |
| --- | --- | --- |
| `common.GlobalExceptionHandlerTest` | 2 | 新增：上传超容器上限 → 400；唯一键冲突 → 409 且不回显内部约束名 |
| `common.JsonUtilsTest` | 4 | JSON 序列化格式（日期、Long 等） |
| `common.ResultTest` | 6 | 统一返回体 R/Result 构造 |
| `common.SeqServiceTest` | 5 | 单号生成（Redis 自增 + 回退） |
| `common.StrUtilsTest` | 5 | LIKE 转义、密码脱敏、截断 |
| `module.basic.BasicCrudIT` | 6 | 分类树、商品 CRUD/筛选/条码/权限、客户/供应商、仓库默认唯一与缓存驱逐 |
| `module.basic.FileUploadIT` | 6 | 合法 PNG、伪造魔数、exe/错误 Content-Type、>2MB、路径穿越、无权限 |
| `module.basic.ProductImportExportIT` | 5 | 商品 Excel 导入结果（成功/失败行）、导出可读回 |
| `module.finance.FinancePaymentIT` | 3 | 收付款数据范围强制过滤、越权详情 403、关键字转义、分页 |
| `module.inventory.AdjustIT` | 6 | 调整正/负明细审核与流水、自动价/指定价、作废反向、校验、权限；新增缓存驱逐回归 |
| `module.inventory.CheckIT` | 5 | 盘点快照、唯一草稿、实盘录入、审核按实时库存重算、不可作废、权限；新增缓存驱逐回归 |
| `module.inventory.ConcurrentStockIT` | 2 | 多线程并发入库/出库行锁与均价 |
| `module.inventory.StockServiceIT` | 9 | `stockIn/stockOut` 移动加权平均、流水、库存不足、事务 MANDATORY |
| `module.inventory.TransferIT` | 6 | 调拨审核/作废成本传递、不足回滚、权限；新增缓存驱逐回归 |
| `module.inventory.WarningIT` | 3 | 缺货/积压预警、筛选、库存查询、流水 |
| `module.inventory.service.StockCalculatorTest` | 8 | 金额/均价计算纯函数 |
| `module.miniapp.MiniApiIT` | 8 | dev-login、profile/home/options、扫码入出库、移动开单、单据列表/详情/作废、盘点流、库存条码 |
| `module.miniapp.MiniAuthIT` | 6 | 微信登录绑定流、ticket 过期/重放、openid 占用、改密撤销、登出 |
| `module.miniapp.MiniDevLoginDisabledIT` | 1 | `wechat.mock=false` 时 dev-login 403 |
| `module.miniapp.MiniPermissionIT` | 2 | 5 角色 × 接口 200/403/401、盘点作废 400 |
| `module.purchase.PurchaseConcurrentReturnIT` | 1 | 并发退货防超退 |
| `module.purchase.PurchaseFlowIT` | 1 | 采购全流程（非事务） |
| `module.purchase.PurchaseOrderIT` | 10 | 采购草稿/审核入库/作废冲销/付款/删除/权限（含付款后清看板缓存断言） |
| `module.purchase.PurchaseReturnIT` | 7 | 退货可退口径、成本、超量拒绝、作废（含清缓存断言） |
| `module.report.ReportIT` | 10 | 看板指标/缓存/TTL、简报 7 日趋势、进销存汇总/销售/采购/毛利/应收应付、导出 Excel 可读回、导出权限（本次收紧） |
| `module.sales.SalesConcurrentIT` | 1 | 并发出库防超卖 |
| `module.sales.SalesFlowIT` | 1 | 销售全流程（非事务） |
| `module.sales.SalesOrderIT` | 10 | 销售草稿/审核出库成本回填/不足回滚/作废/收款/权限；新增缓存驱逐回归 |
| `module.sales.SalesReturnIT` | 8 | 可退口径、审核成本取原单、作废反向、字段固定、权限；新增缓存驱逐回归 |
| `module.sales.SalesRollbackIT` | 1 | 库存不足整单回滚（非事务真实提交/回滚） |
| `module.system.AuthIT` | 13 | 验证码、登录、锁定、限流、info、改密、登出、篡改 token、登录日志；新增 XFF 限流绕过与日志 IP 回归 |
| `module.system.SystemRoleIT` | 5 | 角色 CRUD、分配菜单即时生效、删除保护、菜单树 CRUD |
| `module.system.SystemUserIT` | 6 | 用户分页/CRUD/分配角色/重置密码/禁用撤销 token/保护规则/越权 |
| `security.JwtTokenProviderTest` | 5 | JWT 生成/解析/篡改/过期/短密钥 |
| `security.PermissionServiceTest` | 5 | `hasPerm`/`hasAnyPerm`/ADMIN 通配/匿名 |
| `security.ProdConfigSecurityTest` | 1 | 新增：prod 配置无默认 JWT/DB/Redis 密码、mock 关闭、Swagger 关闭 |
| `security.SecurityHardeningIT` | 5 | 新增：超大分页钳制、XSS 载荷、管理端 403/401、IDOR、SQL 注入字符 |

`mvn ... test -Dtest='*Test,*IT'` 汇总（surefire）：**Tests run: 188, Failures: 0, Errors: 0, Skipped: 0**，`BUILD SUCCESS`。

### 本次（任务 17）新增与修改的测试（TDD 红→绿记录）

| 测试 | 先失败的表现（RED） | 修复后 |
| --- | --- | --- |
| `SalesOrderIT#auditAndVoidEvictReportCache` 等 5 个缓存驱逐回归 | 6 项测试失败（`AuthIT` + 5 个单据 IT），断言 `dashboard/brief` key 仍存在 | 5 个 service 审核/作废后清缓存 → 通过 |
| `AuthIT#forgedForwardedHeaderCannotBypassRateLimitNorPolluteLoginLog` | 伪造不同 XFF 时第 21 次仍未被限流（期望 429 实际 400）、日志 IP 为伪造值 | `ClientIpResolver` 默认取 `remoteAddr` → 通过 |
| `ReportIT#exportReportsXlsxAndPermissions`（修改断言） | PURCHASER 导出 sales/profit 返回 200（期望 403） | `ReportController#requireReportViewPerm` → 通过 |
| `GlobalExceptionHandlerTest`（2 项） | `handleUpload`/`handleDuplicate` 不存在，编译失败（红） | 新增两个处理器 → 通过 |
| `ProdConfigSecurityTest` | `application-prod.yml` 含开发默认密钥占位符（`${LIGHTERP_JWT_SECRET:...}`），断言失败 | prod 改为无默认值占位符 → 通过 |
| `SecurityHardeningIT`（5 项） | 随功能实现直接通过（IDOR 用例初版用 warehouse 角色有 `sales:order:query` 导致 200，改用 purchaser 角色后通过——属测试造数修正，不是产品缺陷） | 5/5 通过 |

## 三、前端单元测试（Vitest，83 项 / 14 个文件）

| 文件 | 覆盖内容 |
| --- | --- |
| `chart-option.spec.js` | 看板趋势/日聚合柱状图 option 生成 |
| `check-detail.spec.js` | 盘点详情行、实盘录入、差异标签、审核按钮状态 |
| `format.spec.js` | 金额/数量/单价/日期格式化 |
| `hasPerm.spec.js` | `v-hasPerm` 指令显隐 |
| `login.spec.js` | 登录页表单校验、验证码、提交与错误提示 |
| `menu-tree.spec.js` | 菜单树工具函数 |
| `miniapp-logic.spec.js` | 小程序 `miniapp/utils/logic.js` 全部纯函数（`parseScan`、`lineAmount`、`sumItems`、`calcDiff`、`buildHomeEntries`、`buildTrendData`、`buildOrderQuery`、`buildItemsPayload`、格式化、`hasPerm`） |
| `order-item-table.spec.js` | 单据明细行编辑（商品选择、数量/单价、行金额、合计） |
| `order-list.spec.js` | 单据列表状态、筛选、分页 |
| `product-page.spec.js` | 商品页 CRUD、导入结果、导出、校验 |
| `report-page.spec.js` | 报表页 groupBy 切换、查询、导出调用、应收抽屉 |
| `tree.spec.js` | 树工具函数（扁平化、叶子判定） |
| `user-page.spec.js` | 用户页分配角色弹窗、启停、重置密码 |
| `user.spec.js` | 用户 store（landingPath、角色、权限判断、登出清态） |

结果：`Test Files 14 passed (14)`，`Tests 83 passed (83)`；`vite build` 成功（2362 modules，1.07s）。

## 四、E2E（Playwright，44 项 / 8 个 spec）

环境与前置：`scripts/e2e.sh` 自动重建 `lighterp_e2e`（schema + init + demo）、清空 E2E Redis DB 14、打包并启动后端（`--spring.profiles.active=e2e`，8080）与 Vite（5173），结束后清理进程。E2E 登录为**真实登录**（图形验证码答案从 Redis DB 14 读取），仅微信 `code2session` 用 e2e 的 `wechat.mock=true`。

| Spec 文件 | 用例数 | 覆盖内容 |
| --- | --- | --- |
| `01-auth.spec.js` | 7 | 未登录跳转带回跳、验证码错误提示并自动刷新、点击验证码刷新、密码错误停留登录页、管理员真实登录落看板（9 张指标卡、菜单、用户名）、登录后回跳 redirect、退出清 token 后保护路由跳登录 |
| `02-basic.spec.js` | 6 | 商品新增/编辑、导出 Excel 下载（文件名 + PK 头）、导入 xlsx 结果（成功 1 失败 1，含错误文案）、`%_` 关键字 0 行、分类树/供应商选项接口 |
| `03-purchase-sales.spec.js` | 4 | 采购新建→审核→库存 +5→付款；采购草稿删除；销售新建→审核→库存 −3→收款；销售作废回补库存 |
| `04-inventory.spec.js` | 6 | 库存查询 + 详情抽屉、流水页带入 productId、预警三 tab、调整单审核生效库存 +3、盘点创建→实盘录入→差异→审核、调拨审核两仓一减一加 |
| `05-report.spec.js` | 6 | 老板看板 9 指标卡/图表 canvas/最近单据、跳预警页；进销存汇总/销售/采购/毛利/应收应付加载、导出下载与明细抽屉 |
| `06-rbac.spec.js` | 6 | SALES/WAREHOUSE/PURCHASER/BOSS 落地页与菜单可见性、直接访问受限路由落 403 页；接口级匿名 401、SALES 越权 403、WAREHOUSE 写采购单 403 |
| `07-mini-api.spec.js` | 6 | dev-login、profile/home/options、扫码入库与 PC 库存一致、销售员移动开单与 scan/out 403、跨角色权限隔离、盘点创建→实盘→审核→作废 400 |
| `screenshots.spec.js` | 3 | 管理员视角 34 张、多角色视角 5 张（含 403 页），共 39 张截图；产物校验 ≥39 张且每张 >5KB |

结果：`44 passed (2.8m)`，exit code 0。

截图产物：`docs/demo/screenshots/` 共 39 张（3.4 MB），文件名从 `01-login.png` 到 `39-error-403.png`，全部在 `screenshots.spec.js` 第三用例中做了数量与大小校验。

## 五、小程序验证

- **静态校验**（`bash scripts/miniapp-verify.sh`）：`miniapp-verify: json=22 js=24 wxml=18 pages=13 components=5` → **PASS**。检查：全部 JSON 可解析、JS 语法（`node --check`）、WXML 标签配对、`app.json` 页面与文件一一对应、`usingComponents` 引用存在、`wx.navigateTo/switchTab/reLaunch` 路由目标已注册。
- **接口级验证**：后端 `MiniAuthIT`（6）、`MiniApiIT`（8）、`MiniPermissionIT`（2）、`MiniDevLoginDisabledIT`（1）共 17 项通过；E2E `07-mini-api.spec.js` 6 项通过（见上表）。
- **微信开发者工具 CLI**：`cli.bat open --project F:\2\erp\miniapp` 因 IDE 服务端口关闭失败（原始输出与 13 步人工验收清单见 `docs/reviews/miniapp-verification.md`）。**这是本报告中唯一无法自动化的部分**，需人工在开发者工具中按清单验收。

## 六、审查与修复后的回归确认

| 项 | 命令 | 结果 |
| --- | --- | --- |
| 目标测试（先红） | `bash scripts/mvn.sh -f backend/pom.xml -q test -Dtest='AuthIT,SalesOrderIT,SalesReturnIT,AdjustIT,CheckIT,TransferIT'` | exit=1，48 项中 6 失败 |
| 目标测试（修复后） | 同上 | exit=0 |
| 导出权限（先红） | `... -Dtest='ReportIT#exportReportsXlsxAndPermissions'` | exit=1（PURCHASER 返回 200） |
| 导出权限（修复后） | `... -Dtest='ReportIT'` | exit=0 |
| 新增安全测试 | `... -Dtest='SecurityHardeningIT,AuthIT,GlobalExceptionHandlerTest,ProdConfigSecurityTest'` | exit=0 |
| 全量后端 | `... -q test -Dtest='*Test,*IT'` | 188 / 188 |
| 一键回归 | `bash scripts/verify.sh` | `VERIFY ALL PASS`（backend-tests / frontend / e2e / miniapp 四项 PASS） |

## 七、已知限制与未自动化项

1. 微信开发者工具真机/模拟器 UI 验收未自动化（CLI 服务端口关闭），已提供 13 步人工清单。
2. 演示数据以 2026-12-19 为基准生成；若在 2026-12-20 之后运行 E2E 的看板「今日」断言或演示，需重新执行 `python scripts/gen_demo_data.py --date <当天> --out sql/03_demo_data.sql` 并重新拼接 `sql/lighterp.sql`（账本 T16 Ruling 已记）。
3. 依赖漏洞扫描（dependency-check / `npm audit`）未纳入 `verify.sh`（安全报告 L-01）。
4. E2E 依赖本机已启动的 Redis 虚拟机（192.168.8.131:6379，密码来自 `.cache/env.local.sh`）与 MySQL（127.0.0.1:3306）。
5. 未做性能压测；并发正确性由 `ConcurrentStockIT`、`SalesConcurrentIT`、`PurchaseConcurrentReturnIT` 覆盖，不包含吞吐指标。
