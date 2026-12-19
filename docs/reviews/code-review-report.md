# LightERP 代码审查报告（任务 17）

- 审查日期：2026-12-19
- 审查范围：`feat/lighterp` 分支全部实现（后端 `backend/src/main/java`、前端 `frontend/src`、小程序 `miniapp/`）
- 审查方式说明：任务 17 允许「Workflow（多维度并行审查 + 对抗验证），或 `/code-review`、`/security-review` 等价流程」。本会话运行环境未启用子智能体工具，按 `executing-plans` 内联执行，因此采用**内联全量代码审查**：按六个维度逐个模块阅读真实代码（controller / service / mapper / 前端页面与接口 / 小程序逻辑），每条候选发现都回读源码确认（含行号与调用链）后才写入报告；修复项一律先写失败测试（RED）再改代码（GREEN），并在账本记 Ruling。局限：作者自审弱于全新上下文的独立审查者，已在最终说明中向用户明示。
- 审查维度：正确性/业务规则一致性、并发与事务、错误处理、可维护性/重复、前后端契约、小程序逻辑
- 分级标准：
  - **严重**：数据错乱、资金/库存错误、可被利用的安全漏洞
  - **重要**：功能不正确或一致性明显受损、明显违反项目规范且影响面广
  - **一般**：边界处理缺失、返回值语义不精确、可维护性问题
  - **建议**：优化项、可选改进

## 结论摘要

| 级别 | 发现数 | 已修复 | 残留 |
| --- | --- | --- | --- |
| 严重 | 0 | 0 | 0 |
| 重要 | 3 | 3 | 0 |
| 一般 | 4 | 3 | 1（记为已知限制） |
| 建议 | 5 | 0 | 5（仅记录，不纳入修复轮） |

- 严重 / 重要问题清零。
- 修复后全量回归：后端 188 / 188（37 个测试类）、前端单测 83 / 83（14 个文件）+ 构建通过、Playwright E2E 44 / 44、小程序静态校验 PASS，`bash scripts/verify.sh` 输出 `VERIFY ALL PASS`。

---

## 一、重要（已修复）

### C-01 重要 · 正确性 / 缓存一致性：销售与库存单据审核、作废后未清除看板与简报缓存

- **位置**：
  - `backend/src/main/java/com/lighterp/module/sales/service/impl/SalOrderServiceImpl.java`（`auditInternal` / `voidOrder`）
  - `backend/src/main/java/com/lighterp/module/sales/service/impl/SalReturnServiceImpl.java`（`audit` / `voidOrder`）
  - `backend/src/main/java/com/lighterp/module/inventory/service/AdjustService.java`（`audit` / `voidOrder`）
  - `backend/src/main/java/com/lighterp/module/inventory/service/CheckService.java`（`audit`）
  - `backend/src/main/java/com/lighterp/module/inventory/service/TransferService.java`（`audit` / `voidOrder`）
- **描述**：`ReportServiceImpl` 对经营看板（`lighterp:cache:dashboard`）与小程序简报（`lighterp:cache:brief`）做 60 秒缓存，缓存内容包含今日销售、本月毛利、库存总值、库存预警数量、应收应付合计。采购入库、采购退货与收付款在写操作后已调用 `evictReportCache()`，但销售出库、销售退货、库存调整、盘点、调拨的审核与作废**没有**清缓存。后果：销售单审核出库后，看板「今日销售额 / 本月毛利 / 库存总值」最长 60 秒仍是旧值；盘点/调整改变库存后，看板库存总值与预警数量、小程序经营简报同样延迟刷新。属于「读-改-写 + 缓存旁路」型的一致性缺口，用户会看到入库审核后立即刷新库存、但销售审核后不刷新的不一致行为。
- **修复建议（已实施）**：五个服务注入 `RedisService`，在审核/作废事务内完成状态更新后调用 `redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief())`，与采购/收付款现有写法一致（`deleteQuietly` 在 Redis 异常时不阻断业务）。
- **验证结论**：
  - 先写回归测试：`SalesOrderIT#auditAndVoidEvictReportCache`、`SalesReturnIT#auditAndVoidEvictReportCache`、`AdjustIT#auditAndVoidEvictReportCache`、`CheckIT#auditEvictsReportCache`、`TransferIT#auditAndVoidEvictReportCache`。RED 运行（`mvn test -Dtest='AuthIT,SalesOrderIT,SalesReturnIT,AdjustIT,CheckIT,TransferIT'`）6 项失败（5 个缓存断言 + 1 个 IP 伪造断言）；修复后同一命令 exit=0。
  - 全量回归：后端 188 项全部通过。

### C-02 重要 · 业务规则一致性 / 越权：报表导出仅校验 `report:export`，可越权导出其他角色不可见的报表

- **位置**：`backend/src/main/java/com/lighterp/module/report/controller/ReportController.java`（`export`，修复后 `requireReportViewPerm` 位于第 129 行）
- **描述**：`GET /api/reports/export` 只校验 `report:export`，并按 `report` 参数路由到销售 / 采购 / 毛利 / 进销存汇总 / 应收应付五类数据。种子权限中采购员（PURCHASER）拥有 `report:export` 但**没有** `report:sales:view` / `report:profit:view` / `report:receivable:view`。原实现下采购员可直接请求 `GET /api/reports/export?report=sales` 拿到完整销售报表（与页面权限矩阵 `report:sales:view` 冲突），属于「接口级权限小于页面权限」的越权读取。该行为源自任务 9 的 Ruling「导出仅校验 report:export」，但按安全审查的口径重新定级：导出的是与页面相同的数据集，绕过查看权限应视为越权。
- **修复建议（已实施）**：导出前按 `report` 映射对应查看权限（`sales→report:sales:view`、`purchase→report:purchase:view`、`profit→report:profit:view`、`stock-summary→report:stock:view`、`receivable→report:receivable:view`），无权限抛 `BizException(FORBIDDEN)` → HTTP 403；未知 `report` 仍交由导出服务抛 400，不改变错误语义。
- **验证结论**：
  - 修改 `ReportIT#exportReportsXlsxAndPermissions`：PURCHASER 导出 sales / profit → 403，导出 purchase / stock-summary → 200；无 `report:export` 的自定义角色 → 403（保持原断言）；管理员五类导出与 Excel 内容读回断言不变。RED（PURCHASER sales 实测 200）→ 修复后 GREEN。
  - 全量回归通过；E2E `05-report.spec.js` 用 boss 账号导出五类报表，全部成功（boss 拥有全部 `report:*:view`）。

### C-03 重要 · 错误处理 / 安全（限流绕过与日志投毒）：三处 `clientIp` 无条件信任 `X-Forwarded-For` 首段

- **位置**：
  - `backend/src/main/java/com/lighterp/module/system/service/AuthService.java`（原第 223 行 `clientIp`，修复后第 226 行委托 `ClientIpResolver`）
  - `backend/src/main/java/com/lighterp/module/miniapp/service/MiniAuthService.java`（原第 308 行，修复后在字段第 51 行 / 第 311 行）
  - `backend/src/main/java/com/lighterp/security/OperLogAspect.java`（原第 128 行，修复后第 132 行）
  - 新增：`backend/src/main/java/com/lighterp/common/ClientIpResolver.java`、`SecurityProperties#trustForwardedHeaders`
- **描述**：三处 `clientIp` 都直接取 `X-Forwarded-For` 逗号前第一段作为客户端 IP，且应用未部署在会覆盖该头的可信反向代理之后（也无 `server.forward-headers-strategy`）；请求方可任意伪造该头。影响：① 每次伪造不同的 XFF 即得到新的限流 key（`lighterp:ratelimit:login:{ip}`，20 次/分钟），可绕过登录与小程序登录的 IP 限流进行暴力尝试（失败 5 次锁定账号仍有效，但锁定按用户名，攻击者可撞库多账号）；② `sys_login_log.ip` / `sys_oper_log.oper_ip` 可被污染，审计溯源失真。三处逻辑重复也是可维护性问题。
- **修复建议（已实施）**：抽取公共 `ClientIpResolver`，**默认只取 `request.getRemoteAddr()`**；只有显式配置 `lighterp.security.trust-forwarded-headers=true`（部署在可信反代后时）才读取 XFF 首段并截断到 64 字符。三处统一改为调用该解析器，消除重复实现。配置项默认 `false`，不改变现有部署行为。
- **验证结论**：
  - 新增 `AuthIT#forgedForwardedHeaderCannotBypassRateLimitNorPolluteLoginLog`：连续 20 次携带不同伪造 XFF 的登录请求不触发 429，第 21 次（再换伪造值）仍 429；带伪造 XFF 登录时写入 `sys_login_log.ip` 为真实 `127.0.0.1`；带伪造 XFF 调用带 `@OperLog` 的分类新增接口，`sys_oper_log.oper_ip` 为 `127.0.0.1`。RED（伪造值各自计数，第 21 次返回 400 而不是 429）→ 修复后 GREEN。
  - 既有 `AuthIT#loginRateLimitedAfter20Requests`（无 XFF）保持通过；`MiniAuthIT` / `MiniApiIT` / `MiniPermissionIT` 全部通过。

---

## 二、一般

### C-04 一般 · 可维护性 / 规范一致性：7 个 Mapper 的 `selectForUpdate` 使用 `SELECT *`（已修复）

- **位置**：
  - `backend/src/main/java/com/lighterp/module/inventory/mapper/InvAdjustMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/inventory/mapper/InvCheckMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/inventory/mapper/InvTransferMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/purchase/mapper/PurOrderMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/purchase/mapper/PurReturnMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/sales/mapper/SalOrderMapper.java`（第 12 行）
  - `backend/src/main/java/com/lighterp/module/sales/mapper/SalReturnMapper.java`（第 12 行）
- **描述**：CLAUDE.md 明确「禁止 select *」；`InvStockMapper.selectForUpdate` 已按规范列出列名，而 7 个单据行锁查询仍为 `SELECT * FROM {table} WHERE id = #{id} AND deleted = 0 FOR UPDATE`。表结构新增列时会把无关字段拉入内存，也与项目约定不一致（`code-review` 中以规范一致性纳入修复）。注：其余查询均由 MyBatis-Plus `selectById/selectPage` 生成显式列，XML mapper 中经 grep 无 `SELECT *`、无 `${}`。
- **修复建议（已实施）**：按 `sql/01_schema.sql` 的实际列清单改写为显式列（脚本从 schema 解析列名生成，避免漏列）。
- **验证结论**：全量后端 188 项（含并发/回滚/锁相关 `ConcurrentStockIT`、`PurchaseConcurrentReturnIT`、`SalesConcurrentIT`、`SalesRollbackIT`、`PurchaseFlowIT`、`SalesFlowIT`）全部通过。

### C-05 一般 · 错误处理：上传超容器上限与唯一键冲突落入 500「系统异常」（已修复）

- **位置**：`backend/src/main/java/com/lighterp/common/GlobalExceptionHandler.java`（修复后 `handleUpload` 第 68 行、`handleDuplicate` 第 73 行）
- **描述**：`spring.servlet.multipart.max-file-size: 5MB`，而 `UploadProperties.maxSize` 默认 2MB：3–5MB 的图片会被 Spring 容器在进入 `FileStorageService.store` 之前抛出 `MaxUploadSizeExceededException`（未加处理器时被兜底为 500「系统异常」）。另外，并发下两个请求同时通过「编码已存在」预检查后由唯一键拦下时抛出 `DuplicateKeyException`，同样落入 500；而业务上应返回 4xx 明确提示（且不得把约束名/键值回显给客户端）。
- **修复建议（已实施）**：`MaxUploadSizeExceededException → 400「文件大小超过上限」`；`DuplicateKeyException → 409「数据已存在或与现有记录冲突」`（详情仅写服务端日志）。
- **验证结论**：新增 `GlobalExceptionHandlerTest`（2 个单元测试）先 RED 后 GREEN；全量回归通过。

### C-06 一般 · 配置安全 / 可维护性：prod 配置继承开发默认 JWT 密钥、DB/Redis 密码允许空默认值（已修复）

- **位置**：`backend/src/main/resources/application-prod.yml`（`lighterp.jwt.secret`、`spring.datasource.password`、`spring.data.redis.password`）
- **描述**：`application.yml` 中 `lighterp.jwt.secret: ${LIGHTERP_JWT_SECRET:lighterp-dev-secret-key-please-change-in-production-2026}`；`application-prod.yml` 未覆盖该属性，部署 prod 时若忘记注入环境变量，会静默使用源码中的公开开发密钥，任何人可伪造任意用户 JWT（Redis 登录态校验要求 jti 存在，降低了直接利用难度，但一旦 jti 泄露或校验退化即失守）。同时 prod 的 `LIGHTERP_DB_PASSWORD` / `LIGHTERP_REDIS_PASSWORD` 使用 `:}` 空默认值，缺省时以空密码尝试连接。
- **修复建议（已实施）**：prod 中三项均改为无默认值的占位符（`${LIGHTERP_JWT_SECRET}`、`${LIGHTERP_DB_PASSWORD}`、`${LIGHTERP_REDIS_PASSWORD}`）：未注入环境变量时 Spring 启动失败（fail-fast），不会静默降级到开发密钥/空密码。`dev` / `test` / `e2e` profile 不受影响。
- **验证结论**：新增 `ProdConfigSecurityTest`（读取 classpath `application-prod.yml` 断言三项无默认占位符、`wechat.mock=false`、swagger 关闭），RED → GREEN。dev/test/e2e 配置未改动，全量回归与 E2E 已通过。

### C-07 一般 · 并发 / 事务：小程序扫码入库与移动开单走 `createAndAuditOrder`，事务内审核（残留，记为已知限制）

- **位置**：`backend/src/main/java/com/lighterp/module/purchase/service/impl/PurOrderServiceImpl.java`（`createAndAuditOrder`，第 251–270 行）、`backend/src/main/java/com/lighterp/module/sales/service/impl/SalOrderServiceImpl.java`（`createAndAuditOrder`，第 275–296 行）
- **描述**：小程序「扫码入库 / 扫码出库 / 移动开单」在同一事务内建档并立即审核，草稿态不可见；若审核时库存不足（销售）会整单回滚，行为正确（`MiniApiIT` 已断言无残留单据/流水且库存不变）。审查未发现一致性缺陷，仅记录：客户端 `@RepeatSubmit(interval=2000)` 与单号生成（`SeqService` Redis 自增 + DB 唯一键兜底）共同防重；高并发下同一商品的行锁顺序已按 `productId` 升序统一。
- **结论**：审查通过，无需修改。列为「已知限制」的原因：事务内「建单+审核」不产生可被后台再次审核的中间状态，属于产品设计选择（小程序即时过账），非缺陷。

---

## 三、建议（仅记录，不纳入本轮修复）

| 编号 | 位置 | 建议 | 为什么暂不修 |
| --- | --- | --- | --- |
| S-01 | `SystemRoleController#assignMenus`（第 87 行）缺 `@Valid` | 可考虑给 `IdListRequest` 单独定义允许空列表的请求体 | 现状是**有意**不加 `@Valid`：前端角色分配弹窗 `el-tree` 清空勾选后提交 `[]`，用于撤销该角色全部权限（`SystemRoleIT#roleAssignMenusChangesPermissionsOfUserOnNextLogin` 依赖该行为）；加上 `@NotEmpty` 会破坏「清空权限」功能 |
| S-02 | `MiniAuthController` 的 `logout` / `unbind` 无方法级 `@PreAuthorize` | 可补 `@PreAuthorize("isAuthenticated()")` 显式表达 | `SecurityConfig` 的 `anyRequest().authenticated()` 已兜底，未登录访问返回 401（`MiniAuthIT#logoutRevokesTokenAndProtectedApisRequireAuth` 覆盖）；不构成安全缺口 |
| S-03 | 报表导出无行数上限（`ReportExportService`） | 大数据量时可加分页/上限保护 | 内网轻量级系统，单表规模有限；进销存汇总导出全量为产品要求（不分页） |
| S-04 | 操作日志/登录日志同步写入主库（`OperLogAspect`、`AuthService#writeLoginLog`） | 日志量增长后可改异步或独立数据源 | 单机轻量部署，写入失败已捕获且不影响主流程 |
| S-05 | 依赖漏洞扫描未自动化（无 OWASP dependency-check / `npm audit` 流水线） | 可把 `npm audit --omit=dev` 与 `mvn org.owasp:dependency-check-maven:check` 加入 CI | 任务范围不含 CI 搭建；已在安全报告「依赖」一节记录版本清单与已知限制 |

---

## 四、分维度审查通过项（抽样与核对记录）

| 维度 | 核对内容 | 结论 |
| --- | --- | --- |
| 正确性 / 业务规则 | 入库出库成本：移动加权平均（`StockCalculator` 纯函数 + `StockServiceIT`、`ConcurrentStockIT`）；销售退货按原销售明细 `cost_price` 入库；调整单「正数自动价/指定价」与作废按当前均价出库（`AdjustIT`）；盘点审核按实时库存重算 `book_qty` 与差异（`CheckIT`）；采购/销售退货超量校验前移到创建/修改并在审核时锁原单复核（`PurchaseReturnIT`、`SalesReturnIT`） | 通过 |
| 并发与事务 | `stockIn/stockOut` 使用 `@Transactional(propagation = MANDATORY)` 强制事务；`lockOrInit` + `selectForUpdate` 行锁；单据审核加行锁并按 `productId` 升序处理（避免死锁）；作废校验已收付款/未作废退货；库存不足整单回滚（`SalesRollbackIT` 非事务测试验证真实提交/回滚） | 通过 |
| 错误处理 | `GlobalExceptionHandler` 统一 HTTP 状态码 = `Result.code`，不泄露堆栈与 SQL；`BizException` 携带业务错误码；`@Valid` 校验消息中文化；未知路径 404（`NoResourceFoundException`） | 通过（已补上传超限/唯一键冲突） |
| 可维护性 / 重复 | 分层 controller / service / mapper / entity / dto / vo / utils 清晰；`PageUtil`、`StrUtils`、`JsonUtils`、`RedisService`、`SeqService`、`StockCalculator` 复用；前端 `PageCard`/`Pagination`/`StatusTag`/`ProductSelect`/`PartnerSelect`/`WarehouseSelect` 组件复用 | 基本通过（已抽取 `ClientIpResolver` 消除三处重复；mapper 去 `SELECT *`） |
| 前后端契约 | 后端返回 `Result{code,msg,data,timestamp}`、`PageResult{list,total,pageNum,pageSize}`；前端 `request.js` 统一解包；E2E 44 条用例对页面字段、按钮、导出文件名、状态文案做了端到端断言 | 通过 |
| 小程序逻辑 | `miniapp/utils/logic.js` 纯函数（`parseScan`、`lineAmount`、`sumItems`、`calcDiff`、`buildHomeEntries`、`buildTrendData`、`buildOrderQuery`、`buildItemsPayload`）由 `frontend/tests/unit/miniapp-logic.spec.js` 覆盖；`request.js` 401 统一清态跳登录页且有 `redirecting` 去重；`auth.js` 本地缓存读写自洽；静态校验（JSON/语法/页面/组件/路由）PASS | 通过 |
| 小程序接口与 PC 一致性 | `MiniOrderFacade` 复用 PC 的 `PurOrderService`/`SalOrderService` 等，成本与库存逻辑同一套代码；小程序专属端点权限点独立（`mini:*`）且由控制器类/方法级 `@PreAuthorize` 把关（`MiniPermissionIT` 断言 200/403/401） | 通过 |

---

## 五、回归验证记录

| 命令 | 结果 |
| --- | --- |
| `bash scripts/mvn.sh -f backend/pom.xml -q test -Dtest='AuthIT,SalesOrderIT,SalesReturnIT,AdjustIT,CheckIT,TransferIT'` | 修复前：48 项中 6 失败（RED）；修复后：exit=0 |
| `bash scripts/mvn.sh -f backend/pom.xml -q test -Dtest='ReportIT'` | 修改断言后 RED → `requireReportViewPerm` 后 GREEN |
| `bash scripts/mvn.sh -f backend/pom.xml -q test -Dtest='*Test,*IT'` | 188 / 188 通过，0 失败 0 错误 0 跳过 |
| `bash scripts/verify.sh` | backend-tests / frontend / e2e / miniapp 四项 PASS，输出 `VERIFY ALL PASS` |

详见 `docs/reviews/test-report.md` 与 `docs/reviews/security-review-report.md`。
