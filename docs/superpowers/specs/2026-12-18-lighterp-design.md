# 轻舟进销存（LightERP）设计文档

- 文档状态：待审批
- 日期：2026-12-18
- 项目性质：本科毕业设计（基于 SpringBoot + Vue + 微信小程序的轻量级进销存 ERP 系统设计与实现）

## 1. 意图与背景

### 1.1 要做什么

面向中小商贸企业（批发、零售、小型仓储），实现一套**轻量级进销存 ERP 系统**，覆盖「采购 → 入库 → 库存 → 销售 → 出库 → 收付款 → 报表」的完整业务闭环，并通过微信小程序把**扫码出入库、移动开单、盘点、经营简报**带到手机端。

系统由三端组成：

| 端 | 技术 | 使用者 | 定位 |
|----|------|--------|------|
| 管理后台（PC） | Vue 3 + Vite + Element Plus + Pinia + ECharts | 管理员、采购员、销售员、仓管员、老板 | 全部业务的完整管理操作与报表 |
| 后端服务 | Spring Boot 3.5 + MyBatis-Plus + Redis + MySQL | — | 统一 REST API、权限、缓存、事务 |
| 微信小程序 | 原生微信小程序（WXML/WXSS/JS） | 仓管员、业务员（销售员）、老板 | 多角色移动办公 |

### 1.2 为什么做

- 毕业设计选题：需要完整体现需求分析 → 设计 → 实现 → 测试 → 审查 → 演示的软件工程全过程。
- 进销存是管理信息系统的经典题目：业务规则真实（库存一致性、成本核算、单据状态机、权限），又能用有限的页面讲清楚。
- 「轻量级」的含义：单体部署（一个 jar）、只用 MySQL + Redis、不使用消息队列/搜索引擎/微服务；中小商家一台普通服务器就能跑。

### 1.3 成功标准

1. 三端可独立启动并完成闭环演示：采购入库 → 库存增加 → 销售出库 → 库存减少 → 毛利与应收应付报表正确。
2. 核心业务有自动化测试（TDD）：后端单元测试 + 集成测试（MySQL + Redis 真实环境）、前端单元测试、Playwright 端到端测试，全部通过。
3. 产出 Superpowers 全流程文档：设计文档、实现计划、代码审查报告、安全审查报告、测试报告、演示视频。
4. 代码可读、有明显的工程规范（统一返回体、全局异常、参数校验、权限注解、日志）。

## 2. 目标 / 非目标 / 反目标

### 2.1 目标

**业务功能**
- 系统管理：登录（图形验证码 + 失败锁定）、RBAC（用户/角色/菜单与按钮权限）、操作日志、登录日志、个人中心。
- 基础资料：商品分类、商品档案（条码、规格、单位、参考价、安全库存上下限）、客户、供应商、仓库。
- 采购管理：采购入库单（草稿→审核入库→作废）、采购退货单（关联原采购单）、付款登记。
- 销售管理：销售出库单（草稿→审核出库→作废）、销售退货单（关联原销售单）、收款登记。
- 库存管理：实时库存查询、库存流水、库存调整单、库存盘点单、库存调拨单、库存预警。
- 报表中心：经营看板、进销存汇总、销售报表、采购报表、毛利报表、应收应付报表；支持 Excel 导出。
- 微信小程序（多角色）：微信授权登录（含开发环境 mock 模式）、工作台（按角色展示入口）、库存查询、扫码入库、扫码出库、移动开单、盘点、单据列表/详情/作废、经营简报（老板）、个人中心。

**技术目标**
- Redis 有明确、可讲清的使用场景：登录态与登出黑名单、图形验证码、登录失败锁定、单据编号生成、看板/简报缓存、基础资料缓存、接口防重复提交。
- 库存并发安全：同仓库同商品并发出入库不超卖、不丢更新；重复审核不重复扣减。
- 移动加权平均成本核算，销售出库记录成本价，支撑毛利报表。
- 所有写操作有权限校验；敏感操作写操作日志。

### 2.2 非目标（本期不做）

- 不做批次/序列号/效期管理（按「仓库 + 商品」维度管理库存）。
- 不做多租户、多公司账套。
- 不做审批流引擎（审核为单人一步审核）。
- 不做财务总账、发票、税务；应收应付为业务台账级别的轻量处理。
- 不做在线支付（收款/付款为线下登记的记录）。
- 不做消息推送、WebSocket 实时大屏。
- 不做 PC 端与小程序端的统一账号注册（账号只能由管理员创建并分配给角色）。

### 2.3 反目标（技术上能用也会判失败的情况）

- 引入 RabbitMQ、Elasticsearch、Kafka、Nacos、Seata 等重中间件，或拆成多个微服务。
- 为了「炫技」而堆砌设计模式、过度抽象，牺牲可读性。
- 代码里写死大量 mock 数据绕过真实数据库，或用静态页面充当「已完成」。
- 只有 happy path：不做参数校验、不做异常处理、不做权限校验。
- 任何项目文件、依赖缓存、工具安装写到 C 盘。

## 3. 约束

### 3.1 技术约束

| 项 | 选定 | 说明 |
|----|------|------|
| 后端语言 | Java 17 | 本机 OpenJDK 17.0.8 |
| 后端框架 | Spring Boot 3.5.16 | 与用户本机既有项目一致 |
| ORM | MyBatis-Plus 3.5.19（spring-boot3-starter） | 减少 CRUD 样板，复杂报表手写 XML SQL |
| 安全 | Spring Security 6 + JJWT（HS256） | 无状态 JWT + Redis 登录态 |
| 数据库 | MySQL 9.5.0（本机 127.0.0.1:3306，root/root） | 新建独立库 `lighterp` 与 `lighterp_test`，不动已有库 |
| 缓存 | Redis 6.2.6（虚拟机 192.168.8.131:6379） | 用户提供的虚拟机 Redis；认证密码由 `LIGHTERP_REDIS_PASSWORD` 注入，开发环境默认值见 `application-dev.yml`（已实测 `PING → PONG`） |
| 接口文档 | springdoc-openapi 2.10.2 | 开发环境可访问 Swagger UI |
| Excel | EasyExcel 4.0.3 | 商品导入导出、报表导出 |
| 工具库 | Lombok、Hutool 5.8.48（按需使用） | 不滥用 |
| 管理后台 | Vue 3.5 + Vite 8 + Element Plus 2.14 + Pinia 4 + Vue Router 5 + Axios + ECharts 6 | Node 24.9 |
| 前端测试 | Vitest 5 + @vue/test-utils + Playwright 1.66（channel=chrome，复用本机 Chrome） | |
| 小程序 | 原生微信小程序 | 微信开发者工具位于 `F:\wexinkaifa\微信web开发者工具` |
| 构建 | Maven 3.10（复制到 `F:\2\erp\.tools\maven`） | 不依赖 C 盘 `~/.m2` |

### 3.2 环境与磁盘约束

- **所有文件不落 C 盘**：项目代码在 `F:\2\erp`；Maven 本地仓库 `F:\2\erp\.cache\maven-repo`；npm cache `F:\2\erp\.cache\npm-cache`；Playwright 浏览器缓存 `F:\2\erp\.cache\ms-playwright`（实际使用系统 Chrome channel，避免下载）；Python 依赖 `F:\2\erp\.tools\pylib`；临时目录 `F:\2\erp\.cache\tmp`；上传文件目录 `F:\2\erp\.cache\uploads`（运行期可配置）。
- 本机无全局 Maven：使用 `F:\2\erp\.tools\maven\bin\mvn`（脚本封装在 `scripts/` 中，设置 `-Dmaven.repo.local` 与 `MAVEN_OPTS=-Djava.io.tmpdir=...`）。
- 「不落 C 盘」范围界定：项目源码、构建产物（`target/`、`dist/`、`node_modules/`）、Maven 仓库、npm 缓存、Playwright 输出与浏览器用户数据目录、Python 依赖、临时目录 `TMP/TEMP`、日志、上传文件、测试/演示数据库数据（MySQL 数据目录已在 `F:\mysql`）全部在 F 盘。微信开发者工具与 Chrome 自身安装/用户配置目录属于预装软件，不在控制范围（项目不主动向 C 盘写入项目文件）。
- GitHub 直连不可达；PyPI、npm、Maven Central 可达。避免依赖 GitHub 下载的包。
- 用户手动启动的虚拟机 Redis 可能离线：后端启动不强制连接 Redis（懒连接）；若 Redis 不可用给出清晰错误日志。测试与演示前需确保虚拟机开机。

### 3.3 流程约束

- 按 Superpowers 流程：brainstorming → writing-plans → 执行计划（TDD）→ code review → security review → verification-before-completion → 演示视频。
- 本地 `git init`，每个阶段提交一次，便于审查与回溯；不推送到任何远端。

## 4. 角色与权限

### 4.1 角色

| 角色 | 编码 | 说明 |
|------|------|------|
| 超级管理员 | `ADMIN` | 全部权限；内置账号 `admin`，不可删除/禁用 |
| 采购员 | `PURCHASER` | 采购入库、采购退货、付款登记；供应商/商品/仓库只读；采购报表 |
| 销售员 | `SALES` | 销售出库、销售退货、收款登记；客户/商品/仓库只读；销售报表；小程序移动开单 |
| 仓管员 | `WAREHOUSE` | 库存查询/流水/调整/盘点/调拨/预警；商品与仓库只读；小程序扫码出入库、盘点 |
| 老板 | `BOSS` | 看板、全部报表；业务单据与库存只读；小程序经营简报 |

### 4.2 权限模型

- 菜单表 `sys_menu` 同时承载：目录（M）、菜单（C）、按钮/接口权限点（F）。
- 权限标识 `perms` 命名：`模块:资源:动作`，例如 `basic:product:list`、`purchase:order:audit`、`mini:stock:scan`。
- 后端：Spring Security 方法级校验 `@PreAuthorize("@ss.hasPerm('purchase:order:audit')")`；登录用户权限集合来自角色关联菜单（`sys_role_menu`）。
- 前端 PC：登录后 `GET /api/auth/info` 返回 `user`、`roles`、`perms[]`、`menus[]`（当前角色可见菜单树）；路由 `meta.perm` 与 `v-hasPerm` 指令控制菜单、按钮、路由访问。
- 小程序：`GET /api/mini/profile` 返回 `perms[]` 与 `roleCodes[]`，页面入口按权限显示；后端同类接口用 `@PreAuthorize` 二次校验。
- 小程序权限点：`mini:stock:view`（管理层可看）、`mini:stock:scan`（仓管/管理员：扫码出入库）、`mini:check:do`（仓管/管理员：盘点）、`mini:sale:create`（业务员/管理员：移动开单）、`mini:order:void`（仓管/管理员：作废）、`mini:report:view`（老板/管理员：经营简报）、`mini:order:view`（所有角色：查看单据）。

### 4.3 角色权限矩阵（概要）

| 功能域 | ADMIN | PURCHASER | SALES | WAREHOUSE | BOSS |
|--------|:-:|:-:|:-:|:-:|:-:|
| 系统管理 | 增删改查 | — | — | — | — |
| 基础资料维护 | ✔ | 只读 | 只读 | 只读 | 只读 |
| 采购入库/退货/付款 | ✔ | ✔ | — | 只读 | 只读 |
| 销售出库/退货/收款 | ✔ | — | ✔ | 只读 | 只读 |
| 库存查询/流水/预警 | ✔ | 只读 | 只读 | ✔ | 只读 |
| 库存调整/盘点/调拨 | ✔ | — | — | ✔ | 只读 |
| 看板/全部报表 | ✔ | 采购报表 | 销售报表 | 库存报表 | ✔ |
| 小程序：扫码出入库/盘点 | ✔ | — | — | ✔ | — |
| 小程序：移动开单 | ✔ | — | ✔ | — | — |
| 小程序：经营简报 | ✔ | — | — | — | ✔ |
| 小程序：单据查看/库存查询 | ✔ | ✔ | ✔ | ✔ | ✔ |
| 小程序：单据作废 | ✔ | — | — | ✔ | — |

> 具体权限点数据以 `sql/02_init_data.sql` 的 `sys_menu` 为准，矩阵用于校验种子数据与接口注解是否一致。

### 4.4 页面可见性与数据范围（补全约定）

- **数据范围**：系统不做行级数据隔离（同一角色/不同角色均可看到全部客户的业务数据），仅对收付款记录按角色过滤：`SALES` 只能查看收款记录（type=1），`PURCHASER` 只能查看付款记录（type=2），`WAREHOUSE`/`BOSS`/`ADMIN` 可查看全部；后端强制按登录用户角色过滤，忽略越权查询参数。
- **登录落地页**：`ADMIN`/`BOSS` → `/dashboard`；`PURCHASER` → `/purchase/order`；`SALES` → `/sales/order`；`WAREHOUSE` → `/inventory/stock`。多角色用户按「最宽权限」判断（含 ADMIN/BOSS 则进 `/dashboard`）。
- **PC 看板与报表页面权限**（`meta.perm`）：

| 页面 | 权限标识 | ADMIN | BOSS | PURCHASER | SALES | WAREHOUSE |
|------|---------|:-:|:-:|:-:|:-:|:-:|
| 经营看板 `/dashboard` | `report:dashboard:view` | ✔ | ✔ | — | — | — |
| 进销存汇总 `/report/stock-summary` | `report:stock:view` | ✔ | ✔ | ✔ | ✔ | ✔ |
| 销售报表 `/report/sales` | `report:sales:view` | ✔ | ✔ | — | ✔ | — |
| 采购报表 `/report/purchase` | `report:purchase:view` | ✔ | ✔ | ✔ | — | — |
| 毛利报表 `/report/profit` | `report:profit:view` | ✔ | ✔ | — | ✔ | — |
| 应收应付 `/report/receivable` | `report:receivable:view` | ✔ | ✔ | — | ✔ | — |
| 库存预警 `/inventory/warning` | `inventory:warning:list` | ✔ | ✔ | ✔ | ✔ | ✔ |

- **小程序扫码入库/出库的权限模型**：小程序接口使用独立的权限点 `mini:stock:scan`（授予 ADMIN 与 WAREHOUSE），不复用 PC 端 `purchase:order:add` / `sales:order:add`。小程序 `scan/in` 内部调用采购入库单服务（参数 `isMiniapp=true` 跳过 PC 权限注解，但由接口层 `@PreAuthorize("@ss.hasPerm('mini:stock:scan')")` 把关），生成并立即审核采购入库单（经办人=当前登录用户）；`scan/out` 同理调用销售出库单服务（权限点 `mini:sale:create` 或 `mini:stock:scan` 任一：`scan/out` 要求 `mini:stock:scan`，`sale/create` 要求 `mini:sale:create`，内部都走销售出库单服务）。单据的创建人不限角色，PC 端列表按全部单据展示。
- **单据作废接口权限**：小程序 `POST /mini/orders/{group}/{id}/void` 要求 `mini:order:void`（ADMIN/WAREHOUSE）；`group` 支持的作废规则遵循 5.10（盘点单已审核不可作废，返回业务错误）。

## 5. 业务流程与单据状态机

### 5.1 单据通用状态

所有业务单据采用同一套状态机：

```
          保存草稿                审核                  作废
 (新建) ──────────► 0 草稿 ──────────► 1 已生效 ──────────► 2 已作废
                      │                  ▲
                      └── 删除(物理/逻辑删除草稿)         
```

- `0 草稿`：可编辑、可删除；**不影响库存**。
- `1 已生效`：审核通过时在一个数据库事务中完成「单据状态更新 + 库存变更 + 库存流水 + 往来金额变化」；不可再编辑；可作废。
- `2 已作废`：作废时在同一事务中生成**反向库存流水**并把库存改回（「冲销」），往来金额同步冲回；不可恢复。
- 审核/作废操作对单据行加 `SELECT ... FOR UPDATE`，防并发重复审核；接口层另有「防重复提交」（Redis）。
- 生效后的状态流转名按单据类型叫法不同：采购入库=「已入库」，销售出库=「已出库」，退货=「已退货」，盘点/调拨/调整=「已审核」。

### 5.2 采购入库单（`pur_order`）

- 字段：单号、供应商、入库仓库、单据日期、经办人、总数量、总金额、已付金额、状态、备注、创建人/时间、审核人/时间。
- 明细：商品、数量（>0，3 位小数）、单价（≥0，4 位小数）、金额 = 数量 × 单价（2 位小数）。
- **审核（入库）**：对每个明细调用库存服务「入库」：按「移动加权平均」更新 `inv_stock` 与 `avg_cost`；写流水 `采购入库`；时间取审核时间。
- **作废**：对每个明细调用库存服务「出库校验」：若当前库存 < 明细数量，拒绝作废（提示「库存不足，无法作废该单据」）；否则按当前均价出库并写反向流水（备注「采购入库单作废冲销」）。`paid_amount > 0` 或存在未作废（草稿/已生效）的采购退货单时，不允许作废（见 5.11）。
- 删除：仅草稿可删（逻辑删除）。

### 5.3 采购退货单（`pur_return`）

- 必须关联一张**已生效**的采购入库单（`source_order_id`），选择原单明细行；退货仓库固定为原单入库仓库，供应商固定为原单供应商（不可改）。退货数量 ≤ 原数量 − 已退数量；**已退数量 = 该原单下状态为「已生效」的退货单的同商品数量之和（草稿与已作废不计入）**；审核时先锁定原单行并按最新已退数量复核一次，防止并发超退。
- 审核：库存服务「出库」（按当前均价计算成本，写流水 `采购退货`）；供应商应付减少（报表按金额汇总计算，不改原采购单的 total_amount）。
- 作废：反向「入库」，入库成本取退货时记录的成本价（`item.cost_price`），写反向流水 `采购退货`。
- 金额：默认取原采购明细单价，允许修改（不可为负）。

### 5.4 销售出库单（`sal_order`）

- 字段：单号、客户、出库仓库、单据日期、业务员、总数量、总金额、已收金额、状态、备注。
- 明细：商品、数量、单价、金额，**成本价 `cost_price`、成本金额 `cost_amount`** 在审核出库时由库存服务回填。
- **审核（出库）**：逐行调用库存服务「出库」：若可用库存不足则整单回滚并提示「商品【X】库存不足（当前 N，需要 M）」；记录 cost_price = 出库时移动加权平均价；写流水 `销售出库`。
- **作废**：反向「入库」，入库金额 = `cost_amount`（即按原出库成本回补，若期间均价变化不改变原成本），写反向流水 `销售出库`；`received_amount > 0` 或存在未作废的销售退货单时不允许作废（见 5.11）。
- 收款：`fin_payment`（type=1 收款）登记金额 ≤ 总金额 − 已收金额 − 已退金额？ 规则简化：**收款金额 ≤ 总金额 − 已收金额**；退货后的应收可为负（表示应退客户），报表如实展示。

### 5.5 销售退货单（`sal_return`）

- 必须关联一张已生效的销售出库单，退货仓库固定为原单出库仓库，客户固定为原单客户（不可改）。退货数量 ≤ 原数量 − 已退数量（已退数量口径同 5.3：仅统计**已生效**退货单，审核时锁原单行复核）。
- 审核：库存服务「入库」，入库成本价取原销售明细 `cost_price`（无则取当前均价），写流水 `销售退货`；应收减少（报表按金额计算）。
- 作废：反向「出库」，写反向流水。

### 5.6 库存调整单（`inv_adjust`）

- 字段：单号、仓库、调整类型（1 盘盈 / 2 盘亏 / 3 报损 / 4 报溢 / 5 其他）、原因、状态、备注。
- 明细：商品、调整数量（**带符号**，正=增加，负=减少）、成本价（可空）。
- 审核：正数 → 库存服务「入库」（成本价：填写则用填写价，否则当前均价，无均价时用商品参考进价）；负数 → 库存服务「出库」（按当前均价）。流水类型 `调整增` / `调整减`，`biz_type` 备注调整类型。
- 作废：反向流水。
- 用于报损报溢等非盘点场景。

### 5.7 库存盘点单（`inv_check`）

- 新建：选仓库 → 系统对**该仓库当前库存 > 0 的商品**做账面快照生成明细（`book_qty`），也支持手工添加商品行；同一仓库同一时间只允许存在一张未完成（草稿）盘点单。
- 录入：逐行录 `actual_qty`（实盘数，≥0）。
- **审核**：以审核时刻的实时库存为准重新计算 `book_qty` 与差异 `diff_qty = actual_qty − book_qty`；差异 > 0 → 入库（流水 `盘盈`，成本取当前均价，无均价用参考进价）；差异 < 0 → 出库（流水 `盘亏`，按当前均价）；然后置为已审核。为零差异的明细不写流水。
- 作废：仅草稿可作废（已审核状态不允许作废，避免与后续单据冲突；如确需纠正，再发起一次盘点）。

### 5.8 库存调拨单（`inv_transfer`）

- 字段：单号、调出仓库、调入仓库（不能相同）、调拨日期、备注。
- 审核：对每行先「出库」（调出仓，记录 `cost_price` = 调出仓均价，流水 `调拨出库`），再「入库」（调入仓，按 `cost_price` 入库，流水 `调拨入库`）；调出仓库存不足则整单回滚。
- 作废：从调入仓按原成本出库、调出仓按原成本入库（调入仓不足则拒绝作废）。

### 5.9 收付款（`fin_payment`）

- 字段：单号、类型（1 收款 / 2 付款）、关联单据（销售单/采购单）、往来单位、金额、日期、方式（现金/银行转账/微信/支付宝/其他）、备注、创建人/时间。
- 收款：仅针对已生效销售出库单；校验 `已收 + 本次 ≤ 总金额`；更新 `sal_order.received_amount`。
- 付款：仅针对已生效采购入库单；校验 `已付 + 本次 ≤ 总金额`；更新 `pur_order.paid_amount`。
- 记录不可修改/删除（简化），由单号生成器编号。

### 5.10 作废与下游依赖规则（5.11 汇总）

- 采购入库单、销售出库单：仅「已生效」状态可作废；存在**未作废**的退货单（草稿或已生效）时禁止作废，需先作废或删除退货单；存在已付/已收金额 > 0 时禁止作废（收付款记录不可撤销）。
- 退货单、库存调整单、库存调拨单：「已生效」可作废；「草稿」不可「作废」只能删除（草稿不影响库存或往来）。
- 盘点单：仅草稿可删除；已审核不允许作废（如需纠正再次盘点）。
- 所有作废/删除校验均在事务内、锁定单据行后复核状态与下游依赖，防止并发竞态。

### 5.11 核心流程示意

```
采购入库：供应商 ──► 采购入库单(草稿) ──审核──► 库存↑ + 流水 + 应付↑ ──付款──► 应付↓
销售出库：客户   ──► 销售出库单(草稿) ──审核──► 库存↓(校验) + 成本回填 + 流水 + 应收↑ ──收款──► 应收↓
退货     ：原单 ──► 退货单(草稿) ──审核──► 反向库存与往来
盘点     ：仓库 ──► 账面快照 ──录实盘──► 审核(实时库存) ──► 盘盈/盘亏流水
调拨     ：调出仓 ──► 调拨单 ──审核──► 调出仓↓(成本传递) + 调入仓↑
```

## 6. 库存与成本核算模型（核心）

### 6.1 库存表 `inv_stock`

- 唯一键 `(warehouse_id, product_id)`；字段：`quantity DECIMAL(14,3)`、`avg_cost DECIMAL(14,4)`、`update_time`。
- 库存金额 = `quantity × avg_cost`（计算得出，不冗余存储）。
- **约束**：任何出库操作要求 `quantity ≥ 出库数量`，否则抛业务异常 `InsufficientStockException`，整个事务回滚。

### 6.2 移动加权平均公式

- 入库（数量 `q`，金额 `a`）：
  - `newQty = qty + q`
  - `newAvg = (avg_cost × qty + a) / newQty`（四舍五入 4 位小数；`newQty = 0` 时不改均价）
  - 若原 `qty = 0`，默认 `avg_cost = a / q`（若 `a` 未提供，则用商品参考进价）
- 出库（数量 `q`）：
  - 成本价 = 当前 `avg_cost`；成本金额 = `round(avg_cost × q, 2)`（单价 4 位直接乘以后取 2 位）
  - `newQty = qty − q`，均价保持不变
- 精度：数量 3 位小数，单价/成本价 4 位小数，金额 2 位小数，全程 `BigDecimal`，禁止 `double/float`。

### 6.3 并发一致性方案

1. **数据库行锁为主**：`StockService` 所有变更在 `@Transactional(rollbackFor = Exception.class)` 内执行，先 `SELECT ... FOR UPDATE` 锁定 `(warehouse_id, product_id)` 行；不存在时先 `INSERT IGNORE` 再锁定。单据审核同时锁定单据行（状态复核）与库存行。
2. **加锁顺序固定**：多明细单据按 `(warehouse_id, product_id)` 升序依次加锁，避免死锁。
3. **防重复提交**：`@RepeatSubmit` 注解 + Redis `SET NX`（key 含用户 + 方法 + 参数摘要，3 秒过期）拦截双击；数据库状态机兜底（已是已生效的单据再次审核直接报错）。
4. **缓存一致**：库存读走「缓存旁路」（cache-aside）：读 `lighterp:stock:{warehouseId}:{productId}`，写后删缓存；缓存 TTL 60 秒。看板/简报缓存由单据审核/作废/收付款时主动删除。
5. 集成测试包含**并发用例**：N 个线程同时审核多张销售出库单抢同一库存，断言最终库存 = 初始 − 成功单数 × 数量，且流水与库存吻合、无超卖。

### 6.4 库存流水 `inv_flow`

| 字段 | 说明 |
|------|------|
| `id` | 主键 |
| `warehouse_id`, `product_id` | 仓库、商品 |
| `biz_type` | 见下表 |
| `biz_id`, `biz_no` | 来源单据 ID、单号 |
| `direction` | 1 入库 / −1 出库 |
| `quantity` | 数量（正数） |
| `price` | 成本单价（入库价或出库成本价，4 位） |
| `amount` | 金额（2 位） |
| `before_qty`, `after_qty` | 变动前后结存 |
| `oper_id`, `oper_name`, `oper_time` | 经办人、时间 |
| `biz_date` | 来源单据的业务日期（DATE），报表与进销存汇总按此字段统计（见 6.6） |
| `remark` | 备注（如「采购入库单作废冲销」） |

`biz_type` 枚举：1 采购入库、2 采购退货、3 销售出库、4 销售退货、5 调拨出库、6 调拨入库、7 盘盈、8 盘亏、9 调整增、10 调整减。

- 流水只增不改；作废通过追加反向流水体现（同 `biz_type`、方向相反、备注注明冲销，`biz_date` 取原单业务日期）。
- 索引：`(product_id, oper_time)`、`(warehouse_id, oper_time)`、`(biz_type, biz_id)`、`(biz_date)`。

### 6.5 库存预警

- 实时查询：`quantity < product.min_stock` → 缺货预警；`quantity > product.max_stock`（上限 > 0 时）→ 积压预警。
- 范围：按仓库 × 商品（`inv_stock` 与 `bas_product` 关联，`status=1` 且未删除）；库存记录不存在按 0 处理（仅在 min_stock > 0 时列为缺货）。
- **建议补货量**：预警列表中 `suggestQty = max(0, min_stock − quantity)`（缺货）；积压行 `suggestQty = max(0, quantity − max_stock)`，页面标注为「超出上限数量」。
- 看板/小程序简报中的预警数缓存 60 秒，库存变更时删除。

### 6.6 报表与统计口径（统一约定）

**日期口径**：所有报表、看板、简报、单据列表的日期筛选与趋势分组**统一按下单业务日期**（`pur_order.order_date` / `pur_return.return_date` / `sal_order.order_date` / `sal_return.return_date`）统计，**不按审核时间**；`inv_flow` 仅用于库存变动明细与进销存汇总的入库/出库发生额，按 `oper_time` 日期筛选。为此：`inv_flow` 增加 `biz_date DATE` 字段（取值=来源单据业务日期），业务单据明细查询按 `biz_date` 过滤。（业务日期默认为建单当天，允许选择过去日期，但不得晚于今天。）

**单据纳入规则**：所有统计**只纳入已生效单据**；已作废单据及其反向流水不计入销售额/采购额/毛利/应收应付（反向流水用于抵消库存与成本，报表中的库存余额以 `inv_stock` 实时值为准）。草稿不计入任何统计，也不占用可退数量。

**金额口径**：
- 销售额（净额）= Σ 已生效销售出库单金额 − Σ 已生效销售退货单金额。
- 销售成本 = Σ 已生效销售出库明细 `cost_amount` − Σ 已生效销售退货明细 `cost_amount`。
- 毛利 = 净销售额 − 销售成本；毛利率 = 毛利 / 净销售额（净额为 0 时显示 `—`）。
- 采购额（净额）= Σ 已生效采购入库单金额 − Σ 已生效采购退货单金额。
- 看板「今日销售额」按业务日期 = 今天且状态=已生效的销售出库单金额合计（不扣退货，退货单独体现在净额报表）；「本月销售额/采购额/毛利」按本月净额口径。

**进销存汇总**（`/api/reports/stock-summary`，按仓库 + 商品，可筛选日期区间 [beginDate, endDate] 与仓库）：
- 期初数量 = 所有 `biz_date < beginDate` 的 `inv_flow` 按 `direction` 求和（入库 `+`，出库 `−`）。
- 期初金额 = Σ（`biz_date < beginDate` 入库流水的 `amount`）− Σ（出库流水的 `amount`）。（出库流水按当时的移动加权平均成本记金额，因此期初金额与移动加权平均法的账面价值一致。）
- 本期入库数量/金额 = `beginDate ≤ biz_date ≤ endDate` 且 `direction=1`（**调拨计入**：按仓库维度看，调出仓确实出库、调入仓确实入库；跨仓库合计时调拨出入库相互抵消，不剔除）。
- 本期出库数量/金额 = `beginDate ≤ biz_date ≤ endDate` 且 `direction=−1`。
- 期末数量 = 期初 + 本期入库 − 本期出库；期末金额 = 期初金额 + 本期入库金额 − 本期出库金额（应与 `inv_stock.quantity × avg_cost` 在忽略 4 位四舍五入误差（≤ 0.01/行）下一致）。
- 因作废冲销流水与原流水同 `biz_date`，作废后该单不影响任何区间统计（原流水与冲销流水金额、方向相反，成对抵消）。

**应收/应付**（`/api/reports/receivable`）：
- 客户应收余额 = `init_receivable`（期初应收） + Σ 已生效销售出库单 `total_amount` − Σ 已生效销售退货单 `total_amount` − Σ 该客户销售单的已收金额（`sal_order.received_amount`，收款只针对已生效单，故作废单无收款）。
- 供应商应付余额 = `init_payable` + Σ 已生效采购入库单 `total_amount` − Σ 已生效采购退货单 `total_amount` − Σ 该供应商采购单的已付金额（`pur_order.paid_amount`）。
- 余额为负表示「预收/多收」或「预付/多付」，如实展示并在明细中标注。
- 明细抽屉：期初行 → 已生效单据（业务日期、单号、金额、已收/已付、余额累计）→ 退货单（负数行）→ 收付款记录行（负数行）。

**销售/采购明细报表**（`/api/reports/sales`、`/purchase`、`/profit`）：按 `groupBy` 分组聚合，日期筛选按单据业务日期；`sales` 的 `groupBy=salesperson` 按 `salesperson_id` 分组并显示姓名；`profit` 的 `groupBy=product` 显示商品名称、数量、净销售额、成本、毛利、毛利率。默认日期区间为「本月 1 日 ~ 今天」。

**看板 30 日趋势**：按业务日期聚合近 30 天（含今天）的已生效销售出库与采购入库金额；无数据日期补 0。
**Top5**：近 30 天已生效销售出库明细按商品汇总金额降序取前 5。
**最近单据**：已生效或已作废的采购入库/销售出库单，按 `create_time` 降序取 6 条（草稿也展示，带状态标签）。

## 7. 系统架构

### 7.1 总体架构

```
┌──────────────────────┐     ┌──────────────────────┐
│  PC 管理后台          │     │  微信小程序            │
│  Vue3+ElementPlus    │     │  原生小程序（多角色）    │
│  Pinia / ECharts     │     │  wx.login / 扫码       │
└──────────┬───────────┘     └──────────┬───────────┘
           │ HTTPS/JSON (JWT Bearer)     │
           ▼                              ▼
┌──────────────────────────────────────────────────┐
│            Spring Boot 3.5 单体应用               │
│  Controller ─► Service ─► Mapper(MyBatis-Plus)   │
│  Security(JWT+RBC) │ AOP(日志/防重) │ 全局异常处理  │
│  StockService（行锁+移动加权平均+流水）             │
│  ReportService（报表 SQL） │ Cache（RedisTemplate） │
└───────────┬───────────────────┬──────────────────┘
            ▼                   ▼
      ┌──────────┐        ┌──────────┐
      │  MySQL   │        │  Redis   │
      │ 业务+日志 │        │ 登录态/验证码/编号/缓存 │
      └──────────┘        └──────────┘
```

- 单体分层：`Controller → Service → Mapper → MySQL`；DTO/VO 与 Entity 分离；不引入微服务、RPC、MQ。
- 后端包结构（按业务分包）：

```
com.lighterp
├─ LightErpApplication
├─ common        // Result, PageResult, BizException, ErrorCode, GlobalExceptionHandler, BaseEntity, 常量/枚举, 工具
├─ config        // SecurityConfig, MybatisPlusConfig, RedisConfig, WebMvcConfig, OpenApiConfig, CorsConfig, JacksonConfig
├─ security      // JwtTokenProvider, JwtAuthenticationFilter, LoginUser, UserDetailsServiceImpl, PermissionService(@ss), RepeatSubmitAspect
├─ module
│   ├─ system    // user, role, menu, log
│   ├─ basic     // category, product, customer, supplier, warehouse
│   ├─ purchase  // order, returnOrder
│   ├─ sales     // order, returnOrder, payment(收款)
│   ├─ finance   // payment 统一收付款
│   ├─ inventory // stock, flow, adjust, check, transfer, warning, StockService
│   ├─ report    // dashboard, stock-summary, sales, purchase, profit, receivable
│   └─ miniapp   // 小程序专用 Controller + WeChat 登录服务
└─ aop           // OperLog 注解与切面
```

### 7.2 后端统一约定

- **统一返回体**：`Result<T> { code, msg, data, timestamp }`；成功 `code=200`；业务错误 `code=400/401/403/404/409/500` 语义化，`msg` 为中文可读提示；分页 `PageResult<T> { list, total, pageNum, pageSize }`。
- **异常体系**：`BizException(ErrorCode, msg)`；全局异常处理器统一转换参数校验异常（MethodArgumentNotValidException / ConstraintViolationException）、权限异常（403）、认证异常（401）、重复键、其他异常（500，不泄露堆栈）。
- **参数校验**：Jakarta Validation 注解 + 自定义校验；请求 DTO 不直接暴露 Entity。
- **分页**：统一 `pageNum`（从 1 开始）、`pageSize`（默认 10，最大 100）；排序字段必须走白名单（防 SQL 注入）。
- **时间格式**：`yyyy-MM-dd HH:mm:ss`；LocalDate `yyyy-MM-dd`；时区 Asia/Shanghai。
- **接口文档**：springdoc，按模块分组（system / basic / purchase / sales / inventory / report / miniapp）；生产 profile 关闭。
- **Profile**：`application.yml`（公共）+ `application-dev.yml`（本机 MySQL/Redis、Swagger 开、上传目录、微信 mock）+ `application-test.yml`（测试库 `lighterp_test`、Redis DB 15、微信 mock）+ `application-e2e.yml`（E2E 库 `lighterp_e2e`、Redis DB 14、微信 mock）+ `application-prod.yml`（环境变量注入敏感配置、Swagger 关）。敏感项（数据库密码、Redis 密码、JWT 密钥、微信 AppSecret）均支持环境变量覆盖，仓库内只放开发环境值并在 README 说明。
- **数据库脚本**：`sql/01_schema.sql`、`sql/02_init_data.sql`、`sql/03_demo_data.sql`、`sql/lighterp.sql`（合并版）；测试用 `backend/src/test/resources/schema-test.sql` 由 01 派生。
- **Redis Key 规范**：`lighterp:{模块}:{用途}:{标识}`，例如 `lighterp:auth:token:{jti}`、`lighterp:auth:captcha:{uuid}`、`lighterp:auth:fail:{username}`、`lighterp:seq:{prefix}:{yyyyMMdd}`、`lighterp:cache:dashboard`、`lighterp:cache:dict:{name}`、`lighterp:stock:{wid}:{pid}`、`lighterp:repeat:{user}:{md5}`。

### 7.3 Redis 使用清单

| 场景 | Key | 结构 / TTL | 说明 |
|------|-----|-----------|------|
| 登录态 | `lighterp:auth:token:{jti}` | String(userId:roleVersion) / 30min 滑动 | 每次请求命中续期；登出删 key 即失效 |
| 图形验证码 | `lighterp:auth:captcha:{uuid}` | String(答案) / 2min | 登录校验后立即删除（一次性） |
| 登录失败锁定 | `lighterp:auth:fail:{username}` | String(次数) / 10min | 连续失败 5 次锁定 10 分钟 |
| 单据编号 | `lighterp:seq:{prefix}:{yyyyMMdd}` | INCR / 2 天 | 启动时若 key 缺失，用当天最大单号回填 |
| 看板缓存 | `lighterp:cache:dashboard` | JSON / 60s | 单据/收付款变更时删除 |
| 小程序简报 | `lighterp:cache:brief` | JSON / 60s | 同上 |
| 基础资料缓存 | `lighterp:cache:basic:warehouses` 等 | JSON / 10min | 增删改时删除 |
| 库存读缓存 | `lighterp:stock:{wid}:{pid}` | JSON / 60s | 库存变更后删除 |
| 防重复提交 | `lighterp:repeat:{userId}:{method+path}` | String / 3s | `@RepeatSubmit` 切面 SETNX |

- 所有缓存/登录态逻辑封装在 `CacheService` / `TokenService`，Redis 异常时对读缓存降级直查数据库（try/catch 记 warn），登录态不做降级（安全优先）。

### 7.4 PC 管理后台结构

```
frontend/
├─ src/main.js, App.vue
├─ api/         request.js（axios 拦截器：注入 token、统一错误提示、401 跳登录）+ 各模块 api
├─ assets/      样式（CSS 变量：主色、圆角、阴影）、SVG 图标
├─ components/  ECharts 封装、分页、单据状态标签、商品选择器、往来单位选择器、单据明细表、图片上传、PageCard
├─ directives/  hasPerm
├─ layout/      Layout、Sidebar（后端菜单树渲染）、Navbar、Breadcrumb、TagsView(可选)
├─ router/      静态完整路由表（meta: title, perm, icon, hidden）+ 动态侧边栏
├─ stores/      user（token、info、perms、menus）、app（侧边栏折叠）
├─ utils/       auth(token)、format(金额/数量/日期)、tree、download、validate
├─ views/       见第 10 节
└─ tests/       Vitest 单元测试
e2e/            Playwright 测试与截图脚本
```

- 设计语言：简洁的「轻量 SaaS 后台」。深墨绿/青绿主色（`#0f766e` 系，贴合进销存「稳健」气质）+ 浅灰背景 + 白色卡片；侧边栏深色；表格紧凑、金额右对齐、状态用彩色 Tag；看板卡片 + 图表。中文字体栈 `PingFang SC, Microsoft YaHei, system-ui`。
- 请求与错误处理：401 → 清 token 跳登录；403 → 提示无权限；业务 `code != 200` → `ElMessage.error(msg)`；下载类接口用 blob。
- 路由守卫：无 token 跳 `/login`；已登录访问 `/login` 跳首页；路由 `meta.perm` 不在权限集合中跳 `/403`（或 404 页）。

### 7.5 微信小程序结构

```
miniapp/
├─ app.js / app.json / app.wxss / project.config.json / sitemap.json
├─ utils/  request.js（wx.request 封装：token、401 重新登录、错误 toast）、auth.js、format.js、scan.js、chart.js（Canvas 2D 简易折线/柱状图）
├─ components/  nav-bar?（用原生导航）product-card、empty、stat-card、order-item、mini-chart
├─ custom-tab-bar/  按角色动态 tab（或固定 4 tab，见下）
└─ pages/
   ├─ login/login           微信授权登录 / 账号绑定 / 开发模式账号登录
   ├─ home/index            工作台：角色化入口 + 数据卡片
   ├─ stock/index           库存查询（搜索、仓库筛选、扫码查商品）
   ├─ stock/detail          商品库存详情（各仓库存、近 10 条流水）
   ├─ stock/in              扫码入库
   ├─ stock/out             扫码出库
   ├─ sale/create           移动开单
   ├─ check/list, check/detail  盘点
   ├─ order/list, order/detail  单据列表与详情（类型 tab：采购入库/销售出库/采购退货/销售退货/盘点/调拨/调整）
   ├─ report/brief          经营简报（老板）
   └─ mine/index            个人中心（信息、修改密码、退出、解绑）
```

- **tabBar（固定 4 个）**：首页、库存、单据、我的。各角色在首页看到不同入口卡片：「扫码入库」「扫码出库」「移动开单」「库存盘点」「经营简报」「库存预警」。老板的「简报」同时在首页顶部展示摘要卡片并可点击进入。
- **登录流程**：
  1. 小程序启动 → 读本地 token → 有效则进首页；无效进登录页。
  2. 点「微信一键登录」：`wx.login()` 取 `code` → `POST /api/mini/auth/login {code, deviceId}`。
     - 真实模式：后端用 `appid + secret + code` 调 `jscode2session` 得 `openid`；查 `sys_user.openid`；已绑定 → 签发 token；未绑定 → 返回 `needBind=true` 与临时 `bindTicket`（Redis 5 分钟）。
     - 开发 mock 模式（`lighterp.wechat.mock=true`）：`openid = "mock_" + deviceId`（deviceId 为小程序本地生成的稳定随机串），其余流程一致。
  3. 未绑定 → 进入账号绑定表单：输入 ERP 账号密码 + 上一步 `bindTicket` → `POST /api/mini/auth/bind {bindTicket, username, password}` → 校验并写入 `sys_user.openid` → 签发 token。
  4. 开发模式额外提供「账号密码直接登录」（仅 mock 模式后端开放，方便开发者工具测试）。
  5. 已绑定用户可在「我的」中解绑 openid。
- **扫码**：`wx.scanCode({scanType:['barCode','qrCode']})` 解析条码或「商品ID」二维码（`LERP-P-{id}`）；入库/出库页也支持搜索选商品。
- **图表**：`mini-chart` 组件用 Canvas 2D 绘制 7 日销售柱状图/折线图（不引入 ECharts 小程序包，保持轻量）。
- **小程序无 npm 构建依赖**：纯原生，`project.config.json` 的 `appid` 用测试号 `touristappid`，`urlCheck=false`，request 域名指向 `http://localhost:8080`（开发者工具「不校验合法域名」）。

### 7.6 部署形态

- 开发环境：后端 `http://localhost:8080`（无 context-path，接口路径自带 `/api` 前缀；Swagger 在 `/swagger-ui.html`、`/v3/api-docs`）；前端 Vite dev server `http://localhost:5173`，代理 `/api` 与 `/uploads` 到 8080；小程序请求 `http://localhost:8080/api`。
- 生产构建：`frontend` 打包 `dist/`，可由 Nginx 托管并反代 `/api` 到后端 jar；后端 `java -jar lighterp-server.jar --spring.profiles.active=prod`。README 给出 Nginx 配置示例（不引入 Docker）。

## 8. 数据模型

### 8.0 数据模型补充约定（建造者检查后确定）

- **业务日期字段**：采购入库/销售出库为 `order_date`，采购退货/销售退货为 `return_date`，盘点 `check_date`，调拨 `transfer_date`，库存调整无业务日期字段（取 `create_time` 日期写入流水 `biz_date`）。
- **`sys_user.openid`**：唯一索引允许 `NULL`（未绑定用户）。MySQL 唯一索引对多个 NULL 不冲突。
- **软删除 + 唯一索引**：`sku_no`、`code`、`role_code` 等唯一约束仅对未删除记录生效的问题：采用**不物理删除**基础资料（删除置 `deleted=1` 后编码仍占用），避免 MySQL 唯一索引与软删冲突；删除前校验无关联单据引用（商品被库存/单据明细引用、客户/供应商/仓库被单据引用时禁止删除并提示）。改名可复用编码由业务层校验（查询未删除记录中是否存在同编码）。
- **单据表删除**：草稿可逻辑删除（`deleted=1`，按未删除查询）；已生效单据不提供删除。
- **`inv_check` 唯一草稿**：应用层在创建盘点单时查询同仓库 `status=0 AND deleted=0` 的记录并加锁（或数据库层用「仓库 + 状态」条件唯一约束的替代方案：事务内 `SELECT ... FOR UPDATE` 锁定仓库行后校验），存在则拒绝创建。
- **审计字段填充**：MyBatis-Plus `MetaObjectHandler` 自动填充 `create_time/update_time/create_by/update_by`。

### 8.1 表清单（共 29 张）

| 分组 | 表 | 说明 |
|------|----|------|
| 系统 | `sys_user` | 用户（含 openid、状态、逻辑删除） |
| 系统 | `sys_role` | 角色 |
| 系统 | `sys_user_role` | 用户-角色（多对多） |
| 系统 | `sys_menu` | 菜单/权限点（M/C/F） |
| 系统 | `sys_role_menu` | 角色-菜单 |
| 系统 | `sys_oper_log` | 操作日志 |
| 系统 | `sys_login_log` | 登录日志 |
| 基础 | `bas_category` | 商品分类（`parent_id` 支持两级） |
| 基础 | `bas_product` | 商品档案 |
| 基础 | `bas_customer` | 客户 |
| 基础 | `bas_supplier` | 供应商 |
| 基础 | `bas_warehouse` | 仓库 |
| 采购 | `pur_order` / `pur_order_item` | 采购入库单及明细 |
| 采购 | `pur_return` / `pur_return_item` | 采购退货单及明细 |
| 销售 | `sal_order` / `sal_order_item` | 销售出库单及明细 |
| 销售 | `sal_return` / `sal_return_item` | 销售退货单及明细 |
| 财务 | `fin_payment` | 收付款记录 |
| 库存 | `inv_stock` | 库存（仓库+商品唯一） |
| 库存 | `inv_flow` | 库存流水 |
| 库存 | `inv_adjust` / `inv_adjust_item` | 库存调整单及明细 |
| 库存 | `inv_check` / `inv_check_item` | 盘点单及明细 |
| 库存 | `inv_transfer` / `inv_transfer_item` | 调拨单及明细 |

### 8.2 公共字段约定

- 主键 `id BIGINT AUTO_INCREMENT`。
- 业务表：`create_by BIGINT`、`create_time DATETIME`、`update_by BIGINT`、`update_time DATETIME`；需要软删的表（`sys_user`、`bas_*`、单据主表）带 `deleted TINYINT DEFAULT 0`（MyBatis-Plus `@TableLogic`）。
- 字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`（MySQL 9 默认）；引擎 InnoDB。
- 金额 `DECIMAL(16,2)`，单价/成本 `DECIMAL(14,4)`，数量 `DECIMAL(14,3)`。
- 枚举用 `TINYINT`，含义写注释与 Java 常量类/字典（`BizType`、`OrderStatus`、`PaymentType`、`AdjustType` 等）。

### 8.3 关键表字段

**sys_user**：`username`(uniq)、`password`(BCrypt)、`nickname`、`avatar`、`phone`、`email`、`openid`(uniq, 可空)、`status`(1 正常 0 停用)、`last_login_time`、`remark`。
**sys_role**：`role_name`、`role_code`(uniq)、`sort`、`status`、`remark`。
**sys_menu**：`parent_id`、`menu_name`、`menu_type`(M/C/F)、`path`、`component`、`perms`、`icon`、`sort`、`visible`、`status`。
**sys_oper_log**：`title`、`business_type`、`method`、`request_method`、`oper_id`、`oper_name`、`oper_url`、`oper_ip`、`oper_param`(截断 2000)、`json_result`(截断 2000)、`status`(0 成功 1 失败)、`error_msg`、`cost_time`(ms)、`oper_time`。
**sys_login_log**：`username`、`ip`、`user_agent`、`status`(0 成功 1 失败)、`msg`、`login_time`。
**bas_category**：`parent_id`、`name`、`sort`、`status`。
**bas_product**：`sku_no`(uniq)、`name`、`category_id`、`spec`、`unit`、`barcode`(index)、`purchase_price`、`sale_price`、`min_stock`、`max_stock`、`image`、`status`、`remark`。
**bas_customer**：`code`(uniq)、`name`、`contact`、`phone`、`address`、`credit_limit`、`init_receivable`、`status`、`remark`。
**bas_supplier**：`code`(uniq)、`name`、`contact`、`phone`、`address`、`init_payable`、`status`、`remark`。
**bas_warehouse**：`code`(uniq)、`name`、`manager`、`phone`、`address`、`is_default`、`status`、`remark`。
**pur_order**：`order_no`(uniq)、`supplier_id`、`warehouse_id`、`order_date`、`handler_id`、`total_qty`、`total_amount`、`paid_amount`、`status`、`remark`、`audit_by`、`audit_time`。
**pur_order_item**：`order_id`(idx)、`product_id`、`qty`、`price`、`amount`、`remark`。
**pur_return**：`return_no`(uniq)、`source_order_id`、`supplier_id`、`warehouse_id`、`return_date`、`handler_id`、`total_qty`、`total_amount`、`status`、`remark`、`audit_by`、`audit_time`。
**pur_return_item**：`return_id`、`source_item_id`、`product_id`、`qty`、`price`、`amount`、`cost_price`、`cost_amount`。
**sal_order**：`order_no`(uniq)、`customer_id`、`warehouse_id`、`order_date`、`salesperson_id`、`total_qty`、`total_amount`、`received_amount`、`status`、`remark`、`audit_by`、`audit_time`。
**sal_order_item**：`order_id`、`product_id`、`qty`、`price`、`amount`、`cost_price`、`cost_amount`、`remark`。
**sal_return**：`return_no`(uniq)、`source_order_id`、`customer_id`、`warehouse_id`、`return_date`、`salesperson_id`、`total_qty`、`total_amount`、`status`、`remark`、`audit_by`、`audit_time`。
**sal_return_item**：`return_id`、`source_item_id`、`product_id`、`qty`、`price`、`amount`、`cost_price`、`cost_amount`。
**fin_payment**：`payment_no`(uniq)、`type`(1 收款 2 付款)、`source_order_id`、`source_order_no`、`partner_id`、`partner_name`、`amount`、`pay_date`、`method`、`remark`、`create_by`、`create_time`。
**inv_stock**：`warehouse_id`、`product_id`、`quantity`、`avg_cost`、`update_time`；唯一键 `uk_wh_product(warehouse_id, product_id)`。
**inv_flow**：见 6.4。
**inv_adjust**：`adjust_no`(uniq)、`warehouse_id`、`adjust_type`、`reason`、`status`、`remark`、`audit_by`、`audit_time`、`create_by`、`create_time`。
**inv_adjust_item**：`adjust_id`、`product_id`、`qty`(带符号)、`price`、`amount`。
**inv_check**：`check_no`(uniq)、`warehouse_id`、`check_date`、`status`、`remark`、`audit_by`、`audit_time`、`create_by`、`create_time`。
**inv_check_item**：`check_id`、`product_id`、`book_qty`、`actual_qty`(可空直到录入)、`diff_qty`、`cost_price`。
**inv_transfer**：`transfer_no`(uniq)、`from_warehouse_id`、`to_warehouse_id`、`transfer_date`、`status`、`remark`、`audit_by`、`audit_time`、`create_by`、`create_time`。
**inv_transfer_item**：`transfer_id`、`product_id`、`qty`、`cost_price`。

### 8.4 ER 关系概要

```
sys_user ──< sys_user_role >── sys_role ──< sys_role_menu >── sys_menu
bas_category ──< bas_product ──< pur_order_item / sal_order_item / ... (product_id)
pur_order ──< pur_order_item
pur_order ──< pur_return (source_order_id) ──< pur_return_item
sal_order ──< sal_order_item
sal_order ──< sal_return (source_order_id) ──< sal_return_item
sal_order ──< fin_payment (source_order_id)     pur_order ──< fin_payment
bas_warehouse ──< inv_stock >── bas_product
bas_warehouse ──< inv_flow >── bas_product   （单据 biz_id/biz_no 引用）
inv_adjust ──< inv_adjust_item ; inv_check ──< inv_check_item ; inv_transfer ──< inv_transfer_item
```

## 9. 接口设计

### 9.1 通用约定

- 基础路径 `/api`；请求/响应 `application/json; charset=UTF-8`（导出为文件流）。
- 认证：请求头 `Authorization: Bearer <token>`；PC 与小程序各自登录接口签发同一体系 JWT（claim 含 `uid`、`jti`、`client`=pc/mini）。
- 分页参数：`pageNum`、`pageSize`、`keyword`（模糊）、业务筛选（日期范围 `beginDate`/`endDate`、`status`、`warehouseId` 等）。
- 响应：`{ "code": 200, "msg": "操作成功", "data": ..., "timestamp": 1734500000000 }`。
- 错误码：200 成功；400 参数/业务校验失败；401 未登录或登录失效；403 无权限；404 不存在；409 冲突（如重复提交/状态不允许）；423 账号锁定；500 系统异常。
- OpenAPI 注解 `@Tag`、`@Operation` 标注每个 Controller 与方法。

### 9.2 接口清单（按模块）

**认证 `/api/auth`**
- `GET /captcha` → `{uuid, img(base64)}`
- `POST /login {username, password, captchaUuid, captchaCode}` → `{token, expiresIn}`
- `POST /logout`
- `GET /info` → `{user, roles[], perms[], menus[]}`
- `PUT /password {oldPassword, newPassword}`

**系统管理 `/api/system`**
- `GET/POST /users`、`GET/PUT/DELETE /users/{id}`、`PUT /users/{id}/status`、`PUT /users/{id}/reset-password`、`PUT /users/{id}/roles`
- `GET/POST /roles`、`GET/PUT/DELETE /roles/{id}`、`GET /roles/{id}/menus`、`PUT /roles/{id}/menus`
- `GET /menus/tree`、`GET/POST /menus`、`PUT/DELETE /menus/{id}`（树形）
- `GET /oper-logs`（分页 + 筛选）、`DELETE /oper-logs/clear`
- `GET /login-logs`（分页 + 筛选）

**基础资料 `/api/basic`**
- 通用 CRUD：`GET/POST /{res}`、`GET/PUT/DELETE /{res}/{id}`、`PUT /{res}/{id}/status`，`{res}` ∈ `categories, products, customers, suppliers, warehouses`
- 下拉选项：`GET /products/options?keyword=&warehouseId=`、`/customers/options`、`/suppliers/options`、`/warehouses/options`、`/categories/tree`
- 条码查商品：`GET /products/barcode/{barcode}`
- 商品导入导出：`POST /products/import`（multipart Excel）、`GET /products/export`
- 图片上传：`POST /files/upload`（multipart 图片，返回 URL）、静态访问 `/uploads/**`

**采购 `/api/purchase`**
- `GET/POST /orders`、`GET/PUT/DELETE /orders/{id}`、`POST /orders/{id}/audit`、`POST /orders/{id}/void`
- `GET /orders/{id}/returnable` → 可退明细（原数量、已退数量、可退数量）
- `GET/POST /returns`、`GET/PUT/DELETE /returns/{id}`、`POST /returns/{id}/audit`、`POST /returns/{id}/void`
- `POST /orders/{id}/payments {amount, payDate, method, remark}`（付款登记）

**销售 `/api/sales`**
- `GET/POST /orders`、`GET/PUT/DELETE /orders/{id}`、`POST /orders/{id}/audit`、`POST /orders/{id}/void`
- `GET /orders/{id}/returnable`
- `GET/POST /returns`、`GET/PUT/DELETE /returns/{id}`、`POST /returns/{id}/audit`、`POST /returns/{id}/void`
- `POST /orders/{id}/receipts {amount, payDate, method, remark}`（收款登记）

**财务 `/api/finance`**
- `GET /payments`（分页，type/partner/日期筛选）、`GET /payments/{id}`

**库存 `/api/inventory`**
- `GET /stocks`（按仓库/关键字分页）、`GET /stocks/product/{productId}`（各仓库存 + 最近流水）
- `GET /flows`（分页 + 筛选）
- `GET/POST /adjusts`、`GET/PUT/DELETE /adjusts/{id}`、`POST /adjusts/{id}/audit`、`POST /adjusts/{id}/void`
- `GET/POST /checks`（新建时传 `warehouseId` 生成快照，可附带 `productIds` 手工加行）、`GET /checks/{id}`、`PUT /checks/{id}/items`（批量保存实盘数）、`DELETE /checks/{id}`、`POST /checks/{id}/audit`
- `GET/POST /transfers`、`GET/PUT/DELETE /transfers/{id}`、`POST /transfers/{id}/audit`、`POST /transfers/{id}/void`
- `GET /warnings`（分页；type=low/high）

**报表 `/api/reports`**
- `GET /dashboard` → 看板数据（见 10.2）
- `GET /stock-summary?beginDate=&endDate=&warehouseId=&keyword=` → 进销存汇总（期初、本期入库、本期出库、期末、期末金额）
- `GET /sales?beginDate=&endDate=&groupBy=product|customer|salesperson|day`
- `GET /purchase?beginDate=&endDate=&groupBy=product|supplier|day`
- `GET /profit?beginDate=&endDate=&groupBy=product|customer|day`
- `GET /receivable?type=customer|supplier&keyword=` → 应收/应付汇总
- `GET /receivable/customer/{id}/details`、`/receivable/supplier/{id}/details` → 明细（单据、金额、已收/已付、余额）
- `GET /export?report=sales|purchase|profit|stock-summary|receivable`（Excel 导出）

**小程序 `/api/mini`**
- `POST /auth/login {code, deviceId}` → `{token, user, perms}` 或 `{needBind: true, bindTicket}`
- `POST /auth/bind {bindTicket, username, password}` → `{token, user, perms}`
- `POST /auth/dev-login {username, password}`（仅 mock 模式）
- `POST /auth/logout`、`POST /auth/unbind`、`PUT /auth/password`
- `GET /profile` → `{user, roleCodes[], perms[], warehouseDefault?}`
- `GET /home` → 工作台数据（角色相关的待办/统计：今日销售额、库存预警数、今日出入库笔数等）
- `GET /stocks?keyword=&warehouseId=`、`GET /stocks/{productId}`（各仓库存 + 近 10 条流水）、`GET /stocks/barcode/{barcode}`
- `POST /scan/in {warehouseId, supplierId, items:[{productId, qty, price}], remark}` → 生成并立即审核采购入库单，返回单据号
- `POST /scan/out {warehouseId, customerId, items:[{productId, qty, price}], remark}` → 生成并立即审核销售出库单
- `POST /sale-orders {customerId, warehouseId, items:[{productId, qty, price}], remark}` → 移动开单（同 scan/out，语义更完整）
- `GET /orders?bizGroup=purchase|sales|stock&status=&pageNum=&pageSize=`、`GET /orders/{group}/{id}`、`POST /orders/{group}/{id}/void`
- `GET /checks?warehouseId=`、`POST /checks {warehouseId}`、`GET /checks/{id}`、`PUT /checks/{id}/items`、`POST /checks/{id}/audit`
- `GET /report/brief` → 经营简报
- `GET /options/warehouses | /options/customers | /options/suppliers | /options/products?keyword=`

## 10. PC 管理后台页面

### 10.1 页面清单（路由）

| 路由 | 页面 | 关键功能 |
|------|------|----------|
| `/login` | 登录 | 账号密码 + 图形验证码；失败提示与锁定提示 |
| `/dashboard` | 经营看板 | 指标卡、30 日趋势图、销售 Top5、最近单据、库存预警摘要 |
| `/basic/category` | 商品分类 | 树形/表格 CRUD |
| `/basic/product` | 商品管理 | 搜索、分类筛选、分页、新增/编辑弹窗、导入、导出、图片 |
| `/basic/customer` | 客户管理 | CRUD、期初应收、状态 |
| `/basic/supplier` | 供应商管理 | CRUD、期初应付、状态 |
| `/basic/warehouse` | 仓库管理 | CRUD、默认仓库 |
| `/purchase/order` | 采购入库 | 列表（状态筛选/日期/单号）、新建/编辑（整页表单）、详情、审核、作废、付款 |
| `/purchase/return` | 采购退货 | 列表、选择原单生成退货、详情、审核、作废 |
| `/sales/order` | 销售出库 | 列表、新建/编辑、详情、审核、作废、收款 |
| `/sales/return` | 销售退货 | 列表、选择原单、详情、审核、作废 |
| `/finance/payment` | 收付款记录 | 列表、详情 |
| `/inventory/stock` | 库存查询 | 按仓库/关键字、金额合计、缺货/积压标记、查看流水 |
| `/inventory/flow` | 库存流水 | 筛选、分页、单据跳转 |
| `/inventory/adjust` | 库存调整单 | 列表、新建（类型+明细）、详情、审核、作废 |
| `/inventory/check` | 库存盘点 | 列表、新建（选仓库）、录入实盘、审核、详情 |
| `/inventory/transfer` | 库存调拨 | 列表、新建、详情、审核、作废 |
| `/inventory/warning` | 库存预警 | 缺货/积压 tab、商品与仓库、建议补货量 |
| `/report/stock-summary` | 进销存汇总 | 日期/仓库筛选、表格、合计、导出 |
| `/report/sales` | 销售报表 | 维度切换（商品/客户/业务员/按日）、图表+表格、导出 |
| `/report/purchase` | 采购报表 | 维度切换（商品/供应商/按日）、导出 |
| `/report/profit` | 毛利报表 | 维度切换、毛利率、图表、导出 |
| `/report/receivable` | 应收应付 | 两个 tab、往来单位余额、明细抽屉、导出 |
| `/system/user` | 用户管理 | CRUD、分配角色、重置密码、启停、绑定状态 |
| `/system/role` | 角色管理 | CRUD、菜单权限树分配 |
| `/system/menu` | 菜单管理 | 树表 CRUD |
| `/system/operlog` | 操作日志 | 列表、详情、清空 |
| `/system/loginlog` | 登录日志 | 列表 |
| `/profile` | 个人中心 | 资料、改密 |
| `/403`、`/404` | 错误页 | |

### 10.2 经营看板数据项

`GET /api/reports/dashboard` 返回：
- 指标卡：今日销售额、今日采购额、本月销售额、本月采购额、本月毛利（销售额−成本，含退货冲减）、库存总值、库存预警数、应收余额、应付余额。
- 30 日趋势：`{date, salesAmount, purchaseAmount}[]`（折线/柱状组合图）。
- 销售 Top5：`{productName, qty, amount}[]`（横向条形图）。
- 最近单据：最近 6 条（类型、单号、往来单位、金额、状态、时间）。

## 11. 微信小程序页面（多角色）

| 页面 | 角色入口 | 内容 |
|------|---------|------|
| 登录/绑定 | 全部 | 微信一键登录、绑定 ERP 账号、开发模式账号登录 |
| 工作台 | 全部 | 角色问候语、今日数据卡片；入口：扫码入库/扫码出库（仓管）、移动开单（业务员）、库存盘点（仓管）、经营简报（老板）、库存查询、库存预警、单据 |
| 库存查询 | 全部 | 搜索/扫码、仓库切换、列表（库存数、均价、预警标记） |
| 库存详情 | 全部 | 各仓库存、近 10 条流水 |
| 扫码入库 | 仓管/管理员 | 扫条码或搜索加商品 → 选仓库/供应商 → 数量、单价（默认参考进价） → 提交 |
| 扫码出库 | 仓管/管理员 | 扫条码或搜索加商品 → 选仓库/客户 → 数量、单价（默认参考售价） → 提交 |
| 移动开单 | 业务员/管理员 | 选客户、仓库 → 多商品明细（扫码/搜索） → 提交出库 |
| 盘点 | 仓管/管理员 | 选仓库创建盘点单 → 列表录实盘数 → 提交审核 |
| 单据 | 全部 | 分组 tab（采购/销售/库存）、状态筛选、分页加载 |
| 单据详情 | 全部 | 单头 + 明细 + 状态；仓管/管理员可作废已生效单据 |
| 经营简报 | 老板/管理员 | 今日/本月销售、采购、毛利，库存总值，预警数，7 日销售柱状图，Top5 |
| 我的 | 全部 | 头像昵称、角色、仓库默认、修改密码、解绑微信、退出登录 |

交互约定：统一 `request.js` 携带 token、401 自动回登录页；下拉刷新与触底加载；所有金额/数量格式化；提交按钮 loading 防重复点击；业务错误 toast 显示后端 `msg`。

## 12. 安全设计

| 类别 | 措施 |
|------|------|
| 认证 | BCrypt 存储密码；JWT HS256（密钥 ≥ 32 字节，可由环境变量覆盖；过期 2h）；Redis 登录态校验 + 滑动续期 30min；登出删除登录态 |
| 登录防护 | 图形验证码（Redis 一次性）；同一账号连续失败 5 次锁定 10 分钟（Redis 计数）；统一返回「用户名或密码错误」不泄露账号是否存在；登录日志记录 IP/UA/结果 |
| 授权 | Spring Security 方法级 `@PreAuthorize`；默认拒绝（除白名单外全部需认证）；PC 菜单/按钮权限；小程序接口按权限点二次校验；防止越权（用户不能修改他人信息/改自己角色；管理员账号不可被删除/禁用；仅 ADMIN 可操作用户与角色） |
| 参数校验 | 所有入参 DTO 校验（长度、范围、精度、日期）；枚举白名单；分页 `pageSize` 上限；排序字段白名单映射（禁止拼接用户输入） |
| SQL 注入 | MyBatis-Plus 参数化；XML 动态 SQL 只用 `#{}`；`LIKE` 转义 `% _`；报表 `groupBy` 等走枚举映射 |
| XSS | 输入过滤/长度限制；Vue 默认转义；不使用 `v-html` 渲染用户数据；响应头 `X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy` |
| CSRF | 无 Cookie 会话（Token 放 Authorization 头），天然免疫；CORS 仅允许配置的白名单源（默认 `http://localhost:5173`），不允许 `*` + 凭证 |
| 文件上传 | 白名单扩展名（jpg/jpeg/png/gif/webp）+ 校验真实 Content-Type/魔数、大小 ≤ 2MB、随机文件名、存储目录按日期、禁止路径穿越；上传目录不可执行 |
| 敏感配置 | 数据库/Redis 密码、JWT 密钥、微信 AppSecret 支持环境变量覆盖；仓库中仅开发环境默认值；生产 profile 关闭 Swagger；README 说明生产必须替换 |
| 日志 | 操作日志（AOP 注解）记录谁在何时做了什么；密码字段脱敏不入日志/不入操作参数；全局异常不向前端泄露堆栈与 SQL |
| 接口防护 | `@RepeatSubmit` 防重复提交（Redis SETNX）；登录接口限流（同 IP 每分钟 20 次）；导出接口大小限制 |
| 依赖 | 使用版本固定且无已知高危漏洞的依赖；`npm audit`、`mvn dependency:tree` 检查；不引入来路不明的包 |
| 小程序 | 微信登录 code 换 openid 在服务端完成；`bindTicket` 一次性且 5 分钟过期；mock 模式仅在 dev/test profile 生效，生产强制关闭 |

安全审查阶段将用 `/security-review` 等价流程（OWASP Top 10 视角 + 实际代码路径）逐项验证并出具报告，发现项全部修复或记录为已知限制。

## 13. 非功能设计

- **日志**：Logback 输出到控制台 + `logs/`（滚动）；请求访问日志（方法、路径、耗时、用户）；异常堆栈只进日志不进响应。
- **性能**：列表默认分页；数据库为高频查询建索引；看板/简报/基础资料/库存读走 Redis 缓存；报表 SQL 聚合在数据库完成；前端路由懒加载与 ECharts 按需引入。
- **健壮性**：全局异常处理；事务边界在 Service；`@RepeatSubmit` + 状态机 + 行锁三重保护。
- **可维护性**：统一命名与分层；一个参考模块（基础资料）作为其余模块的模板；公共组件（`Result`、`PageResult`、`BaseEntity`、`@OperLog`、`@RepeatSubmit`、`PermissionService`）集中。
- **可测试性**：Service 依赖接口；核心库存逻辑纯函数化（成本计算单独类 `StockCalculator` 可单测）；集成测试用 MockMvc；前端组件可单测。
- **可复现**：`scripts/` 提供 Windows Git Bash 脚本：`db-init.sh`（建库+导入 SQL）、`mvn.sh`（F 盘 Maven 封装）、`dev-backend.sh`、`dev-frontend.sh`、`verify.sh`（全量验证）。

## 14. 实现方案对比（头脑风暴结论）

| 方案 | 内容 | 取舍 | 结论 |
|------|------|------|------|
| **A. 模块化单体 + MyBatis-Plus + 原生小程序（选定）** | Spring Boot 单体按业务分包；Vue3 + Element Plus；原生小程序 | 栈与本机既有项目一致；依赖可达、构建稳；原生小程序便于答辩讲清；代码量可控 | **采用** |
| B. uni-app 统一前端 | 小程序用 uni-app(Vue3) 编译 | 前端栈统一但调试链路长，易踩跨端坑，「微信小程序」体现弱 | 未采用 |
| C. 基于 RuoYi 等脚手架二开 | 现成后台框架补业务模块 | 上手最快但体量大、与「轻量级」冲突，答辩时难说清自己做了什么 | 未采用 |

## 15. 测试策略（TDD）

| 层 | 工具 | 范围 | 运行环境 |
|----|------|------|----------|
| 后端单元测试 | JUnit 5 + Mockito + AssertJ | `StockCalculator`（加权平均/精度/边界）、状态机规则（可退数量、作废校验）、编号生成、JWT 工具、权限服务、校验逻辑 | 纯 JVM，不连库 |
| 后端集成测试 | `@SpringBootTest` + MockMvc + 真实 MySQL(`lighterp_test`) + Redis(DB 15) | 认证与验证码、RBAC 401/403、各模块 CRUD、采购→库存→销售→毛利闭环、退货/作废/盘点/调拨/调整、并发出库防超卖、防重复审核、收付款、报表数值、导出、操作日志 | 本机 MySQL + 虚拟机 Redis |
| 前端单元测试 | Vitest + @vue/test-utils + happy-dom | 工具函数（格式化/树/校验）、store（user）、directives（hasPerm）、关键组件（状态标签、商品选择器、明细表计算）、关键页面（登录表单提交、列表渲染） | Node |
| 端到端测试 | Playwright（chromium channel=chrome） | 登录→看板→基础资料增改→采购入库审核→库存→销售出库审核→收款→报表核对→用户/角色权限（销售员看不到系统管理）→退出；截图归档 | 真实前后端 + MySQL + Redis |
| 小程序 | 微信开发者工具 CLI / miniprogram-automator（如可用）+ 静态检查 | 页面配置与 JSON 合法性、WXML 标签配对、JS 语法检查、`cli.bat` 打开项目/预览/自动测试截图；若自动化受限于开发者工具登录态，则提供人工验收清单与替代验证（API 层面小程序接口集成测试 + 小程序逻辑模块单测） | 开发者工具 |

- 测试数据库与开发库分离；每个集成测试类用 `@Sql` 清理业务表或以事务回滚；Redis 测试使用 DB 15 并清理相关 key。
- **E2E 隔离**：端到端测试使用独立库 `lighterp_e2e` 与 Redis DB 14，后端以 `--spring.profiles.active=e2e` 启动（`application-e2e.yml`：库 `lighterp_e2e`、Redis DB 14、`wechat.mock=true`、上传目录 `.cache/tmp/e2e-uploads`）。`scripts/e2e.sh` 负责：重建 `lighterp_e2e`（导入 `sql/01_schema.sql` + `02_init_data.sql` + `03_demo_data.sql`）→ 启动后端（8080）与前端（5173）→ 运行 Playwright → 停服。演示库 `lighterp` 不被 E2E 污染。
- 验证命令（`scripts/verify.sh` 汇总）：后端 `mvn test`、前端 `npm run test:run` + `npm run build`、E2E `npx playwright test`。
- 报告：`docs/reviews/test-report.md` 记录命令、用例数、通过率、覆盖率与截图证据。

## 16. 交付物与目录结构

```
F:\2\erp\
├─ CLAUDE.md
├─ README.md                     // 项目总览、架构、启动、账号、截图
├─ docs\
│  ├─ superpowers\specs\2026-12-18-lighterp-design.md   // 本文档
│  ├─ plans\2026-12-18-lighterp-implementation-plan.md  // 实现计划
│  ├─ plans\backend-conventions.md                       // 编码约定（模块并行实现基准）
│  ├─ reviews\code-review-report.md                      // 代码审查报告
│  ├─ reviews\security-review-report.md                  // 安全审查报告
│  ├─ reviews\test-report.md                             // 测试报告
│  └─ demo\演示脚本.md + lighterp-demo.mp4 + screenshots\  // 演示视频与素材
├─ sql\  01_schema.sql / 02_init_data.sql / 03_demo_data.sql / lighterp.sql
├─ backend\   (lighterp-server, Maven, Spring Boot)
├─ frontend\  (lighterp-admin, Vue3 + Vite)
├─ miniapp\   (原生微信小程序)
├─ scripts\   (db-init.sh, mvn.sh, dev-backend.sh, dev-frontend.sh, verify.sh 等)
├─ .tools\    (maven、pylib、ffmpeg 等工具，不入库)
└─ .cache\    (maven-repo、npm-cache、tmp、uploads，不入库)
```

## 17. 里程碑（阶段划分）

| 阶段 | 内容 | 完成标准 |
|------|------|----------|
| P0 环境与脚手架 | git init；后端骨架（pom/common/config/security 最小可用）；前端脚手架；小程序骨架；数据库 SQL；Redis 连通 | 后端空应用 `mvn test` 通过、前端 `npm run build` 通过、SQL 导入成功 |
| P1 系统基础 | 认证、验证码、锁定、JWT、RBAC、用户/角色/菜单/日志、PC 登录+布局+权限路由、小程序登录（mock+绑定） | 对应单测+集成测试通过；PC 可登录进后台；小程序可登录 |
| P2 基础资料 | 分类/商品/客户/供应商/仓库后端 + PC 页面 + 小程序选项接口 + 导入导出 + 图片上传 | 测试通过；页面可用 |
| P3 库存核心 | `StockService`/`StockCalculator`/流水/并发控制/缓存 | 单元测试+并发集成测试通过 |
| P4 采购 | 采购入库/退货/付款 + 与库存联动 + PC 页面 | 全链路测试：采购入库→库存增加→退货→付款 |
| P5 销售 | 销售出库/退货/收款 + 成本回填 + PC 页面 | 全链路测试：销售出库→毛利正确→收款→退货 |
| P6 盘点/调拨/调整/预警 | 三类库存单据 + 预警 + PC 页面 | 测试通过 |
| P7 报表与看板 | 看板、五类报表、导出、缓存 + PC 报表页（ECharts） | 报表数值与业务单据核对一致 |
| P8 小程序全量 | 全部页面与接口、扫码、Canvas 图表、角色化入口 | 接口测试通过；开发者工具可打开并操作 |
| P9 演示数据与 E2E | 演示数据脚本、Playwright 全链路、小程序验证、缺陷修复 | E2E 全绿，截图归档 |
| P10 审查 | 代码审查工作流 + 修复；安全审查工作流 + 修复 | 报告完成，高优先级问题清零，回归测试通过 |
| P11 演示视频与收尾 | 分镜、截图、TTS 配音、ffmpeg 合成 MP4；README；全量验证 | 视频可播放，`verify.sh` 全绿 |

## 18. 已定的决定与留给建造者决定的部分

### 18.1 已定（来自用户 / 头脑风暴）

- 题目与三端范围；技术栈 Spring Boot + Vue + 微信小程序 + Redis + MySQL；不用 MQ/ES/微服务。
- 小程序为**多角色**（仓管、业务员、老板合用）——用户选择。
- 实现路线方案 A（模块化单体 + MyBatis-Plus + 原生小程序）——用户选择。
- 所有文件与缓存不落 C 盘——用户明确要求。
- Redis 使用用户虚拟机上的实例（192.168.8.131:6379）——用户提供。
- 交付物：设计文档、实现计划、项目代码（前端/后端/SQL）、代码审查报告、安全审查报告、演示视频。
- 流程按 Superpowers：头脑风暴 → 编写计划 → 执行计划 → 审查 → 验证。

### 18.2 我的决定（作为设计提议，可被推翻）

- 项目名「轻舟进销存 LightERP」，包名 `com.lighterp`，数据库名 `lighterp` / `lighterp_test`。
- 成本核算采用移动加权平均；库存粒度「仓库 + 商品」，不做批次与效期。
- 退货单必须关联原单；作废采用「反向流水冲销」；盘点需选仓库生成快照并在审核时按实时库存重算差异。
- 单据审批为单人一步；不做独立审批流。
- 看板/简报缓存 60 秒、基础资料缓存 10 分钟、库存读缓存 60 秒。
- 小程序固定 4 个 tab + 首页角色化入口；开发环境微信登录用 mock（`openid = mock_ + deviceId`）。
- 演示视频形式：分镜脚本 + 真实系统截图/录屏 + 中文 TTS 配音 + 字幕 + 片头片尾，MP4 输出到 `docs/demo/`。

### 18.3 留给建造者决定的部分（实现细节）

- 具体类拆分、DTO/VO 命名、MyBatis XML 组织方式、前端组件命名与拆分粒度。
- ECharts 图表具体样式与配色细节（遵循 7.4 的设计语言约束）。
- 演示数据的具体商品/客户/供应商清单数量（满足看板与报表「有数可看」即可）。
- 演示视频的分镜细节、时长分配与配音文案（目标 5–8 分钟，覆盖三端与完整业务闭环）。
- 测试用例的细分拆分与命名。

## 19. 风险与对策

| 风险 | 影响 | 对策 |
|------|------|------|
| 虚拟机 Redis 离线或密码变更 | 后端登录/缓存失败 | 启动前探测脚本 `scripts/check-env.sh`；配置集中在 `application-dev.yml` 可改；报错信息明确 |
| 模块多、并行生成代码风格不一致 | 编译失败/返工 | 先写 `docs/plans/backend-conventions.md` 与参考模块；每阶段先编译后继续；统一公共组件 |
| MyBatis-Plus / EasyExcel / springdoc 与 Spring Boot 3.5.16 兼容性 | 启动失败 | P0 阶段先验证依赖组合（最小启动+测试）再铺开；必要时降级具体版本 |
| 微信开发者工具自动化需要登录/服务端口 | 小程序无法自动截图 | 先尝试 `cli.bat` 打开项目与 automator；失败则用接口级集成测试 + 人工验收清单 + 静态检查，演示视频改用「接口实测 + 页面真机截图（用户可补）+ 录屏说明」 |
| GitHub 不可达导致 ffmpeg/浏览器下载失败 | 视频无法合成/E2E 无法跑 | Playwright 用本机 Chrome channel；ffmpeg 用 PyPI `imageio-ffmpeg` wheel；TTS 用 Windows 自带中文语音（Huihui） |
| 时间/上下文长度 | 任务中断 | 阶段化推进，每阶段提交 git + 文档落盘，上下文由总结衔接 |
| 路径含中文/空格（`F:\wexinkaifa\微信web开发者工具`） | 脚本调用失败 | 脚本中统一用引号与变量；调用开发者工具用 `cli.bat` 绝对路径 |

## 20. 验收标准

1. `sql/lighterp.sql` 可在空库一键导入；`lighterp` 库包含完整表结构、菜单权限种子数据与演示数据。
2. `backend`：`mvn test` 全绿（单元 + 集成），应用 `java -jar` 或 `spring-boot:run` 可启动，Swagger 可访问。
3. `frontend`：`npm run build` 成功，`npm run test:run` 全绿，`npm run dev` 可登录并完成全部页面操作。
4. `e2e`：Playwright 全链路通过并产出截图。
5. `miniapp`：微信开发者工具可导入打开，mock 登录后各角色入口正确，扫码/开单/盘点/简报流程可用（附验收记录）。
6. 文档齐备：设计文档、实现计划、代码审查报告（含修复闭环）、安全审查报告（含修复闭环）、测试报告、演示视频（MP4 可播放）与 README。
7. 符合约束：零 C 盘写入、零禁用中间件、无微服务。
