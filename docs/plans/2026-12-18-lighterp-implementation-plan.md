# 轻舟进销存 LightERP 实现计划

> **面向 AI 代理的工作者：** 必需子技能：使用 subagent-driven-development（推荐）或 executing-plans 逐任务实现此计划。步骤使用复选框（`- [ ]`）语法来跟踪进度。

**目标：** 实现一套 SpringBoot + Vue 3 + 微信小程序的轻量级进销存 ERP（采购、销售、库存、收付款、报表、RBAC、多角色小程序），并通过 TDD、集成测试、E2E、代码审查、安全审查与演示视频完成毕业设计全流程。

**架构：** 模块化单体后端（Spring Boot 3.5 + MyBatis-Plus + Spring Security JWT + Redis + MySQL，按业务分包），PC 管理后台（Vue 3 + Vite + Element Plus + Pinia + ECharts），原生微信小程序（多角色：仓管扫码出入库/盘点、业务员移动开单、老板经营简报）。库存变更统一走 `StockService`（行锁 + 移动加权平均 + 流水）。

**技术栈：** Java 17、Spring Boot 3.5.16、MyBatis-Plus 3.5.19、springdoc 2.10.2、EasyExcel 4.0.3、Hutool 5.8.48、JJWT 0.13.0、MySQL 9.5、Redis 6.2；Vue 3.5.48、Vite 8.4.4、Element Plus 2.14.10、Pinia 4.1.1、Vue Router 5.7.5、ECharts 6.1.0、Vitest 5.1.2、Playwright 1.66.1；原生微信小程序。

**规格：** `docs/superpowers/specs/2026-12-18-lighterp-design.md`（下称「设计」）与 `docs/plans/backend-conventions.md`（下称「约定」，所有后端/测试实现的强制基准）。

---

## 全局约束

- 所有文件、缓存、工具、临时目录**只写 F 盘**（`F:\2\erp` 及 `.cache`、`.tools`）；禁止写 C 盘项目文件（设计 §3.2）；Maven 必须用 `./scripts/mvn.sh`；npm 必须带 `npm_config_cache=F:/2/erp/.cache/npm-cache`，`TMP/TEMP/TMPDIR=F:/2/erp/.cache/tmp`。
- 不用 RabbitMQ、Elasticsearch、Kafka、微服务；只用 MySQL + Redis。
- 后端路径前缀 `/api`；统一返回体 `Result<T>{code,msg,data,timestamp}`，HTTP 状态码 = `code`（约定 §1）。
- 金额/数量一律 `BigDecimal`（数量 3 位、单价 4 位、金额 2 位）；禁止 `double/float`。
- 权限：所有业务接口 `@PreAuthorize("@ss.hasPerm(...)")`（约定 §2.2、§2.3）；权限码以约定 §2.3 为唯一来源。
- 库存变更必须经 `StockService.stockIn/stockOut`，加锁顺序 `(warehouseId, productId)` 升序；业务 Service 审核/作废 `@Transactional(rollbackFor = Exception.class)`（设计 §6.3、约定 §5）。
- 业务规则以设计 §5、§6.6、§7 与约定 §7、§8 为准（作废依赖、退货口径、报表日期口径=业务日期、应收应付公式等）。
- 不写 `v-html`；XML 不用 `${}`；排序白名单；模糊查询转义。
- 测试库 `lighterp_test`（Redis DB 15），E2E 库 `lighterp_e2e`（Redis DB 14），演示库 `lighterp`（Redis DB 0）。MySQL `127.0.0.1:3306` root/root；Redis `192.168.8.131:6379`，密码由 `LIGHTERP_REDIS_PASSWORD` 或 `application-dev.yml` 默认值提供（虚拟机须开机）。
- 每个任务结束：测试通过 → `git add` 相关文件 → commit（中文 Conventional Commits）。
- 每个任务必须遵守约定 §0–§12 的命名与签名（类型一致性）。

## 审查重点（Review Focus）

1. **并发/重复操作**：同商品同仓并发出库或重复审核同一单据 → 希望不超卖、不重复扣减/回填、不出现负库存（对应任务：T5 并发集成测试 `ConcurrentStockIT`、T6/T7 各审核幂等测试）。
2. **越权访问**：无 token、低权限角色调用管理接口/他人数据/小程序受限接口 → 希望 401/403 且不泄露数据（对应任务：T3 权限集成测试、T1 权限码与 T3 IT 校验、T15 小程序权限测试）。
3. **作废与退货的边界**：已收款/已付款单据作废、原单存在草稿/已生效退货时作废、超量退货、作废退货单、库存不足时作废 → 希望按设计 §5.10/5.3 明确拒绝或正确冲销（对应任务：T6、T7、T8 的作废与退货测试）。
4. **金额精度与报表口径**：多次不同价入库后的移动加权平均、退货后毛利、跨日期区间进销存汇总、小数四舍五入 → 希望结果与设计 §6.2/§6.6 公式一致（对应任务：T5 单元测试、T6、T7、T9 报表数值测试）。
5. **输入边界与恶意输入**：超大分页、负数/超精度数量、非法日期、非图片文件上传、XSS/SQL 注入文本、排序/分组参数 → 希望 400 拒绝或安全处理、不回显未转义内容（对应任务：T3、T4、T9、T17 安全测试）。

---

## 文件结构（顶层）

```
backend/                                 后端（Maven）
  pom.xml
  src/main/java/com/lighterp/
    LightErpApplication.java
    common/  config/  security/
    module/system/{controller,service,mapper,entity,dto,vo}
    module/basic/...  module/inventory/...  module/purchase/...  module/sales/...
    module/finance/...  module/report/...  module/miniapp/{controller,service,vo}
  src/main/resources/{application*.yml, mapper/**/*.xml}
  src/test/java/com/lighterp/{support,module/... 单元与集成测试}
sql/{01_schema.sql,02_init_data.sql,03_demo_data.sql,lighterp.sql}
frontend/                                Vue3 管理后台（见 T10–T13、T16）
  src/{main.js,App.vue,api/,assets/,components/,directives/,layout/,router/,stores/,utils/,views/}
  tests/  e2e/  vite.config.js  vitest.config.js
miniapp/                                 原生小程序（T15）
scripts/{mvn.sh,maven-settings.xml,db-init.sh,dev-backend.sh,dev-frontend.sh,check-env.sh,verify.sh,e2e.sh,miniapp-verify.sh}
docs/{superpowers/specs/,plans/,reviews/,demo/}
```

---

## 任务 0：环境探测与脚本（基础，已完成大半）

**文件：**
- 已有：`scripts/mvn.sh`、`scripts/maven-settings.xml`、`backend/pom.xml`、`backend/src/main/resources/application*.yml`、`backend/src/main/java/com/lighterp/LightErpApplication.java`
- 创建：`scripts/db-init.sh`、`scripts/check-env.sh`、`scripts/dev-backend.sh`、`scripts/dev-frontend.sh`
- 修改：`backend/src/main/resources/application-e2e.yml`（新增）、`application-test.yml`

- [ ] **步骤 1**：写 `scripts/db-init.sh`：用 `mysql -uroot -proot` 创建 `lighterp`、`lighterp_test`、`lighterp_e2e`（`utf8mb4`），按参数导入 `sql/01_schema.sql`、`sql/02_init_data.sql`、`sql/03_demo_data.sql`（`lighterp` 三份全导；`lighterp_test` 导 01+02；`lighterp_e2e` 导 01+02+03）；`--schema-only` 选项只导表结构。
- [ ] **步骤 2**：写 `scripts/check-env.sh`：检查 MySQL 可连、Redis `PING` 可通（用 `LIGHTERP_REDIS_PASSWORD` 或默认值，`python` socket 或 `redis-cli` 不可用时用 python 脚本）、8080/5173 端口、Node/Java 版本；输出 PASS/FAIL 列表，若有失败返回非 0。
- [ ] **步骤 3**：写 `scripts/dev-backend.sh`（`./scripts/mvn.sh -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev`）与 `scripts/dev-frontend.sh`（npm cache 环境变量 + `npm run dev`）。
- [ ] **步骤 4**：写 `application-e2e.yml`（库 `lighterp_e2e`、Redis DB 14、`wechat.mock=true`、上传目录 `.cache/tmp/e2e-uploads`）。
- [ ] **步骤 5**：`git add` 并 commit：`chore: 环境脚本与多 profile 配置`。

**完成标准：** `./scripts/check-env.sh` 在虚拟机开机时全 PASS。

---

## 任务 1：SQL 表结构与种子数据

**文件：**
- 创建：`sql/01_schema.sql`、`sql/02_init_data.sql`、`sql/03_demo_data.sql`、`sql/lighterp.sql`
- 参考：设计 §8（表清单与字段）、约定 §2.3–§2.4、§11

- [ ] **步骤 1**：按设计 §8.1–§8.3 写 `sql/01_schema.sql`：29 张表 + 索引 + 唯一键 + 注释；`inv_flow.biz_date DATE`；`inv_stock` 唯一键；单据表软删 `deleted`；`sys_user.openid` 唯一可空。
- [ ] **步骤 2**：写 `sql/02_init_data.sql`：5 角色、5 用户（BCrypt 哈希：admin123 / 123456）、完整菜单与权限点（权限码与约定 §2.3 完全一致）、role_menu（按约定 §2.4 由 SQL 生成）、默认仓库（`主仓库`，code `WH001`，is_default=1）。**菜单路径/组件路径须与前端路由一致**（约定 §2.3 权限码；设计 §10.1 路由；T10 前端路由表以 `sys_menu` 的 path/component 为准：目录 `menu_type=M`，页面 `menu_type=C`，按钮 `menu_type=F`）。
- [ ] **步骤 3**：写 `sql/03_demo_data.sql`：8 个分类、≥20 个商品（含条码 `6900000000001` 起、参考价、上下限）、≥6 客户、≥4 供应商、2 仓库、及其已有库存/流水记录的合理演示数据。**演示数据必须满足**：`inv_stock` 与 `inv_flow` 一致（每个 (仓库,商品) 的库存 = 入库合计 − 出库合计；均价与流水一致）；近 30 天有采购入库与销售出库已生效单据（客户/商品多样），有草稿单据、有已作废单据各至少 1 张；至少 2 个商品低于 min_stock（触发预警）；有部分收付款记录；应收/应付非零。演示数据必须与库表约束、业务公式一致（可用脚本校验，见 T13）。
- [ ] **步骤 4**：合并生成 `sql/lighterp.sql`（01+02+03）。
- [ ] **步骤 5**：执行 `scripts/db-init.sh`，验证三库导入成功；`mysql` 查询各表行数。
- [ ] **步骤 6**：Commit：`feat(db): 数据库表结构、系统种子数据与演示数据`。

**完成标准：** 三库导入成功，行数符合预期；`02_init_data.sql` 中权限码集合 = 约定 §2.3 清单。

---

## 任务 2：公共基础层（common + config + security 骨架）

**文件：**
- 创建：`com.lighterp.common.*`（约定 §0、§1、§3、§4 所列全部类）、`com.lighterp.config.*`、`com.lighterp.security.*`（JwtTokenProvider、TokenService、LoginUser、properties、SecurityConfig、JwtAuthenticationFilter、PermissionService、RepeatSubmit+切面、OperLog+切面、EntryPoint/DeniedHandler）
- 测试：`src/test/java/com/lighterp/common/StockCalculatorPlaceholderTest`?（不需要）；`common/ResultTest`、`security/JwtTokenProviderTest`、`common/StrUtilsTest`、`common/JsonUtilsTest`、`security/PermissionServiceTest`（单元）

- [ ] **步骤 1（TDD）**：写单元测试：
  - `ResultTest`：`Result.ok()` code=200 msg="操作成功" data=null；`Result.fail(ErrorCode.FORBIDDEN,"x")` code=403。
  - `JwtTokenProviderTest`：生成→解析 roundtrip，claims `uid/username/client/jti/subject` 一致；过期/篡改 token 抛 `JwtException`；secret 短于 32 字节抛 `IllegalArgumentException`。
  - `StrUtilsTest`：`like("50%_a\\b")` → `"%50\\%\\_a\\\\b%"`。
  - `JsonUtilsTest`：LocalDateTime/LocalDate 序列化格式；未知字段忽略。
  - `PermissionServiceTest`（Mockito mock `SecurityUtils` 静态用 `mockStatic`）：ADMIN 角色 → 任意 perm true；普通角色按 perms 集合判断；未登录 false；`hasAnyPerm` 任一成立即 true。
- [ ] **步骤 2**：运行 `./scripts/mvn.sh -f backend/pom.xml test -Dtest='ResultTest,JwtTokenProviderTest,StrUtilsTest,JsonUtilsTest,PermissionServiceTest'` 确认失败（类不存在）。
- [ ] **步骤 3**：按约定 §1–§4 实现全部公共类与安全骨架（含 `GlobalExceptionHandler`、`SecurityConfig`、`JwtAuthenticationFilter`、`TokenService`、`SeqService`、`AuditMetaObjectHandler`、`GlobalExceptionHandler` 不入日志的敏感字段处理）。`DaoAuthentication` 不需要（登录手写 BCrypt 校验）。
- [ ] **步骤 4**：运行上述测试通过；`./scripts/mvn.sh -f backend/pom.xml -DskipTests compile` 通过。
- [ ] **步骤 5**：Commit：`feat(common): 统一返回、异常处理、JWT 登录态、权限服务与公共工具`。

**完成标准：** 测试全绿；应用 `SpringBootTest` 空上下文可启动（由 T3 验证）。

---

## 任务 3：系统管理 + 认证（后端）

**文件：**
- 创建：`module/system/{controller,service,mapper,entity,dto,vo}`（`AuthController`、`SystemUserController`、`SystemRoleController`、`SystemMenuController`、`OperLogController`、`LoginLogController`、`SysUser`、`SysRole`、`SysMenu`、`SysUserRole`、`SysRoleMenu`、`SysOperLog`、`SysLoginLog`、`UserAuthLoader` (在 security 包，接口 `LoginUser loadLoginUser(Long userId, String client, String jti)`)）、`module/system/service/{AuthService,SystemUserService,SystemRoleService,SystemMenuService,LogQueryService}`
- 测试：`src/test/java/com/lighterp/module/system/AuthIT.java`、`SystemUserIT.java`、`SystemRoleIT.java`、`module/system/AuthServiceTest`（锁定/限流逻辑用 Mockito）、`support/BaseIntegrationTest.java`（约定 §10）、`support/IntegrationTestBootstrap`（`@BeforeAll` 加载 schema：测试库由 `db-init.sh` 建好，BaseIntegrationTest 提供）。
- 注意：`BaseIntegrationTest` 需要 `RedisService` 读验证码。

- [ ] **步骤 1**：先写 `support/BaseIntegrationTest.java` 与 `system/AuthIT`（用例：验证码获取返回 uuid+base64 png；captcha 缺失/错误 → 400「验证码错误」且验证码一次性（同一 uuid 第二次用 → 400）；正确登录 admin/admin123 → 200 + token；错误密码 → 400「用户名或密码错误」；不存在用户 → 同样 400 不泄露；连续 5 次失败后第 6 次（即使密码正确）→ 423；停用用户 → 400「账号已停用」；`GET /api/auth/info` 无 token → 401；带 token → 200 含 user/roles/perms/menus；`PUT /api/auth/password` 旧密码错误 → 400，成功 → 旧 token 失效（401）；`POST /api/auth/logout` 后原 token → 401；登录日志落库行数为成功+失败次数；IP 限流（单独用例：连续 21 次错误验证码 → 429，清理 key）。
- [ ] **步骤 2**：`SystemUserIT`：分页/关键字；新增用户（用户名重复 → 400）；分配角色；重置密码后可用 123456 登录；禁用用户后其 token 访问受保护接口 → 401；删除 admin → 400；删除自己 → 400；删除有业务引用的用户？不适用（不校验）。普通用户 SALES 调用 `/api/system/users` → 403；无 token → 401。`update` 不接受空密码改密。
- [ ] **步骤 3**：`SystemRoleIT` / `SystemMenuIT` / 日志接口 IT：角色 CRUD、角色分配菜单（`PUT /roles/{id}/menus`）后该角色用户新登录权限变化；`GET /roles/{id}/menus` 返回 menuId 列表；菜单树 CRUD；`oper-logs` 分页与筛选（title、operName、status、日期）、`DELETE /oper-logs/clear` 后清空；`login-logs` 分页。
- [ ] **步骤 4**：实现全部类（`AuthService.login`：限流→锁定→验证码→用户→BCrypt→状态→重置计数→签发 token→lastLoginTime→登录日志；`captcha`；`logout`；`info`：返回 `user{id,username,nickname,avatar}, roles, perms, menus`（菜单树为当前用户角色关联的 M/C 菜单，按 sort 排序，字段 `id,parentId,name,path,component,icon,type,sort,children`）；`updatePassword`；`SystemUserService`（CRUD、`assignRoles`、`resetPassword`、`changeStatus`，`list` 返回 `{id,username,nickname,phone,email,avatar,status,roles[],roleIds[],hasOpenid,lastLoginTime,createTime}`，查询排除 password；角色编码条件）、`SystemRoleService`（CRUD，删除前校验是否有用户引用 → 400；`menuIds`）、`SystemMenuService`（树 CRUD，删除有子节点/被角色引用 → 400）、`LogQueryService`）。
- [ ] **步骤 5**：运行 `./scripts/mvn.sh -f backend/pom.xml test -Dtest='*IT'` → 通过。
- [ ] **步骤 6**：Commit：`feat(system): 认证登录、RBAC 用户角色菜单与日志管理`。

**完成标准：** 上述 IT 全绿。

---

## 任务 4：基础资料（后端）

**文件：**
- 创建：`module/basic/{controller,service,mapper,entity,dto,vo}`：`CategoryController`、`ProductController`、`CustomerController`、`SupplierController`、`WarehouseController`、`FileController`、`CategoryService`、`ProductService`、`CustomerService`、`SupplierService`、`WarehouseService`、`FileStorageService`、实体 `BasCategory/BasProduct/BasCustomer/BasSupplier/BasWarehouse`、`ProductExcelListener`、`BasicCacheService`（删缓存辅助）。
- 测试：`module/basic/BasicCrudIT`（一个类覆盖五类资源）、`ProductImportExportIT`、`FileUploadIT`、`BasicCacheTest`（可选）。

- [ ] **步骤 1**：写 IT：
  - 分类：创建树（两级）、列表树、修改、删除含商品分类 → 400、删除含子分类 → 400。
  - 商品：CRUD、分页关键字/分类/状态筛选、条码检索 `GET /products/barcode/{barcode}`（不存在 → 404）、options（仅 status=1）、唯一 sku_no 重复 → 400、负价格 → 400、数量精度 >3 位 → 400、停用后不在 options、删除被库存引用 → 400。
  - 客户/供应商/仓库：CRUD、唯一 code、删除被引用 → 400、仓库默认标记唯一（设某仓 is_default=1 时其他仓置 0）。
  - 导入：构造内存 xlsx（EasyExcel 写）上传 → `successCount=2, failCount=1, errors[0].row` 等；编码重复、缺名称报错；分类自动创建。
  - 导出：`GET /products/export` → Content-Type xlsx，内容可被 EasyExcel 读回行数一致。
  - 上传：png 成功返回 `/uploads/...` 且文件存在（在测试上传目录）；fake png（`.png` 文本）→ 400；`.exe` → 400；>2MB → 400；路径穿越文件名 `../../a.png` → 仍存到日期目录（随机文件名）。
  - 缓存：`warehouses/options` 第二次读走缓存（Redis key 存在），新增仓库后缓存被删。
  - 权限：SALES 新增商品 → 403；WAREHOUSE 读商品列表 → 200。
- [ ] **步骤 2**：运行测试确认失败。
- [ ] **步骤 3**：实现类（按约定 §7 基础资料规则与 §9；`FileStorageService` 校验扩展名 + Content-Type + 魔数：png `89 50 4E 47`、jpg `FF D8 FF`、gif `47 49 46 38`、webp `RIFF....WEBP`；随机文件名 `UUID`；目录 `yyyyMMdd`；`/uploads/**` 资源映射在 `WebMvcConfig`）。
- [ ] **步骤 4**：测试通过；Commit：`feat(basic): 商品分类商品客户供应商仓库与文件上传导入导出`。

**完成标准：** `BasicCrudIT`、`ProductImportExportIT`、`FileUploadIT` 全绿。

---

## 任务 5：库存核心（StockCalculator 单元 + StockService + StockQuery + 并发）

**文件：**
- 创建：`module/inventory/service/{StockCalculator,StockService,StockServiceImpl,StockQueryService,StockQueryServiceImpl}`、`module/inventory/entity/{InvStock,InvFlow}`、`module/inventory/mapper/{InvStockMapper,InvFlowMapper}`（含 XML `mapper/inventory/InvStockMapper.xml` 的 `lockOrInit`/`selectForUpdate`）、`common/exception/InsufficientStockException`、`common/enums/BizType`
- 测试：`module/inventory/service/StockCalculatorTest`（单元）、`ConcurrentStockIT`（集成、非事务、多线程）、`StockServiceIT`

- [ ] **步骤 1**：写 `StockCalculatorTest`：
  - `inboundAvg(10, 10, 10, 120)` → `11.0000`；`inboundAvg(0,0,5,50)` → `10.0000`；`inboundAvg(3, 10.5000, 1, 12.3456)` → 计算 `(31.5+12.3456)/4 = 10.9614`；`inboundAvg(5, 8, 0, 0)` → `8.0000`（数量 0 保持）；大量小数四舍五入 HALF_UP。
  - `lineAmount(3, 1.2345)` → `3.70`；`outboundCost(3, 11.0000)` → `33.00`；`outboundCost(1, 0.3350)` → `0.34`（HALF_UP 不银行家舍入）。
- [ ] **步骤 2**：写 `StockServiceIT`（`@Transactional`）：
  - 入库：新 (wh,product) 从无到有 → qty、avg_cost、流水 direction=1、before 0、after=qty、amount、biz_date、oper 非空。
  - 二次不同价入库 → 均价按公式；出库 → 库存减、均价不变、流水 price=均价、amount=qty×均价、负数不足 → `InsufficientStockException` 且库存/流水未变（事务回滚）。
  - 流水字段完整性断言；`bizId/bizNo` 正确。
- [ ] **步骤 3**：写 `ConcurrentStockIT`（非事务，`@AfterEach` 用 JdbcTemplate 删除本用例 wh/product 的 inv_stock、inv_flow 并清 Redis）：初始入库 10 件；8 个线程各 `stockOut` 3 件（各自独立事务，`CountDownLatch` 同时开始）→ 成功 3 次、失败 5 次（异常），最终库存 1，流水出库合计 9（3 条）；再 10 线程各 stockIn 1 → 最终 11，流水条数 10。断言 `quantity >= 0` 且 `数量 = Σ流水`。
- [ ] **步骤 4**：运行确认失败；实现；测试通过。
- [ ] **步骤 5**：Commit：`feat(inventory): 库存服务（行锁、移动加权平均、流水）与并发测试`。

**完成标准：** 单元与两个 IT 全绿；并发测试无超卖。

---

## 任务 6：采购管理（后端）

**文件：**
- 创建：`module/purchase/{controller,service,mapper,entity,dto,vo}`：`PurOrderController`、`PurReturnController`、`PurOrderService`/`Impl`、`PurReturnService`/`Impl`、`PurOrder`、`PurOrderItem`、`PurReturn`、`PurReturnItem`、mapper（`PurOrderMapper` 等）、dto `PurOrderSaveRequest{PurOrderItemRequest}`、`ReturnSaveRequest`、`PaymentRequest`；同时创建 `module/finance/{service,mapper,entity}`：`FinPayment`、`FinancePaymentMapper`、`FinancePaymentService` 接口（`Long createPurchasePayment(Long orderId, PaymentRequest req)`、`Long createSalesReceipt(Long orderId, PaymentRequest req)`）与 `createPurchasePayment` 实现（收款的 `createSalesReceipt` 实现放在 T7；T8 补 `FinancePaymentController` 与查询方法）。
- 测试：`module/purchase/PurchaseOrderIT`、`PurchaseReturnIT`、`PurchaseFlowIT`（采购→库存联动）。

- [ ] **步骤 1**：写 IT 用例（按设计 §5.2/5.3/5.10、约定 §7）：
  - 创建草稿（含2明细）→ 不改变库存；金额/数量服务端重算（客户端伪造 total 被忽略）；单号格式 `CGyyyyMMdd0001`；明细空 → 400；qty≤0 → 400；日期未来 → 400；supplier 不存在 → 400。
  - 审核：库存增加、均价正确、流水 biz_type=1、状态=1、auditBy/auditTime 非空；重复审核 → 400/409（状态不允许）且库存不变；编辑已生效 → 400；删除已生效 → 400。
  - 作废：库存回冲（出库），流水新增方向 −1 的同 biz_type 记录，备注含「作废冲销」，状态=2；再次作废 → 400；作废时库存不足（先把库存卖掉一部分）→ 400「库存不足，无法作废」且状态仍为 1、库存不变。
  - 付款：部分付款 → paid_amount 增加、fin_payment 记录（type=2，单号 FK，partner=供应商）；超额付款 → 400；草稿付款 → 400；已付>0 作废 → 400；付款后清缓存（dashboard key 不存在）。
  - 删除草稿 → 逻辑删除；审核已删除 → 404。
  - 权限：SALES 创建采购单 → 403；WAREHOUSE 审核采购单 → 403；WAREHOUSE 列表 → 200。
  - `GET /orders/{id}/returnable`：返回原数量、已退数量、可退数量（草稿退货不计）。
  - 退货：创建须源单已生效（草稿源单 → 400）；仓库/供应商自动取源单（即使请求传入不同值也被忽略/覆盖）；超量退货（qty > 可退）→ 400；审核 → 库存减少（按当前均价记成本）、cost_price/cost_amount 回填、流水 biz_type=2；作废 → 按 item.cost_price 回补库存（即使期间均价变化，回补成本用记录值）、流水反向；原单存在草稿退货 → 作废原单 → 400；草稿退货删除后原单可作废；已生效退货存在 → 原单作废 400；退货单作废后原单可作废。
  - 并发退货：两个线程同时对同一原单退货（总量超原数量）→ 仅一个成功（锁原单行复核）。
- [ ] **步骤 2**：运行确认失败；步骤 3：实现；步骤 4：测试通过。
- [ ] **步骤 5**：Commit：`feat(purchase): 采购入库、采购退货、付款与库存联动`。

**完成标准：** 三个 IT 全绿。

---

## 任务 7：销售管理（后端）

**文件：**
- 创建：`module/sales/{controller,service,mapper,entity,dto,vo}`：`SalOrderController`、`SalReturnController`、`SalOrderService`/`Impl`、`SalReturnService`/`Impl`、`SalOrder`、`SalOrderItem`、`SalReturn`、`SalReturnItem`、mapper、dto/vo；实现 `FinancePaymentService.createSalesReceipt`（type=1，**决定**：`createPurchasePayment` 与 `createSalesReceipt` 的公共落库逻辑放 `FinancePaymentServiceImpl`（T6 建、T7 补收款方法））。
- 测试：`module/sales/SalesOrderIT`、`SalesReturnIT`、`SalesFlowIT`、`SalesConcurrentIT`（非事务，多线程超卖测试，`@AfterEach` 用 JdbcTemplate 清理本用例数据并清 Redis key）。

- [ ] **步骤 1**：写 IT 用例（设计 §5.4/5.5/5.10，约定 §7）：
  - 草稿不影响库存；审核：库存不足 → 400 含商品名与当前/需要数量，整单回滚（单状态仍 0，无流水）；审核成功 → cost_price=均价、cost_amount 回填、total 服务端重算、流水 biz_type=3；重复审核 → 400 不重复扣；商品多行同商品时首次扣减后均价不变，第二行 cost 仍为均价。
  - 作废：按原 cost_price 回补库存（收到付款后不可作废 → 400）；库存回补后均价重算按公式；流水反向备注「销售出库单作废冲销」。
  - 收款：部分收款 → received_amount 增、fin_payment type=1；超额 → 400；草稿收款 → 400；已收款后作废 → 400。
  - 退货：须源单已生效；超量 → 400；审核 → 库存增加、成本取原明细 cost_price、流水 biz_type=4；作废 → 反向出库（库存不足时 400 回滚）；原单有未作废退货时作废 → 400；`/returnable` 口径。
  - 权限：PURCHASER 创建销售单 → 403；SALES 审核 → 200；WAREHOUSE 审核 → 403；SALES 列表 → 200。
  - 并发超卖（`SalesConcurrentIT`，非事务）：库存 5，3 张单各 2 件并发生效 → 成功 2 张（库存 1），1 张失败（400 库存不足），流水与库存一致。
- [ ] **步骤 2**：运行失败 → 步骤 3 实现 → 步骤 4 通过。
- [ ] **步骤 5**：Commit：`feat(sales): 销售出库、销售退货、收款与成本回填`。

**完成标准：** 三个 IT 全绿。

---

## 任务 8：库存单据（调整/盘点/调拨/预警）+ 财务查询（后端）

**文件：**
- 创建：`module/inventory/{controller,service,mapper,entity,dto,vo}`：`InvAdjustController`、`InvCheckController`、`InvTransferController`、`InvStockController`、`InvFlowController`、`InvWarningController`、`AdjustService`/`Impl`、`CheckService`/`Impl`、`TransferService`/`Impl`、`WarningService`/`Impl`、`StockQueryServiceImpl`、实体 `InvAdjust/InvAdjustItem/InvCheck/InvCheckItem/InvTransfer/InvTransferItem`；`module/finance/{controller,service,mapper,entity}`：`FinancePaymentController`、`FinancePaymentService`/`Impl`、`FinPayment`、`FinancePaymentMapper`、`FinancePaymentQuery/VO`。
- 测试：`module/inventory/AdjustIT`、`CheckIT`、`TransferIT`、`WarningIT`、`module/finance/FinancePaymentIT`。

- [ ] **步骤 1**：写 IT：
  - 调整：正负明细混合；审核后库存与流水（biz_type 9/10）正确；负数库存不足 → 400 回滚；作废 → 反向（正向调整作废用当前均价出库；负向调整作废按 item.price 回补）；价格空/有值两种；明细全零 qty → 400。
  - 盘点：创建（含快照 book_qty）→ 同仓库再次创建 → 400；快照后先做一张销售单改动库存 → 审核盘点 → book_qty 按实时库存重算、diff=actual−实时、盘盈入库/盘亏出库流水、cost_price 回填；空实盘数行跳过；全部空 → 400「请至少录入一行实盘数量」；审核后不可作废/编辑；草稿删除后可以重新创建。
  - 调拨：调出=调入 → 400；审核 → 调出仓减、调入仓加、成本传递、流水 5/6；调出不足 → 400 整单回滚；作废 → 调入仓回退、调出仓回补；调入仓已被卖空 → 作废 400。
  - 预警：缺货与积压列表（min/max）、`countWarnings`；suggestQty；筛选 type/warehouse/keyword。
  - 库存查询：`GET /stocks` 分页含 productName、warehouseName、quantity、avgCost、stockValue、warn 标记；`GET /stocks/product/{id}` 各仓库存 + 最近 10 条流水；`GET /flows` 筛选 warehouseId/productId/bizType/日期。
  - 财务查询：SALES 调 `/api/finance/payments` 只看到收款记录；PURCHASER 只看到付款；ADMIN/WAREHOUSE/BOSS 看到全部；`SALES` 传 type=2 也被强制覆盖为收款；无 `finance:payment:list:*` 权限（如自定义角色）→ 403；`GET /payments/{id}` 越权类型 → 403/404（SALES 查付款记录 → 403）。
  - 权限：SALES 调用 adjustments → 403；WAREHOUSE 调用调整/盘点/调拨 → 200。
- [ ] **步骤 2**：失败 → 实现 → 通过。
- [ ] **步骤 3**：Commit：`feat(inventory): 库存调整、盘点、调拨、预警与收付款查询`。

**完成标准：** 五个 IT 全绿。

---

## 任务 9：报表与看板（后端）

**文件：**
- 创建：`module/report/{controller,service,mapper,dto,vo}`：`ReportController`、`ReportService`/`Impl`、`ReportMapper` + `resources/mapper/report/ReportMapper.xml`、DTO/VO（`ReportQuery`、`DashboardVO`、`StockSummaryVO`、`NamedAmountVO`、`ProfitRowVO`、`ReceivableVO`、`ReceivableDetailRowVO`、`BriefVO`、`DashboardTrendVO`、`DashboardTopVO`、`RecentOrderVO`）、`ReportExportService`（EasyExcel）。
- 测试：`module/report/ReportIT`（用 `JdbcTemplate` 直接插入已生效单据/退货/收款/流水构造已知数值场景，再断言报表数值；`@Transactional`）。

- [ ] **步骤 1**：写 `ReportIT` 用例（数值必须与设计 §6.6 公式逐项核对）：
  - 构造场景：客户 C1 init_receivable=100；销售单 A（日期昨天，2 商品）总 300 已收 50；销售退货 B（日期昨天，退 A 一件）金额 80；销售单 C（今天）100；采购单 D（3 天前）200 已付 20；采购退货 E（3 天前）30；作废单 F（销售额不应计入）；草稿单 G（不计入）。
  - 断言 `GET /reports/sales?beginDate=...&endDate=...` groupBy product/customer/salesperson/day 的净额、orderCount；purchase 同理。
  - profit：净销售额、成本（退货 cost_amount 扣减）、毛利、毛利率（分母 0 → null）。
  - stock-summary：期初数量/金额、本期入/出、期末 = 期初+入−出；跨区间（beginDate=昨天，endDate=今天）与全集区间；调拨出入计入；作废的成对流水抵消。
  - receivable：客户余额 = 100 + 300 − 80 − 50 + 100 = 370；供应商余额 = 200 − 30 − 20 = 150；明细行序列（期初、单据、退货负行、收款负行）与累计余额。
  - dashboard：今日销售额、本月销售净额、本月毛利、库存总值、warningCount、receivableTotal、payableTotal、trend 30 条（含今天，补 0）、topProducts ≤5、recentOrders ≤6；缓存 key 存在，审核新单后（调用报告或直接删除）重新计算。
  - brief：字段齐全、weekTrend 7 条；权限：SALES 调 dashboard → 403，BOSS 调 dashboard → 200，WAREHOUSE 调 sales → 403，PURCHASER 调 sales → 403；`/reports/export?report=sales` → xlsx 且可读回；`report=sales` 对无 `report:sales:view` 的 PURCHASER 调 export → 403（export 仅需 `report:export`，内部按报表类型是否可见？——**决定**：export 仅校验 `report:export`，按请求 report 参数出数；导出范围与报表页面权限分离由前端菜单控制。审计其记 OperLog）。
  - 默认日期：不传 beginDate/endDate → 本月 1 日至今天（用 `Clock`/arg 传入以便测试？实现用可注入 `java.time.Clock` Bean（`Clock.system(ZoneId.of("Asia/Shanghai"))`），测试可 `@MockBean`/子类覆盖或用带日期参数断言）。
- [ ] **步骤 2**：失败 → 实现 → 通过。
- [ ] **步骤 3**：Commit：`feat(report): 经营看板、进销存汇总、销售采购毛利应收应付报表与导出`。

**完成标准：** `ReportIT` 全绿。

---

## 任务 10：前端脚手架、布局、登录与权限

**文件：**
- 创建：`frontend/vite.config.js`（proxy `/api`、`/uploads` → `http://localhost:8080`；alias `@`）、`index.html`、`src/main.js`、`src/App.vue`、`src/assets/styles/*.css`、`src/api/request.js`、`src/api/auth.js`、`src/api/system.js`、`src/api/basic.js`、`src/api/purchase.js`、`src/api/sales.js`、`src/api/inventory.js`、`src/api/finance.js`、`src/api/report.js`、`src/stores/user.js`、`src/stores/app.js`、`src/router/index.js`、`src/directives/hasPerm.js`、`src/layout/{Layout.vue,components/Sidebar.vue,Navbar.vue}`、`src/views/login/index.vue`、`src/views/dashboard/index.vue`（占位到 T13 完成）、`src/views/error/{403.vue,404.vue}`、`src/views/profile/index.vue`、`src/utils/{auth.js,format.js,tree.js,validate.js}`、`src/components/PageCard.vue`、`src/components/StatusTag.vue`、`src/components/Pagination.vue`（定好接口）
- 测试：`frontend/tests/unit/{format.spec.js,tree.spec.js,user.spec.js,hasPerm.spec.js,login.spec.js}`、`vitest.config.js`、`frontend/tests/setup.js`

- [ ] **步骤 1**：配 `vite.config.js`、`vitest.config.js`（environment happy-dom、setup 文件 stub `matchMedia`/`ResizeObserver`）、`src/styles` 设计变量（主色 `#0f766e`、背景 `#f3f5f7`、侧栏深色 `#0f2a2a` 等、圆角 8px）。
- [ ] **步骤 2**：写单元测试：
  - `format.spec.js`：`fmtMoney(1234.5)='1,234.50'`、`fmtQty(3)='3.000'`、`fmtDateTime`、`fmtPercent(null)='—'`。
  - `tree.spec.js`：`buildTree(flat, idKey, parentKey)` 正确嵌套、空数组、孤儿节点不丢（作为根）。
  - `user.spec.js`（Pinia `createPinia`）：`hasPerm('a')` 在 perms 含 a 或 roles 含 ADMIN 时为 true；`setAuth` 写 localStorage；`clearAuth` 清空。
  - `hasPerm.spec.js`：指令 `mounted` 在无权限时移除元素。
  - `login.spec.js`（@vue/test-utils + mock api）：表单必填校验、提交调用 `login` 并保存 token、错误时显示消息、成功后 `router.push` 被调用。
- [ ] **步骤 3**：实现脚手架、axios 封装（约定 §12）、路由（全部页面路由 + `meta.perm/title/icon/hidden`）、路由守卫（无 token → `/login`；无权限 → `/403`；登录后按角色落地页 设计 §4.4）、user store（`login`、`fetchInfo`、`logout`、`reset`、`perms/roles/menus`）、Layout（侧边栏按后端 menus 树渲染 el-menu；折叠；面包屑；用户下拉：个人中心/退出；NProgress）、登录页（账号、密码、验证码图片点击刷新、提交 loading；提示默认开发账号）、个人中心、403/404、`StatusTag`（0 草稿/1 已生效/2 已作废 + 业务别名映射）、`Pagination`、`PageCard`、`utils/format.js/validate.js`、`directives/hasPerm.js`。
- [ ] **步骤 4**：`npm run test:run` 通过；`npm run build` 通过。
- [ ] **步骤 5**：Commit：`feat(frontend): 管理后台脚手架、登录、布局与权限路由`。

**完成标准：** 单测与构建通过；访问 `http://localhost:5173` 可看到登录页。

---

## 任务 11：前端基础资料 + 系统管理页面

**文件：**
- 创建：`src/views/basic/{category,product,customer,supplier,warehouse}/index.vue`、`src/views/system/{user,role,menu,operlog,loginlog}/index.vue`、`src/components/{ProductSelect.vue,PartnerSelect.vue,WarehouseSelect.vue}`（或统一 `RemoteSelect.vue`）
- 测试：`frontend/tests/unit/{product-page.spec.js,user-page.spec.js,menu-tree.spec.js}`

- [ ] **步骤 1**：实现 5 个基础资料页（统一风格：PageCard + 搜索栏 + 表格 + 分页 + 新增/编辑抽屉或弹窗 el-form 校验 + 删除确认 + 状态开关）：分类（树表 + 新增下级）、商品（分类筛选、图片上传、导入弹窗显示结果、导出 blob 下载、条码列）、客户（期初应收）、供应商（期初应付）、仓库（默认标记）。组件：`ProductSelect`（远程搜索 options，支持 `warehouseId` 传入显示库存? 不强制）、`PartnerSelect`（type=customer|supplier）、`WarehouseSelect`。
- [ ] **步骤 2**：实现系统管理页面：用户（角色多选、重置密码确认、启停开关、分配角色弹窗）、角色（新增/编辑、分配权限 el-tree checkbox 半选、保存菜单 ids）、菜单（树表 CRUD、类型 M/C/F、权限标识、路径、组件、图标、排序、显示开关）、操作日志（筛选、详情抽屉展示请求参数/结果、清空）、登录日志。
- [ ] **步骤 3**：写单测：`product-page.spec.js`（mock api：挂载后加载列表渲染商品名；搜索触发带关键字请求；删除需确认后调用 delete api）、`user-page.spec.js`（分页渲染、状态开关调用 api）、`menu-tree.spec.js`（树渲染与半选保存）。
- [ ] **步骤 4**：`npm run test:run`、`npm run build` 通过。
- [ ] **步骤 5**：Commit：`feat(frontend): 基础资料与系统管理页面`。

**完成标准：** 页面可用、单测通过、构建成功。

---

## 任务 12：前端采购/销售/库存/财务页面

**文件：**
- 创建：`src/components/{OrderItemTable.vue,FormSection.vue}`（单据明细行编辑公共组件：选择商品、数量、单价、金额自动计算、增删行）、
  `src/views/purchase/{order/index.vue,order/form.vue,order/detail.vue,return/index.vue,return/form.vue,return/detail.vue}`、
  `src/views/sales/{order/index.vue,order/form.vue,order/detail.vue,return/index.vue,return/form.vue,return/detail.vue}`、
  `src/views/finance/payment/index.vue`、
  `src/views/inventory/{stock/index.vue,flow/index.vue,adjust/{index.vue,form.vue,detail.vue},check/{index.vue,detail.vue},transfer/{index.vue,form.vue,detail.vue},warning/index.vue}`
- 测试：`frontend/tests/unit/{order-item-table.spec.js,order-list.spec.js,check-detail.spec.js}`

- [ ] **步骤 1**：`OrderItemTable`：props `modelValue`（行数组）、`mode`（purchase/sale/adjust/transfer）、`warehouseId`；行内 ProductSelect 搜索、qty/price 输入（el-input-number 或 el-input 带校验，精度 3/4）、行金额= qty×price 展示、合计（computed：数量合计、金额合计）；`emit('update:modelValue')`；至少一行、删除行保底 1 行。
- [ ] **步骤 2**：实现采购页：列表（状态筛选、日期、单号/供应商关键字、审核/作废/删除/付款操作按权限显示、状态标签）、表单页（供应商、仓库、日期、经办人、备注、明细表；保存草稿、保存并审核？仅保存草稿；编辑仅草稿）、详情页（单头+明细+收付款记录+操作按钮）。退货：列表、新建（先选源采购单 → 拉 `/returnable` → 填退货数量与单价）、详情（审核/作废/删除）。
- [ ] **步骤 3**：销售页同构：收款弹窗（金额、日期、方式、备注；显示未收金额最大值校验）、退货。
- [ ] **步骤 4**：库存页：库存查询（仓库筛选、关键字、合计金额、预警标记、点击行跳流水）、流水（筛选、分页）、调整单（列表/表单/详情/审核/作废）、盘点（列表、新建选仓库、详情录入实盘数（表格行内输入 actualQty、实时显示账面与差异）、审核、草稿删除）、调拨（列表/表单/详情/审核/作废）、预警（缺货/积压 tab）、收付款记录列表（类型筛选、日期、往来单位、金额、关联单号）。
- [ ] **步骤 5**：写单测：`order-item-table.spec.js`（金额/合计计算、增删行、精度）、`order-list.spec.js`（mock api：列表渲染、状态筛选、审核调用并刷新、无权限按钮不渲染）、`check-detail.spec.js`（actualQty 变化 → diff 与盘盈/盘亏标签变化、保存调用 putItems、审核调用 audit）。
- [ ] **步骤 6**：`npm run test:run`、`npm run build` 通过；Commit：`feat(frontend): 采购销售库存单据与收付款页面`。

**完成标准：** 页面可用，单测与构建通过。

---

## 任务 13：前端报表与看板页面

**文件：**
- 创建：`src/components/{LineBarChart.vue,PieChart.vue,BarChart.vue}`（ECharts 按需引入 `echarts/core` + 组件；`ResizeObserver` 自适应；`dispose`）、`src/views/report/{stock-summary,sales,purchase,profit,receivable}/index.vue`、`src/views/dashboard/index.vue`（替换占位）
- 测试：`frontend/tests/unit/{chart-option.spec.js,report-page.spec.js}`（图表 option 构造纯函数 `src/utils/chartOption.js` 可单测）

- [ ] **步骤 1**：实现 `src/utils/chartOption.js`：`toTrendOption(trend)`（销售额/采购额双轴折线柱状）、`toTopOption(top)`（横向条形）、`toDailyOption(list)`；单测断言 series 数据、xAxis 类目。
- [ ] **步骤 2**：看板页：指标卡（今日销售、今日采购、本月销售、本月采购、本月毛利、库存总值、库存预警、应收、应付）；30 日趋势图；Top5 条形图；最近单据列表（点击跳详情）；预警数点击跳预警页；加载骨架/空态。
- [ ] **步骤 3**：报表页：每页通用（日期范围选择器 默认本月、筛选、查询、导出按钮 → blob 下载）：进销存汇总（表格+合计行+分页）、销售报表（groupBy 切换 el-radio-group：商品/客户/业务员/按日；图表+表格）、采购报表（商品/供应商/按日）、毛利报表（商品/客户/按日；毛利率格式化）、应收应付（tabs；表格含余额；点击行弹抽屉显示明细行序列）。
- [ ] **步骤 4**：`report-page.spec.js`（mock api：切换 groupBy 再次请求；导出调用 download；应收明细抽屉渲染行）。
- [ ] **步骤 5**：`npm run test:run`、`npm run build` 通过；Commit：`feat(frontend): 经营看板与进销存报表页面`。

**完成标准：** 页面可用，单测与构建通过。

---

## 任务 14：微信小程序（多角色）

**文件：**
- 创建：`miniapp/app.js`、`app.json`（pages/tabBar 4 项：首页/库存/单据/我的；window 标题「轻舟进销存」；`"style":"v2"`、`"sitemapLocation"`）、`app.wxss`（设计变量：主色 #0f766e、卡片、按钮、表单、列表样式）、`project.config.json`（`appid: "touristappid"`、`projectname: "lighterp-miniapp"`、`setting.urlCheck: false`、`setting.es6: true`）、`project.private.config.json`、`sitemap.json`、`utils/{request.js,auth.js,format.js,scan.js}`、`components/{stat-card,empty,product-card,order-card,mini-chart}`、`custom-tab-bar/index.{js,json,wxml,wxss}`（或固定原生 tabBar：**决定**用原生 tabBar（4 个页面），不写 custom-tab-bar）、`pages/login/login`、`pages/home/index`、`pages/stock/index`、`pages/stock/detail`、`pages/stock/in`、`pages/stock/out`、`pages/sale/create`、`pages/check/list`、`pages/check/detail`、`pages/order/list`、`pages/order/detail`、`pages/report/brief`、`pages/mine/index`。
- 测试/验证：`frontend/tests/unit/miniapp-*.spec.js`? → 改为 `miniapp/tests/` 用 Node 原生 test 或 vitest 跑纯逻辑（`utils/format.js`、`utils/scan.js` 的 `parseScanResult`、图表数据整理）→ **决定**：`miniapp/utils/logic.js` 导出纯函数（`parseScan(code)`、`sumItems(items)`、`buildTrendData(list)`），用 vitest 放在 `frontend/tests/unit/miniapp-logic.spec.js` 引入 `../../../miniapp/utils/logic.js` 单测；页面配置 JSON 合法性用 `scripts/miniapp-verify.sh`（Node 脚本：JSON.parse 所有 json；检查 app.json pages 对应文件存在；`node --check` 所有 js 语法；wxml 简单配对检查）。

- [ ] **步骤 1**：`utils/request.js`：`request({url, method, data})` → Promise，携带 token，`code===200` resolve `data`，401 清 token `wx.reLaunch('/pages/login/login')`，其他 `wx.showToast(msg, none)` 并 reject；`utils/auth.js`：`getToken/setToken/clearToken/getUser/getPerms/hasPerm(perm)`（roles 含 ADMIN 也 true）；`utils/format.js`：金额千分位、数量 3 位、日期；`utils/scan.js`：`wx.scanCode` promisify；`utils/logic.js` 纯函数。
- [ ] **步骤 2**：登录页：`onLoad` 检查 token 有效（调 `/mini/profile`）→ 有效 `switchTab` 首页；「微信一键登录」：`wx.login()` → `code` → `POST /mini/auth/login {code, deviceId}`（deviceId 存 storage 随机生成）→ 若 `needBind` → 显示绑定表单（账号、密码）→ `POST /mini/auth/bind {bindTicket, username, password}` → 成功 `wx.setStorageSync` token/user/perms → `switchTab('/pages/home/index')`；「账号密码登录（开发模式）」→ `POST /mini/auth/dev-login`。
- [ ] **步骤 3**：首页 `home`：`onShow` 拉 `/mini/profile` 与 `/mini/home`；顶部问候（昵称 + 角色名）；角色入口网格按 perms 显示：扫码入库（`mini:stock:scan`）、扫码出库（`mini:stock:scan`）、移动开单（`mini:sale:create`）、库存盘点（`mini:check:do`）、经营简报（`mini:report:view`）、库存查询（`mini:stock:view`）、库存预警（`mini:stock:view`）、单据（`mini:order:view`）；数据卡片（今日销售、库存预警数、库存总值或角色相关）；老板额外显示 7 日销售趋势小图（mini-chart Canvas 2D）。
- [ ] **步骤 4**：库存查询 `stock/index`（搜索框、仓库 picker、列表：商品名/规格/库存/均价/预警点、扫码按钮查条码 `GET /mini/stocks/barcode/{barcode}` 定位）、`stock/detail`（各仓库存卡片 + 最近 10 条流水）。
- [ ] **步骤 5**：`stock/in`（扫码/搜索加商品 → 已选明细：数量、单价默认参考进价 → 供应商 picker、仓库 picker（默认仓）、备注 → 提交 `POST /mini/scan/in` → 成功提示单号 → 清空）；`stock/out`（同构 → 客户 picker → `POST /mini/scan/out`）；`sale/create`（客户 picker、仓库、多行明细（扫码/搜索、数量、单价默认参考售价）、备注 → `POST /mini/sale-orders`）。加商品面板：搜索输入调 `/mini/options/products?keyword=`，扫码调 `/mini/stocks/barcode/{barcode}` 或 `parseScan`。
- [ ] **步骤 6**：盘点 `check/list`（仓库 picker + 列表 + 新建按钮：`POST /mini/checks {warehouseId}` → 跳详情）、`check/detail`（明细列表：商品、账面、输入实盘数、差异；保存 `PUT /mini/checks/{id}/items`；提交审核 `POST /mini/checks/{id}/audit`；已审核只读）。
- [ ] **步骤 7**：单据 `order/list`（顶部 tabs：采购/销售/库存；状态筛选；分页加载）→ `order/detail`（单头、明细、状态标签；已生效且 `mini:order:void` → 作废按钮确认后 `POST /mini/orders/{group}/{id}/void`；作废刷新）；`report/brief`（指标卡 + 7 日柱状图 Canvas + Top3）；`mine/index`（昵称、角色、修改密码弹窗/页面 `PUT /mini/auth/password`、解绑微信确认 `POST /mini/auth/unbind`、退出 `POST /mini/auth/logout` + 清缓存 → 登录页）。
- [ ] **步骤 8**：`scripts/miniapp-verify.sh` + `frontend/tests/unit/miniapp-logic.spec.js` 通过；尝试微信开发者工具 CLI 打开项目并截图（见 T16）。
- [ ] **步骤 9**：Commit：`feat(miniapp): 多角色微信小程序（登录、扫码出入库、移动开单、盘点、简报）`。

**完成标准：** 静态校验通过；逻辑单测通过；开发者工具可打开（T16 记录结果）。

---

## 任务 15：小程序后端接口 + 权限集成测试

**文件：**
- 创建：`module/miniapp/{controller/MiniAuthController,MiniHomeController,MiniStockController,MiniOrderController,MiniCheckController,MiniReportController,MiniOptionController,MiniSaleController, MiniProfileController}`、`module/miniapp/service/{WeChatService(interface),MockWeChatService,RealWeChatService, MiniAuthService,MiniOrderFacade,MiniHomeService}`、`module/miniapp/dto/vo`
- 测试：`module/miniapp/MiniAuthIT`、`MiniApiIT`、`MiniPermissionIT`。

- [ ] **步骤 1**：写 IT：
  - dev-login（mock 开启）：错误密码 400；成功 → token + user + perms；`dev-login` 在 mock=false 时 403/404（用 `@Nested` + `@TestPropertySource` 或单独类 `MiniDevLoginDisabledIT` 验证 mock 关闭时禁用）。
  - `POST /mini/auth/login {code:"mock-code", deviceId:"dev-01"}` → 首次 needBind=true + bindTicket；`POST /mini/auth/bind {bindTicket, username:"warehouse", password:"123456"}` → token、user、perms；同 ticket 再用 → 400；已绑定用户再次 login（同 deviceId）→ 直接 token；`GET /mini/profile` 返回角色/权限/默认仓库；`POST /mini/auth/unbind` 后再 login → needBind；`PUT /mini/auth/password` 改密后旧 token 401、旧密码 dev-login 400、新密码成功。
  - `MiniPermissionIT`：用各角色 dev-login token：WAREHOUSE 调 `/mini/scan/in` 200；SALES 调 `/mini/scan/in` 403；SALES 调 `/mini/sale-orders` 200；WAREHOUSE 调 `/mini/sale-orders` 403；BOSS 调 `/mini/report/brief` 200；SALES 调 brief 403；PURCHASER 调 brief/stocks? `mini:stock:view` 有 → 200；无 token → 401；SALES 调 `/mini/orders/stock/{id}/void` → 403；WAREHOUSE 调 void 采购单 → 200 并库存回冲；作废盘点单 → 400。
  - `MiniApiIT`：`/mini/home` 字段；`/mini/stocks?keyword=`；`/mini/stocks/{productId}` 含 stocks 与 flows；`/mini/stocks/barcode/{barcode}` 不存在 404；`/mini/scan/in` 生成采购单并立即已生效、库存增、经办人=当前用户、单号 CG 开头；`/mini/scan/out` 库存不足 → 400 含商品名、无单据生成；`/mini/sale-orders` 同 `scan/out`；重复提交 2 秒内两次 → 第二次 409（RepeatSubmit）；`/mini/orders?bizGroup=sales` 分页含状态；`/mini/orders/sales/{id}` 详情；`/mini/checks` 创建/列表/详情/保存实盘/审核；`/mini/report/brief` 数值字段；`/mini/options/*` 仅返回启用项；`/mini/orders/purchase/{id}/void` 后库存回冲。
- [ ] **步骤 2**：实现 miniapp 模块：`WeChatService`（`@ConditionalOnProperty(prefix="lighterp.wechat", name="mock", havingValue="true", matchIfMissing=false)` → Mock：`code2Session(code, deviceId)` 返回 `openid = "mock_" + deviceId || code`；Real：`RestClient` 调 `https://api.weixin.qq.com/sns/jscode2session?appid=&secret=&js_code=&grant_type=authorization_code`，errcode 非 0 抛 BizException）。`MiniAuthService`：login → code2Session → openid → 查 `sys_user.openid=openid` → 有 → 签发 token（`TokenService.createToken(uid, username, "mini")`，角色权限取 `UserAuthLoader`），无 → `bindTicket=UUID` 存 `lighterp:auth:bind:{ticket}` = openid，TTL 5min，返回 needBind；bind → 取 ticket+openid → 校验账号密码（同登录校验，无验证码，但失败计数同 key 锁定）→ openid 已被其他用户绑定 → 400「该微信已绑定其他账号」→ 更新 openid → 删 ticket → 签发；dev-login（mock 才可用）；unbind：置 openid=null；password 改密。`MiniOrderFacade`：调用 `PurOrderService.createAndAuditOrder` / `SalOrderService.createAndAuditOrder`，构造 `PurOrderSaveRequest`（supplierId 默认？必填；warehouseId 默认仓库；orderDate=今天；handlerId=当前用户）。`MiniHomeService`：今日销售/今日入库笔数/预警数/库存总值/角色权限。`MiniReportController` 调 `ReportService.brief()`。`MiniCheckController` 调 `CheckService` 的查询/创建/保存/审核（注意 `CheckService.create` 内部权限不校验，由 mini controller 的 `@PreAuthorize("@ss.hasPerm('mini:check:do')")` 把关）。`MiniOrderController.void`：switch group → `PurOrderService.voidOrder` / `PurReturnService.void` / `SalOrderService.voidOrder` / `SalReturnService.void` / `AdjustService.void` / `TransferService.void`；check → 400「盘点单不支持作废」。`MiniStockController.list` 调 `StockQueryService` 分页；`options` 调 basic options（注意 PC options 的权限是 `basic:*:list`，小程序角色均有 → 可直接复用或 Mini 自己查；**决定** Mini 的 options 调 same services 的 options 方法，权限用 `mini:stock:view` 等检查）。
  - 注意：小程序角色权限（约定 §2.4）中 WAREHOUSE 有 `mini:stock:scan`，Mini 的 `/mini/options/products` 需 `mini:stock:view` 或 `mini:sale:create`（`@PreAuthorize("@ss.hasAnyPerm('mini:stock:view','mini:sale:create')")`）。
- [ ] **步骤 3**：运行 `./scripts/mvn.sh -f backend/pom.xml test -Dtest='Mini*IT'` → 通过。
- [ ] **步骤 4**：Commit：`feat(miniapp): 小程序登录绑定与多角色业务接口`。

**完成标准：** `MiniAuthIT`、`MiniApiIT`、`MiniPermissionIT`、`MiniDevLoginDisabledIT` 全绿。

---

## 任务 16：E2E（Playwright）+ 小程序验证 + 演示数据校准

**文件：**
- 创建：`frontend/e2e/playwright.config.js`（`testDir: '.'`、`use: { baseURL: 'http://localhost:5173', channel: 'chrome', headless: true, viewport: {width:1440,height:900}, screenshot: 'only-on-failure' }`、`reporter: [['list'], ['html', {outputFolder: '../.cache/tmp/playwright-report', open:'never'}]]`、`outputDir: '../.cache/tmp/test-results'`）、`frontend/e2e/fixtures.js`、`frontend/e2e/01-auth.spec.js`、`02-basic.spec.js`、`03-purchase-sales.spec.js`、`04-inventory.spec.js`、`05-report.spec.js`、`06-rbac.spec.js`、`07-mini-api.spec.js`、`frontend/e2e/screenshots.spec.js`、`scripts/e2e.sh`（重建 `lighterp_e2e` → 后台启动后端 `--spring.profiles.active=e2e` 与前端 `vite --port 5173` → 等待端口 → `npx playwright test` → 清理进程；输出截图到 `docs/demo/screenshots/`）、`scripts/miniapp-verify.sh`、`docs/reviews/miniapp-verification.md`（小程序验证记录）。
- 修改：`frontend/package.json` 脚本（`test:e2e` 指向 config）。

- [ ] **步骤 1**：写 `scripts/e2e.sh`（重启库、起服务、等待健康、执行测试、杀进程）。
- [ ] **步骤 2**：写 E2E 用例：01 登录失败/成功、验证码刷新、退出后保护路由跳登录；02 商品新增/编辑/导出/导入；03 采购入库新建→审核→库存增加→付款；销售出库新建→审核→库存减少→收款；04 库存查询/调整/盘点（创建→录实盘→审核）/调拨/预警；05 看板加载指标卡与图表；报表页查询与导出下载事件；06 角色 RBAC：SALES 登录看不到系统管理菜单、直接访问 `/system/user` → 403 页；WAREHOUSE 看到库存菜单；07 小程序接口：用 `request` API（Playwright 的 `request` 通过 5173 代理或直连 8080）做 dev-login→scan/in→stocks 验证（跨端一致）；08 `screenshots.spec.js`：以各角色/各页面截图存 `docs/demo/screenshots/{page}.png`。
- [ ] **步骤 3**：运行 `scripts/e2e.sh`，全部通过，截图产出。
- [ ] **步骤 4**：写 `scripts/miniapp-verify.sh`（JSON 校验、`node --check`、pages 文件存在校验、wxml 标签简单配对）；运行；尝试 `F:/wexinkaifa/微信web开发者工具/cli.bat open --project F:/2/erp/miniapp`（若需登录/权限失败则记录到验证文档并提供人工验收步骤清单）。
- [ ] **步骤 5**：Commit：`test(e2e): Playwright 全链路测试、截图与小程序验证脚本`。

**完成标准：** `e2e.sh` 全绿；截图目录有产物；小程序验证记录完整。

---

## 任务 17：代码审查、安全审查与修复

**文件：**
- 创建：`docs/reviews/code-review-report.md`、`docs/reviews/security-review-report.md`、`docs/reviews/test-report.md`、`scripts/verify.sh`
- 工具：Workflow（多维度并行审查 + 对抗验证），或 `/code-review`、`/security-review` 等价流程。

- [ ] **步骤 1**：提交当前状态（`git commit`），`scripts/verify.sh`：后端 `mvn test`、前端 `npm run test:run && npm run build`、`e2e.sh`、`miniapp-verify.sh` 汇总输出。
- [ ] **步骤 2**：代码审查工作流：维度（正确性/业务规则一致性、并发与事务、错误处理、可维护性/重复、前后端契约、小程序逻辑）→ 汇总去重 → 每条发现由独立验证者对抗验证（读真实代码确认）→ 输出报告（分级：严重/重要/一般/建议，文件:行，描述，修复建议，验证结论）。
- [ ] **步骤 3**：修复所有「严重/重要」项（及合理的「一般」项），每项修复后跑对应测试；补充回归测试（如适用）。
- [ ] **步骤 4**：安全审查工作流：OWASP 视角（认证/JWT/会话、授权越权、注入、XSS、CSRF/CORS、文件上传、敏感信息、依赖、日志、限流、小程序绑定、配置安全）+ 实际代码路径验证 → 报告 + 修复 + 复测（含安全测试用例：越权 403、IDOR、上传伪装、XSS 载荷、超大分页等）。
- [ ] **步骤 5**：写 `test-report.md`（命令、用例数、通过率、截图与证据）。Commit：`docs: 代码审查与安全审查报告及修复`。

**完成标准：** 两份报告完整；严重/重要问题清零或注明已知限制；回归全绿。

---

## 任务 18：演示视频、README 与收尾

**文件：**
- 创建：`docs/demo/演示脚本.md`、`docs/demo/lighterp-demo.mp4`、`docs/demo/screenshots/*`（供视频使用）、`docs/demo/video/*`（PPT/片段/音频中间产物）、`README.md`、`scripts/make-video.py`（截图/录屏切片 + 字幕 + TTS 配音 + ffmpeg 合成）。
- 工具：PyPI `imageio-ffmpeg`（ffmpeg 二进制）；Windows SAPI 中文语音（Huihui）或 `edge-tts`（备用）生成旁白；PIL（Pillow）绘制片头/片尾/字幕卡（Pillow 是否可用需检查，否则用 HTML + Playwright 截图生成幻灯片卡片——**决定**：用 Playwright 把 HTML 幻灯片渲染成 1920×1080 PNG，TTS 生成 mp3/wav，ffmpeg 按每页时长合成视频并烧录字幕）。全部中间产物在 `F:/2/erp/.cache/tmp/video`（不占 git）、最终 mp4 放 `docs/demo/`（小于 ~50MB，视频压缩 H.264 CRF 28）。
- 分镜（约 6–8 分钟）：1）片头：题目、技术栈、作者（10s）；2）项目概览与架构图（40s）；3）PC 端登录与看板（40s）；4）基础资料与商品（30s）；5）采购入库→审核→库存（50s）；6）销售出库→审核→库存→收款（50s）；7）盘点/调拨/调整/预警（40s）；8）报表与导出（40s）；9）RBAC 与权限（30s）；10）小程序多角色：登录绑定、工作台、扫码入库/出库、移动开单、盘点、经营简报（100s）；11）测试与质量证据（单元/集成/E2E/审查报告要点）（50s）；12）片尾（10s）。

- [ ] **步骤 1**：写 `docs/demo/演示脚本.md`（分镜、旁白稿、每镜截图来源）。
- [ ] **步骤 2**：安装 `imageio-ffmpeg` 到 `F:/2/erp/.tools/pylib`（或直接 wheel 解压）并确认 ffmpeg 可运行；准备 TTS 生成旁白（`System.Speech.Synthesis` 输出 wav，或 edge-tts）；用 Playwright 渲染幻灯片 PNG 与系统截图；ffmpeg 合成 MP4（1920×1080、H.264、AAC、字幕烧录或 softsub）。
- [ ] **步骤 3**：抽查视频：`ffprobe` 时长/流信息；抽取若干帧（`ffmpeg -ss -frames:v 1`）查看确认画面与字幕。
- [ ] **步骤 4**：写 `README.md`：项目简介、功能清单、架构图、技术栈、目录结构、环境要求、快速开始（数据库初始化、后端、前端、小程序、测试、E2E）、默认账号、Redis/MySQL 配置说明（环境变量）、截图、文档索引（设计/计划/审查/测试/视频）、免责与已知限制。
- [ ] **步骤 5**：最终 `scripts/verify.sh` 全绿；`git add -A && git commit`；`git log --oneline` 汇总。

**完成标准：** `lighterp-demo.mp4` 可播放、有旁白与字幕；README 完整；verify 全绿。

---

## 自检记录

- **规格覆盖**：设计 §1–§20 逐章对应 → §1–§3（全局约束、约定）、§4（T3、T14、T15）、§5（T6、T7、T8）、§6（T5、T9）、§7（T2、T3、T10、T14）、§8（T1）、§9（T3–T9、T14、T15）、§10（T10–T13）、§11（T14）、§12（T2、T3、T4、T17）、§13（T2、T17）、§14（设计成文）、§15（T5–T9、T10–T16）、§16（T18）、§17（全部）、§18（无任务）、§19（风险对策落实在 T0/T1/T16/T18）、§20（T17、T18）。无遗漏章节。
- **类型一致性**：`StockCommand/StockChangeResult/StockService`、`ReturnableItemVO`、`PaymentRequest`、`ReportQuery/ProfitRowVO/ReceivableVO/BriefVO`、`Result/PageResult/ErrorCode`、`TokenInfo`、`LoginUser` 均以约定 §1、§5、§6 为准；T15 的小程序 Controller 调用 T6/T7/T8 的 Service 接口方法名一致。
- **审查重点**：5 条均已在 T5、T3/T14/T15、T6/T7/T8、T5/T7/T9、T3/T4/T9/T17 的用例中覆盖。
- **比例**：本计划只列任务、文件、接口与测试断言要点，细节以约定与设计为准。
