# 轻舟进销存 LightERP

> 基于 SpringBoot + Vue + 微信小程序的轻量级进销存 ERP 系统（本科毕业设计）

面向中小商贸企业（批发、零售、小型仓储）的轻量级进销存系统：覆盖「采购入库/退货 → 库存（查询/流水/调整/盘点/调拨/预警）→ 销售出库/退货 → 收付款 → 报表看板」完整业务闭环；PC 管理后台面向管理员、采购员、销售员、仓管员、老板，微信小程序面向仓管员、销售员、老板提供扫码出入库、移动开单、盘点与经营简报。

- 单体部署（一个 jar）、**只用 MySQL + Redis**，不使用消息队列 / 搜索引擎 / 微服务
- 三端一体：PC（Vue 3 + Element Plus + ECharts）、后端（Spring Boot 3.5 + MyBatis-Plus + Spring Security + JJWT）、微信小程序（原生 WXML/WXSS/JS，13 个页面）
- 全流程工程化：设计文档 → 实现计划 → TDD 代码与测试 → 代码审查 / 安全审查 / 测试报告 → 演示截图

## 目录

- [功能清单](#功能清单)
- [技术栈](#技术栈)
- [系统架构](#系统架构)
- [目录结构](#目录结构)
- [环境要求](#环境要求)
- [快速开始](#快速开始)
- [默认账号](#默认账号)
- [配置说明（环境变量）](#配置说明环境变量)
- [测试与验证](#测试与验证)
- [截图](#截图)
- [文档索引](#文档索引)
- [已知限制与免责](#已知限制与免责)

## 功能清单

### 系统管理
- 登录：图形验证码（一次性、120 秒）、连续密码错误 5 次锁定 10 分钟、单 IP 每分钟 20 次限流
- RBAC：用户 / 角色 / 菜单（目录 M、菜单 C、按钮 F 权限点）；权限在每次请求时从数据库加载，角色调整下一次请求即生效
- 数据范围：财务收付款按角色强制过滤（销售员只见收款、采购员只见付款）
- 操作日志（`@OperLog` 切面，密码字段脱敏、参数与结果截断）、登录日志（含失败原因与真实来源 IP）
- 个人中心：资料、修改密码（改密后撤销全部 token）

### 基础资料
- 商品分类（树形）、商品档案（编码、条码、规格、单位、参考进价/售价、安全库存上下限、图片上传）

  - 商品导入 / 导出 Excel（逐行反馈成功与失败原因）、关键字模糊查询（自动转义 `% _ \`）
- 客户 / 供应商（编码唯一、期初应收应付）、仓库（默认仓库唯一、启用停用）

### 采购管理
- 采购入库单：草稿 → 审核入库（移动加权平均成本、写入库存流水）→ 作废；服务端重算总额
- 付款登记（累计已付不可超过总额）；已付款、存在未作废退货单时禁止作废
- 采购退货单：基于原入库单、可退数量双重校验（创建 + 审核加行锁复核）、按原成本冲减库存

### 销售管理
- 销售出库单：草稿 → 审核出库（按 `productId` 升序行锁扣减、回填出库成本）→ 作废（按原成本回补）；库存不足整单回滚
- 收款登记（累计已收不可超过总额）；已收款、存在有效退货单时禁止作废
- 销售退货单：可退数量校验、审核入库成本取原销售明细成本价

### 库存管理
- 库存查询（仓库、关键字、预警类型）、商品库存详情（各仓 + 近 10 条流水）、库存流水（业务类型 1–10，可跳转对应单据）
- 库存调整：盘盈 / 盘亏 / 报损 / 报溢 / 其他；正数自动取均价或指定价、负数按当前均价出库；作废反向冲销
- 库存盘点：同仓唯一草稿、按仓库生成账面快照、录入实盘、审核按实时库存重算差异并调整库存；已审核不可作废/编辑/删除
- 库存调拨：调出仓出库 → 调入仓入库、成本传递；调出不足整单回滚；调入仓已售空则作废失败
- 库存预警：缺货（`quantity < min_stock`）与积压（`quantity > max_stock`），附建议补货数量

### 报表与财务
- 经营看板：9 项指标卡（今日/本月销售额与采购额、本月毛利、库存总值、库存预警、应收/应付余额）、近 30 日趋势、销售 Top5、最近单据
- 报表：进销存汇总、销售报表（按商品/客户/业务员/按日）、采购报表（按商品/供应商/按日）、毛利报表（按商品/客户/按日）、应收应付（汇总 + 明细）
- 全部报表支持导出 Excel（EasyExcel）；导出须同时具备 `report:export` 与对应 `report:*:view` 权限并记录操作日志
- 收付款记录：分页查询、详情（按角色数据范围过滤）

### 微信小程序（多角色）
- 原生小程序，登录绑定（`wx.login` → openid；未绑定返回 5 分钟一次性 `bindTicket` 绑定 ERP 账号）、工作台（按权限动态入口 + 4 项指标卡 + 7 日趋势）、扫码入库 / 扫码出库、移动开单、库存查询与预警、库存盘点（建单/录实盘/审核）、单据列表与详情、经营简报（老板）、我的（改密 / 解绑 / 退出）
- 与 PC 共用同一套后端单据服务，库存与成本口径一致；小程序专属接口以 `mini:*` 权限点由接口层校验

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5.16、Spring Security 6、MyBatis-Plus 3.5.19、JJWT 0.13.0、MySQL Connector/J、Spring Data Redis (Lettuce)、EasyExcel 4.0.3、Hutool 5.8.48、springdoc-openapi 2.10.2、Lombok |
| 数据库 / 缓存 | MySQL 8+ / 9.x（29 张表）、Redis 6+（登录态、验证码、单号、限流、缓存、防重提交） |
| PC 前端 | Vue 3.5.48、Vite 8、Vue Router 5、Pinia 4、Element Plus 2.14、Axios 1.22、ECharts 6、Day.js |
| 小程序 | 原生微信小程序（WXML / WXSS / JS，CommonJS），13 个页面、4 个 tab、5 个自定义组件 |
| 测试 | JUnit 5 + Spring Boot Test + MockMvc、Vitest 5 + happy-dom + @vue/test-utils、Playwright 1.66 |

## 系统架构

```
┌──────────────────────┐     ┌──────────────────────┐
│  PC 管理后台          │     │  微信小程序            │
│  Vue3 + Element Plus │     │  原生小程序（多角色）    │
│  Pinia / ECharts     │     │  wx.login / 扫码       │
└──────────┬───────────┘     └──────────┬───────────┘
           │ HTTP JSON（JWT Bearer）      │
           ▼                              ▼
┌──────────────────────────────────────────────────┐
│            Spring Boot 3.5 单体应用               │
│  Controller ─► Service ─► Mapper(MyBatis-Plus)   │
│  Security(JWT + RBAC) │ AOP(操作日志/防重) │ 全局异常 │
│  StockService（行锁 + 移动加权平均 + 流水）          │
│  ReportService（报表 / 看板缓存）                  │
└───────────┬───────────────────┬──────────────────┘
            ▼                   ▼
      ┌──────────┐        ┌──────────┐
      │  MySQL   │        │  Redis   │
      │ 业务 + 日志│        │ 登录态/验证码/单号/缓存/限流 │
      └──────────┘        └──────────┘
```

- 后端按业务分包：`com.lighterp.security`、`common`、`config`、`module.{system,basic,purchase,sales,finance,inventory,report,miniapp}`
- 统一返回体 `Result{code,msg,data,timestamp}`、分页 `PageResult{list,total,pageNum,pageSize}`（`pageSize` 1–100）；`GlobalExceptionHandler` 保证 HTTP 状态码与业务码一致、不泄露堆栈与 SQL
- 库存核心：`StockServiceImpl.stockIn/stockOut` 要求调用方事务（`Propagation.MANDATORY`），`lockOrInit` + `selectForUpdate` 行锁，移动加权平均（`StockCalculator`），流水记录变更前后数量、单价、金额
- 单据审核/作废在写库后清理看板与简报缓存（`lighterp:cache:dashboard/brief`），报表缓存 TTL 60 秒

## 目录结构

```
.
├── backend/                     # Spring Boot 后端
│   ├── pom.xml
│   └── src/main/java/com/lighterp/
│       ├── common/              # Result、PageUtil、RedisService、ClientIpResolver、全局异常等
│       ├── config/              # MyBatis-Plus、Redis、WebMvc、Clock 等配置
│       ├── security/            # JWT、TokenService、PermissionService(@ss)、OperLog、RepeatSubmit
│       └── module/
│           ├── system/          # 认证、用户、角色、菜单、日志
│           ├── basic/           # 分类、商品、客户、供应商、仓库、文件上传
│           ├── purchase/        # 采购入库、采购退货
│           ├── sales/           # 销售出库、销售退货
│           ├── finance/         # 收付款
│           ├── inventory/       # 库存、流水、调整、盘点、调拨、预警
│           ├── report/          # 看板、报表、导出
│           └── miniapp/         # 小程序专用接口与微信登录
│   └── src/test/java/           # 单元测试 + 集成测试（*Test / *IT）
├── frontend/                    # PC 管理后台（Vue 3 + Vite）
│   ├── src/{api,components,layout,router,stores,styles,utils,views}
│   ├── tests/unit/              # Vitest 单元测试
│   ├── e2e/                     # Playwright E2E 与截图脚本
│   └── package.json
├── miniapp/                     # 微信小程序（原生）
│   ├── pages/{login,home,stock,sale,check,order,report,mine}
│   ├── components/{stat-card,product-card,order-card,mini-chart,empty}
│   └── utils/{request,auth,logic,scan}.js
├── sql/
│   ├── 01_schema.sql            # 建表（29 张）
│   ├── 02_init_data.sql         # 菜单、权限、角色、默认仓库、账号
│   ├── 03_demo_data.sql         # 演示数据（基准日期 2026-12-19）
│   └── lighterp.sql             # 01 + 02 + 03 合并版
├── scripts/                     # 开发 / 测试 / 验证脚本（全部把缓存与临时目录指向 F 盘 .cache）
│   ├── _env.sh                  # 加载 .cache/env.local.sh 并导出环境变量
│   ├── check-env.sh             # 环境预检（Java/Node/Maven/MySQL/Redis/端口）
│   ├── db-init.sh               # 重建 lighterp / lighterp_test / lighterp_e2e 三库
│   ├── dev-backend.sh / dev-frontend.sh
│   ├── mvn.sh / run-test.sh     # F 盘 Maven 封装与指定测试运行
│   ├── e2e.sh                   # E2E 全链路（重建库 → 起后端/前端 → Playwright → 清理）
│   ├── miniapp-verify.sh / .js  # 小程序静态校验
│   └── verify.sh                # 一键回归：后端 + 前端 + E2E + 小程序
├── docs/
│   ├── superpowers/specs/       # 设计文档
│   ├── plans/                   # 实现计划
│   ├── reviews/                 # 代码审查 / 安全审查 / 测试报告 / 小程序验证
│   └── demo/screenshots/        # 39 张演示截图
├── CONTEXT.md                   # 项目上下文速览
└── README.md
```

## 环境要求

| 工具 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17 | 后端编译与运行 |
| Maven | 3.9+ | 项目脚本使用仓库内 `.tools/maven`（F 盘），本地仓库 `.cache/maven-repo` |
| Node.js | 20+（已验证 24.9） | 前端构建 / Vitest / Playwright |
| MySQL | 8.0+（已验证 9.5） | 三个库：`lighterp`、`lighterp_test`、`lighterp_e2e` |
| Redis | 6+（已验证 6.2） | 建议与 MySQL 分开部署（默认配置指向虚拟机 `192.168.8.131`） |
| Chrome | 最新 | E2E 使用 `channel: 'chrome'`，无需下载 Playwright 浏览器 |
| 微信开发者工具 | 最新 | 运行 `miniapp/`；CLI 需开启服务端口（详见小程序验证文档） |

> 项目约定：所有缓存、临时目录、依赖不落 C 盘（`.cache/`、`.tools/` 已被 `.gitignore` 忽略）。`scripts/_env.sh` 会把 `TMP/TEMP/TMPDIR`、npm cache、Maven 本地仓库指向仓库内目录。

## 快速开始

### 1. 准备本地环境变量

复制并填写 `.cache/env.local.sh`（该文件被 git 忽略，不会被提交）：

```bash
# .cache/env.local.sh
export LIGHTERP_DB_USERNAME=root
export LIGHTERP_DB_PASSWORD=你的MySQL密码
export LIGHTERP_REDIS_HOST=127.0.0.1      # 或虚拟机 IP，如 192.168.8.131
export LIGHTERP_REDIS_PORT=6379
export LIGHTERP_REDIS_PASSWORD=你的Redis密码
```

> 若 MySQL / Redis 与 `scripts/_env.sh` 默认值不同，也可以直接 `export` 环境变量；`scripts/_env.sh` 会优先加载 `.cache/env.local.sh`。

### 2. 环境预检与数据库初始化

```bash
bash scripts/check-env.sh     # 检查 Java / Node / Maven / MySQL / Redis 与端口 8080、5173
bash scripts/db-init.sh       # 重建 lighterp / lighterp_test / lighterp_e2e 并导入 SQL
```

也可以手动导入（以 `lighterp` 为例）：

```bash
mysql -uroot -p -e "CREATE DATABASE lighterp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -uroot -p lighterp < sql/01_schema.sql
mysql -uroot -p lighterp < sql/02_init_data.sql
mysql -uroot -p lighterp < sql/03_demo_data.sql   # 可选：演示数据
# 或一次性导入合并版：mysql -uroot -p lighterp < sql/lighterp.sql
```

> `03_demo_data.sql` 以 **2026-12-19** 为基准日期生成（看板「今日」与最近 30 日数据）。如需在之后的日期演示，可重新生成：
> `python scripts/gen_demo_data.py --date YYYY-MM-DD --out sql/03_demo_data.sql`，再执行 `cat sql/01_schema.sql sql/02_init_data.sql sql/03_demo_data.sql > sql/lighterp.sql`。

### 3. 启动后端（默认 dev profile，端口 8080）

```bash
bash scripts/dev-backend.sh
# 等价于：scripts/mvn.sh -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev
# 或打包后运行：
bash scripts/mvn.sh -f backend/pom.xml -q -DskipTests package
java -Dfile.encoding=UTF-8 -jar backend/target/lighterp-server.jar --spring.profiles.active=dev
```

- `dev` profile：数据库 `lighterp`、Redis DB 0、Swagger 开启（`http://localhost:8080/swagger-ui.html`）、微信 mock 开启
- 健康检查：`GET http://localhost:8080/api/auth/captcha` 返回 200 JSON 即为就绪

### 4. 启动 PC 前端（端口 5173）

```bash
bash scripts/dev-frontend.sh    # 等价于 cd frontend && npm run dev
```

浏览器打开 `http://localhost:5173`（Vite 已把 `/api` 代理到 `http://localhost:8080`）。生产构建：`cd frontend && npm run build`。

### 5. 运行微信小程序

1. 打开微信开发者工具 → 导入项目 → 目录选择 `miniapp/`（`project.config.json` 中 appid 为测试号 `touristappid`）
2. 详情 → 本地设置 → 勾选「不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书」
3. 登录方式：
   - **微信一键登录**（模拟器 / 真机）：`wechat.mock=true` 时 `code` 由 `MockWeChatService` 映射为 `mock_` + 设备号，首次会进入绑定 ERP 账号页面（如 `warehouse / 123456`）
   - **开发模式账号密码登录**：登录页点击「账号密码登录（开发模式）」，输入 `warehouse / 123456` 等演示账号即可；`wechat.mock=false`（生产）时该入口与 `/api/mini/auth/dev-login` 自动禁用
4. 接口地址在 `miniapp/utils/request.js` 与 `miniapp/app.js` 中为 `http://localhost:8080/api`；真机预览请改为电脑局域网 IP

### 6. 静态校验与一键验证

```bash
bash scripts/miniapp-verify.sh   # 小程序 JSON / JS 语法 / WXML 配对 / 页面与组件引用 / 路由检查
bash scripts/verify.sh          # 后端测试 + 前端单测与构建 + E2E + 小程序校验（--skip-e2e 可跳过 E2E）
```

## 默认账号

| 账号 | 密码 | 角色 | 说明 |
| --- | --- | --- | --- |
| `admin` | `admin123` | ADMIN | 系统管理员（内置，不可删除/停用/改角色） |
| `purchaser` | `123456` | PURCHASER | 采购员：采购入库/退货、付款、库存查看、进销存/采购报表、小程序扫码入库 |
| `sales` | `123456` | SALES | 销售员：销售出库/退货、收款、库存查看、销售/毛利/应收报表、小程序移动开单 |
| `warehouse` | `123456` | WAREHOUSE | 仓管员：库存查询/流水/调整/盘点/调拨/预警、单据查看、小程序扫码出入库与盘点 |
| `boss` | `123456` | BOSS | 老板：看板与全部报表（只读）、库存与单据查看、小程序经营简报 |

> 仅为开发 / 演示环境默认账号，生产部署请立即修改密码并删除演示数据（`03_demo_data.sql`）。

## 配置说明（环境变量）

| 环境变量 | 默认值（dev / test / e2e） | 说明 |
| --- | --- | --- |
| `LIGHTERP_DB_USERNAME` / `LIGHTERP_DB_PASSWORD` | `root` / `root`（test、e2e） | MySQL 账号密码；**prod 无默认值，缺失即启动失败** |
| `LIGHTERP_DB_URL` | 各 profile 内写死的本地库地址 | 仅 prod 支持覆盖 |
| `LIGHTERP_REDIS_HOST` / `LIGHTERP_REDIS_PORT` | `192.168.8.131` / `6379`（dev/test/e2e） | Redis 地址 |
| `LIGHTERP_REDIS_PASSWORD` | 空（dev/test/e2e） | Redis 密码；**prod 无默认值，缺失即启动失败** |
| `LIGHTERP_JWT_SECRET` | 开发默认值（`application.yml`） | HS256 密钥，UTF-8 ≥ 32 字节；**prod 无默认值，缺失即启动失败** |
| `LIGHTERP_CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许的跨域来源（逗号分隔） |
| `LIGHTERP_UPLOAD_DIR` | `F:/2/erp/.cache/uploads` | 图片上传目录（e2e/test 使用 `.cache/tmp/*-uploads`） |
| `WECHAT_APPID` / `WECHAT_SECRET` | `wx-lighterp-dev` / 空 | 真实微信登录所需；`lighterp.wechat.mock=false` 时生效 |

Profile 一览：

| Profile | 数据库 | Redis DB | Swagger | 微信 mock | 上传目录 |
| --- | --- | --- | --- | --- | --- |
| `dev`（默认） | `lighterp` | 0 | 开 | true | `.cache/uploads` |
| `test` | `lighterp_test` | 15 | 关 | true | `.cache/tmp/test-uploads` |
| `e2e` | `lighterp_e2e` | 14 | 关 | true | `.cache/tmp/e2e-uploads` |
| `prod` | `lighterp`（`LIGHTERP_DB_URL`） | 0 | 关 | false | `LIGHTERP_UPLOAD_DIR` |

其他关键配置：

- `lighterp.security.login-fail-limit=5`、`login-fail-minutes=10`、`login-rate-limit-per-minute=20`、`captcha-expire-seconds=120`
- `lighterp.security.trust-forwarded-headers=false`（默认）：只信任 TCP 连接的真实来源 IP；仅当部署在会覆盖 `X-Forwarded-For` 的可信反向代理之后时才设为 `true`，否则客户端可伪造该头绕过登录 IP 限流
- Redis Key 统一前缀 `lighterp:`：`auth:token:{jti}`、`auth:tokens:{userId}`、`auth:captcha:{uuid}`、`auth:fail:{username}`、`auth:bind:{ticket}`、`ratelimit:login:{ip}`、`seq:{prefix}:{yyyyMMdd}`、`cache:dashboard`、`cache:brief`、`cache:basic:warehouses`、`stock:{wid}:{pid}`、`stock:detail:{pid}`、`repeat:{user}:{method}:{md5}`

## 测试与验证

| 层级 | 命令 | 用例数 | 结果 |
| --- | --- | --- | --- |
| 后端单元 + 集成（JUnit 5 + MockMvc + 真实 MySQL/Redis） | `bash scripts/mvn.sh -f backend/pom.xml test -Dtest='*Test,*IT'` | 188（37 个类） | 188 / 188 |
| 前端单元（Vitest）与构建 | `cd frontend && npm run test:run && npx vite build` | 83（14 个文件） | 83 / 83，构建通过 |
| E2E（Playwright，真实图形验证码登录） | `bash scripts/e2e.sh` | 44（8 个 spec） | 44 / 44 |
| 小程序静态校验 | `bash scripts/miniapp-verify.sh` | json=22 js=24 wxml=18 pages=13 components=5 | PASS |
| 一键回归 | `bash scripts/verify.sh` | 以上四项 | `VERIFY ALL PASS` |

- 单个测试类：`bash scripts/run-test.sh 'AuthIT,SalesOrderIT'`
- E2E 只跑某个 spec：`bash scripts/e2e.sh -- 01-auth`
- 测试库 `lighterp_test`（Redis DB 15）与 E2E 库 `lighterp_e2e`（Redis DB 14）由 `scripts/db-init.sh` / `scripts/e2e.sh` 自动重建，不影响 `lighterp` 演示库
- E2E 测试过程会重新生成 `docs/demo/screenshots/` 截图；如无更新意图，运行后可用 `git checkout -- docs/demo/screenshots` 还原
- 微信开发者工具 CLI 打开项目因「服务端口关闭」无法自动化，人工验收步骤见 [`docs/reviews/miniapp-verification.md`](docs/reviews/miniapp-verification.md)

## 截图

演示截图位于 [`docs/demo/screenshots/`](docs/demo/screenshots/)（39 张，1440×900，由 `frontend/e2e/screenshots.spec.js` 以演示账号真实登录后生成）：

| 模块 | 截图 |
| --- | --- |
| 登录与看板 | `01-login.png`、`02-dashboard.png` |
| 基础资料 | `03-basic-category.png`、`04-basic-product.png`、`05-basic-customer.png`、`06-basic-supplier.png`、`07-basic-warehouse.png` |
| 采购 | `08-purchase-order-list.png`、`09-purchase-order-create.png`、`10-purchase-order-detail.png`、`11-purchase-return.png` |
| 销售 | `12-sales-order-list.png`、`13-sales-order-create.png`、`14-sales-order-detail.png` |
| 库存 | `15-inventory-stock.png`、`16-inventory-flow.png`、`17-inventory-adjust.png`、`18-inventory-adjust-detail.png`、`19-inventory-check.png`、`20-inventory-check-detail.png`、`21-inventory-transfer.png`、`22-inventory-warning.png` |
| 报表与财务 | `23-report-stock-summary.png`、`24-report-sales.png`、`25-report-purchase.png`、`26-report-profit.png`、`27-report-receivable.png`、`28-finance-payment.png` |
| 系统管理 | `29-system-user.png`、`30-system-role.png`、`31-system-menu.png`、`32-system-operlog.png`、`33-system-loginlog.png`、`34-profile.png` |
| 多角色与权限 | `35-role-boss-dashboard.png`、`36-role-purchaser-purchase.png`、`37-role-sales-sales.png`、`38-role-warehouse-stock.png`、`39-error-403.png` |

示例：

![经营看板](docs/demo/screenshots/02-dashboard.png)
![商品管理](docs/demo/screenshots/04-basic-product.png)

## 文档索引

| 文档 | 路径 |
| --- | --- |
| 设计文档（头脑风暴结论） | [`docs/superpowers/specs/2026-12-18-lighterp-design.md`](docs/superpowers/specs/2026-12-18-lighterp-design.md) |
| 实现计划（任务 0–18、TDD 步骤） | [`docs/plans/2026-12-18-lighterp-implementation-plan.md`](docs/plans/2026-12-18-lighterp-implementation-plan.md) |
| 代码审查报告 | [`docs/reviews/code-review-report.md`](docs/reviews/code-review-report.md) |
| 安全审查报告（OWASP 视角） | [`docs/reviews/security-review-report.md`](docs/reviews/security-review-report.md) |
| 测试报告 | [`docs/reviews/test-report.md`](docs/reviews/test-report.md) |
| 小程序验证记录与人工验收清单 | [`docs/reviews/miniapp-verification.md`](docs/reviews/miniapp-verification.md) |
| 项目上下文速览 | [`CONTEXT.md`](CONTEXT.md) |

## 已知限制与免责

- **演示数据日期**：`sql/03_demo_data.sql` 以 2026-12-19 为基准生成；之后日期演示需重新运行 `scripts/gen_demo_data.py` 并重新拼接 `sql/lighterp.sql`。
- **生产部署**：`prod` profile 要求通过环境变量注入 `LIGHTERP_JWT_SECRET`（≥ 32 字节）、`LIGHTERP_DB_PASSWORD`、`LIGHTERP_REDIS_PASSWORD`，未注入会启动失败；`lighterp.wechat.mock=false` 时需提供真实 `WECHAT_APPID` / `WECHAT_SECRET`，`/api/mini/auth/dev-login` 自动禁用。
- **HTTPS**：后端未内置 TLS 终止，生产应置于反向代理之后并开启 `lighterp.security.trust-forwarded-headers=true`（仅在代理覆盖 `X-Forwarded-For` 时）。
- **默认账号**：`admin/admin123` 与演示账号仅为本地开发/演示用途，请勿在生产使用。
- **审核口径**：报表导出同时校验 `report:export` 与对应 `report:*:view`；`GET /api/reports/export?report=sales` 对采购员返回 403。
- **依赖漏洞扫描**：未接入自动化 dependency-check / `npm audit` 流水线，依赖版本清单见安全审查报告。
- **小程序真机**：`miniapp/utils/request.js` 与 `miniapp/app.js` 的 `BASE_URL` 为 `http://localhost:8080/api`，真机预览需改为局域网 IP；真实微信登录需自备已认证的小程序 AppID / AppSecret。
- **演示视频**：本项目不提供演示视频（按需求省略）；演示素材以 `docs/demo/screenshots/` 的 39 张截图与各审查/测试报告为准。
- **规范性说明**：后端代码遵循统一返回体、参数校验、权限注解、JavaDoc 注释；`selectForUpdate` 等行锁查询使用显式列清单，项目内无 `SELECT *`、无 XML `${}`、前端无 `v-html`。
