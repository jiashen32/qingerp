# LightERP 安全审查报告（任务 17）

- 审查日期：2026-12-19
- 审查范围：`feat/lighterp` 分支后端接口与安全组件（`backend/src/main/java/com/lighterp/security`、`common`、各模块 controller/service）、前端（`frontend/src`）、小程序（`miniapp/`）、三份 profile 配置（`application*.yml`）
- 审查方式：OWASP Top 10 视角逐项核对，每条结论均以下列方式验证——**阅读真实代码路径 + 指向对应测试/新增安全用例**。环境未启用子智能体工具，按 `executing-plans` 内联执行；修复项全部先写失败测试（RED）再改代码（GREEN）。
- 分级：严重 / 重要 / 一般 / 建议（同代码审查报告）

## 结论摘要

| 级别 | 发现数 | 已修复 | 残留/已知限制 |
| --- | --- | --- | --- |
| 严重 | 0 | 0 | 0 |
| 重要 | 3 | 3 | 0 |
| 一般 | 1 | 1 | 0 |
| 已知限制（记录） | 4 | — | 见第七节 |

安全修复项（与代码审查报告交叉引用）：
- **S-01 重要**：`X-Forwarded-For` 无条件信任 → 登录 IP 限流可绕过 + 登录/操作日志 IP 可伪造（同 C-03，已修复）
- **S-02 重要**：报表导出仅校验 `report:export` → 采购员可越权导出销售/毛利报表（同 C-02，已修复）
- **S-03 重要**：prod profile 继承开发默认 JWT 密钥、DB/Redis 密码允许空默认（同 C-06，已修复）
- **S-04 一般**：上传超容器上限 / 唯一键冲突返回 500（同 C-05，已修复）

复测结论：新增 `SecurityHardeningIT`（5 项）、`ProdConfigSecurityTest`（1 项）、`GlobalExceptionHandlerTest`（2 项）、`AuthIT` 新增 1 项；后端全量 188 / 188 通过，E2E 44 / 44 通过，`scripts/verify.sh` → `VERIFY ALL PASS`。

---

## 一、认证 / JWT / 会话

| 检查点 | 代码位置与结论 | 验证 |
| --- | --- | --- |
| JWT 强度与算法 | `JwtTokenProvider`（`backend/src/main/java/com/lighterp/security/JwtTokenProvider.java`）：构造时校验 `secret` UTF-8 长度 ≥ 32 字节，否则启动失败；`Jwts.builder().signWith(key, Jwts.SIG.HS256)` 固定 HS256；解析使用 `verifyWith(key)` 强校验签名 | `JwtTokenProviderTest`（5 项：往返、篡改、过期、短密钥拒绝、非法串拒绝） |
| 登录态可撤销 | `TokenService.createToken` 把 `jti` 写入 Redis（`lighterp:auth:token:{jti}`，TTL=`refresh-minutes` 30 分钟滑动续期）并维护 `lighterp:auth:tokens:{userId}` 集合；`JwtAuthenticationFilter` 每次请求校验 `validateAndRenew(jti)`，用户被停用时 `revoke(jti)`；改密/重置密码/禁用/删除调用 `revokeAllOfUser` 批量撤销 | `AuthIT#logoutRevokesToken`、`#tamperedTokenRejected`、`#updatePasswordOldWrongThenSuccessRevokesTokens`；`SystemUserIT#disableUserRevokesTokenAndBlocksLogin`；`MiniAuthIT#passwordChangeRevokesTokensAndSwitchesPassword` |
| 登出 / 失效 | 无状态 JWT + Redis jti，登出删除 jti 即失效 | 同上 |
| 账号锁定 | 连续失败 5 次锁定 10 分钟（`CacheKeys.loginFail(username)` + `SecurityProperties`），PC 与小程序共用同一失败计数 key | `AuthIT#fiveFailuresLockAccountEvenWithCorrectPassword`、`MiniAuthIT` |
| 密码存储 | `BCryptPasswordEncoder`（`SecurityConfig`），`SystemUserService`/`AuthService`/`MiniAuthService` 全部 `passwordEncoder.encode/matches` | 全量集成测试登录流程 |
| 图形验证码 | `AuthService.captcha` 生成 4 位 LineCaptcha，答案小写存 Redis（120s），`verifyCaptcha` 无论对错都删除（一次性） | `AuthIT#captchaIsOneTimeAndWrongCodeRejected`、`AuthIT#captchaReturnsUuidAndPngBase64`；E2E `01-auth.spec.js` 验证码错误提示并刷新、点击刷新 |
| 登录错误信息不枚举账号 | 用户不存在与密码错误返回同一文案「用户名或密码错误」 | `AuthIT#wrongPasswordAndUnknownUserReturnSameMessage` |
| 改密校验 | 校验原密码、新旧不同、长度 6–20，改密后撤销该用户所有 token | `AuthIT#updatePasswordOldWrongThenSuccessRevokesTokens` |
| 响应不泄露敏感字段 | `UserVO` 不含 `password/passwordHash`；`SysUser` 实体仅内部使用；`AuthIT#infoRequiresTokenAndReturnsUserPermsMenus` 断言 `user.password` 不存在 | `AuthIT`、`SystemUserIT` |
| 会话无状态 | `SessionCreationPolicy.STATELESS`，禁用 formLogin/httpBasic/logout 默认项 | `SecurityConfig` 第 53–58 行 |

**发现（已修复）**：见 S-03（prod 缺省继承开发密钥）。修复后 `application-prod.yml` 中 `lighterp.jwt.secret: ${LIGHTERP_JWT_SECRET}` 无默认值，缺失即启动失败。

---

## 二、授权与越权（含 IDOR）

| 检查点 | 代码位置与结论 | 验证 |
| --- | --- | --- |
| 默认拒绝 | `SecurityConfig`：仅 `WHITE_LIST`（`/api/auth/captcha`、`/api/auth/login`、`/api/mini/auth/login|bind|dev-login`、`/uploads/**`、swagger、`/error`）放行，其余 `anyRequest().authenticated()`；未认证由 `RestAuthenticationEntryPoint` 统一 401 | `SecurityHardeningIT#adminEndpointsRejectNonAdminAndAnonymous`（5 个管理端接口：SALES→403，无 token→401）；E2E `06-rbac.spec.js`（未认证接口 401） |
| 接口级权限码 | 全部业务 Controller 方法标注 `@PreAuthorize("@ss.hasPerm('...')")` 或类级 `@PreAuthorize`（`MiniCheckController`、`MiniOptionController`）；`PermissionService.hasPerm` 中 ADMIN 角色通配，否则按用户 `perms` 集合判断。核对脚本遍历 32 个 Controller 的无 `@PreAuthorize` 方法，仅剩白名单登录类与 `@PreAuthorize("isAuthenticated()")` 的补充信息/首页类接口（已确认） | E2E `06-rbac.spec.js` 6 项：SALES/WAREHOUSE/PURCHASER/BOSS 菜单可见性与直接访问 `/system/*` 落到 403 页；接口级 `/api/system/users` 403、`/api/purchase/orders` 403、`/api/sales/orders` 200、warehouse POST 采购单 403。后端 `ReportIT`、`FinancePaymentIT#withoutPermissionIsForbidden`、`AdjustIT#permissions`、`CheckIT#permissions`、`TransferIT#permissions`、`MiniPermissionIT#rolePermissionsForScanSaleAndVoid`、`SystemUserIT#protectionsForAdminAndSelf` |
| IDOR（按 ID 直接访问无功能权限的资源） | 所有单据详情/审核/作废/导出均先过权限码；`FinancePaymentServiceImpl#detail` 额外按角色做**数据范围**强制过滤（SALES 只见收款、PURCHASER 只见付款，越权类型抛 403），列表 `page` 同样服务端强制覆盖 `type`，忽略前端传参 | `SecurityHardeningIT#idorDirectIdAccessWithoutFunctionalPermissionIsForbidden`：purchaser 访问真实销售单 ID → 403，访问不存在 ID → 403（不暴露存在性）；`FinancePaymentIT#roleBasedDataScopeIsEnforcedServerSide`（SALES 传 `type=2` 被强制覆盖；详情越权 403） |
| 管理端保护规则 | `SystemUserService`：内置 admin 不可删/不可停用/不可改角色、不能删除或停用当前登录用户；`SystemRoleService`：ADMIN 角色不可删且权限不可修改、有用户引用的角色不可删；`SystemMenuService`：有子菜单或被角色引用的菜单不可删 | `SystemUserIT#protectionsForAdminAndSelf`、`#selfDeleteGuard`；`SystemRoleIT#roleDeleteGuards`、`#menuTreeCrudAndGuards` |
| 小程序权限点 | `mini:stock:view` / `mini:stock:scan` / `mini:sale:create` / `mini:check:do` / `mini:order:view` / `mini:order:void` / `mini:report:view`，接口层把关（service 内不做权限校验，统一在控制器）；`scan/in|out` 需 `mini:stock:scan`，`sale-orders` 需 `mini:sale:create`，`checks/**` 需 `mini:check:do`，`report/brief` 需 `mini:report:view` | `MiniPermissionIT`（5 角色 × 多接口 200/403/401，盘点单作废 400）；E2E `07-mini-api.spec.js` 权限隔离用例 |
| 角色/菜单变更生效时机 | 权限在 `JwtAuthenticationFilter` 每次请求从 DB 重新加载（`UserAuthLoaderImpl.loadLoginUser`），角色菜单修改后**下一次请求即生效**，无需等 token 过期 | `SystemRoleIT#roleAssignMenusChangesPermissionsOfUserOnNextLogin` |

**发现（已修复）**：见 S-02（报表导出越权）。修复后 `ReportController#export` 先校验 `report:*:view` 再导出，未知类型仍 400。

---

## 三、注入（SQL / 命令 / 模板）

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| SQL 注入 | 全部业务查询使用 MyBatis-Plus `LambdaQueryWrapper` 参数绑定或 `@Param` 占位符；模糊查询统一 `StrUtils.like(keyword)`（转义 `\ % _` 并包 `%`）后以 `apply("col LIKE {0}", kw)` 绑定（17 处全部核对）；XML mapper 中无 `${}`（grep 空结果）；`.last("LIMIT 1")`/`"LIMIT 50"` 仅常量，`StockQueryService.recentFlows` 的 `LIMIT` 为 `Math.max(1, Math.min(limit, 50))` 限幅；排序全部固定 lambda `orderByAsc/Desc`，无可控排序字段 | `StrUtilsTest`（转义断言）；`SecurityHardeningIT#sqlInjectionCharactersInKeywordAreTreatedAsLiterals`（`' OR 1=1 -- ` 作为字面量返回 0 行）；`BasicCrudIT`/`FinancePaymentIT` 关键字筛选 |
| 命令注入 | 无 `Runtime.exec`、`ProcessBuilder`、脚本拼接（grep 无结果） | 代码检索 |
| 模板注入 | 后端不渲染模板；EasyExcel 仅写单元格；`MiniOrderMapper.xml` 静态 SQL | 代码检索 |
| 动态表/字段名 | 无用户可控表名/列名拼接（`MiniOrderFacade.normalizeGroup` 为固定 switch 白名单） | 代码检索 + `MiniApiIT` 分组断言 |
| 路径穿越 | `FileStorageService.store` 使用 UUID 随机文件名 + `resolve(day).normalize()` + `target.startsWith(dir)` 校验；原始文件名仅用于取扩展名 | `FileUploadIT#pathTraversalFilenameIsNormalizedIntoDateDir` |

---

## 四、XSS

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 前端渲染 | 全项目无 `v-html`、无 `innerHTML`、无 `eval`/`new Function`（grep 空结果）；Vue 模板 `{{ }}` 与 `:prop` 属性绑定默认文本转义；表格列使用 Element Plus 文本渲染（`show-overflow-tooltip` 亦按文本） | 代码检索；`SecurityHardeningIT#storedXssPayloadIsStoredAsPlainTextAndReturnedAsJson` |
| 存储型 XSS 行为 | 名称/规格写入 `<script>alert('xss')</script><img src=x onerror=alert(1)>` 原样存储（未做 HTML 清洗，属设计选择：数据层保持原文，展示层转义）；接口以 `application/json` 返回（Spring 默认 `Content-Type` 不因内容变 HTML），浏览器不会将其作为页面执行 | 同上用例断言 `Content-Type` 含 `application/json` 且原文返回 |
| 响应头防护 | `SecurityConfig`：`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy: no-referrer`（HSTS 关闭因内网 HTTP 部署） | `SecurityConfig` 第 59–64 行 |
| 操作日志回显 | 操作日志详情抽屉按文本展示 `oper_param`/`json_result`（无 `v-html`） | 前端 `views/system/operlog/index.vue` 核对 |
| 上传文件 | 仅图片（扩展名 + Content-Type + 魔数三重校验），随机 UUID 文件名；`/uploads/**` 以静态资源下发，附 `nosniff` | `FileUploadIT`（6 项：合法 PNG、伪造 PNG 魔数拒绝、exe 与错误 Content-Type 拒绝、>2MB 拒绝、路径穿越、无权限 403） |

---

## 五、CSRF / CORS / 会话固定

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| CSRF | 无 Cookie 会话（`STATELESS`），认证凭据在 `Authorization: Bearer` 头中，浏览器跨站表单/图片请求不会自动携带该头；`csrf.disable()` 对纯 Token API 为可接受配置 | `SecurityConfig`；E2E 全程以 `Authorization` 头调用 |
| CORS | `allowedOrigins` 为显式白名单（默认 `http://localhost:5173,http://127.0.0.1:5173`，可通过 `LIGHTERP_CORS_ORIGINS` 覆盖），未使用 `*`；`allowCredentials(false)`；允许方法固定 5 种，允许头仅 `Authorization, Content-Type`，暴露 `Content-Disposition` | `SecurityConfig#corsConfigurationSource`（第 77–90 行） |
| 登录固定/会话固定 | 登录成功后签发全新随机 `jti`（UUID），不复用旧 token；每次登录独立写入 Redis | `TokenService.createToken`；`AuthIT` |

---

## 六、文件上传

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 扩展名白名单 | `jpg/jpeg/png/gif/webp` | `FileUploadIT#exeAndWrongContentTypeRejected` |
| Content-Type 白名单 | 仅 `image/jpeg|jpg|png|gif|webp` | 同上 |
| 魔数校验 | PNG/JPG/GIF/WEBP 文件头逐字节比对（WEBP 还校验 `WEBP` 标记） | `FileUploadIT#fakePngRejectedByMagicBytes` |
| 大小限制 | `UploadProperties.maxSize` 2MB（业务层校验），容器 `max-file-size: 5MB` / `max-request-size: 10MB`；超容器上限由新增 `GlobalExceptionHandler#handleUpload` 转 400（原 500） | `FileUploadIT#fileLargerThan2MbRejected`；`GlobalExceptionHandlerTest#maxUploadSizeExceededMapsToBadRequest` |
| 文件名 | UUID 重命名，不使用用户文件名落盘；扩展名不符则拒绝 | `FileStorageService.store`（第 63 行） |
| 目录穿越 | `normalize()` + `startsWith(dir)` 双重校验 | `FileUploadIT#pathTraversalFilenameIsNormalizedIntoDateDir` |
| 权限 | `/api/basic/files/upload` 需登录 + 相应权限 | `FileUploadIT#uploadRequiresPermission` |
| 存储与访问 | 默认目录 `F:/2/erp/.cache/uploads`（不落 C 盘）；`/uploads/**` 只读静态映射 | `WebMvcConfig`、`application.yml` |

---

## 七、敏感信息与配置安全

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 密码日志脱敏 | `StrUtils.maskPassword` 正则遮蔽 `password|oldPassword|newPassword|confirmPassword|passwordHash`；`OperLogAspect` 对入参序列化与返回结果均执行遮蔽；`MultipartFile` 仅记 `file:文件名:大小`；`ServletRequest/Response` 跳过不序列化 | `OperLogAspect` 第 78–96 行、`StrUtilsTest` |
| 异常不泄露实现细节 | `GlobalExceptionHandler` 兜底 500 返回固定文案「系统异常，请稍后重试」；`DuplicateKeyException` 处理器只记录服务端日志，不把约束名/键值回显 | `GlobalExceptionHandlerTest#duplicateKeyMapsToConflictNotServerError` |
| 默认密码 | 仅在 `.cache/env.local.sh`（gitignore）与 `application-dev.yml` 出现；生产种子数据密码为 BCrypt 存储 | 检索确认；`application-dev.yml` 不含明文密码（仅 DB/Redis 环境变量占位） |
| 默认凭据 | 开发/演示环境种子账号 `admin/admin123`、其余 `123456` 仅限本地演示库；生产需改密（README 提示） | 已知限制 L-04 |
| CORS/上传/日志目录 | 均为本地配置或环境变量，prod 不暴露 Swagger（`springdoc.*.enabled: false`）、日志级别 `warn` | `application-prod.yml`；`ProdConfigSecurityTest` |
| 配置文件安全 | 修复后 prod：`lighterp.jwt.secret`、`spring.datasource.password`、`spring.data.redis.password` 均为无默认值占位符，缺失即启动失败；`lighterp.wechat.mock: false` | `ProdConfigSecurityTest` |
| JWT 默认值 | `application.yml` 中 dev 默认密钥为公开字符串，仅 prof=dev 使用；prod 已被上一条覆盖 | 同上 |

---

## 八、依赖安全

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| Spring Boot（含 Spring Security 6、Spring Web、Validation、Data Redis、AOP） | 3.5.16 | 当前 3.5.x 维护线，较新版本；无已知高危 CVE 需升级 |
| MyBatis-Plus | 3.5.19 | 配合 `mybatis-plus-jsqlparser`；同类锁查询已去 `SELECT *` |
| JJWT (`jjwt-api/impl/jackson`) | 0.13.0 | 使用 `Jwts.SIG.HS256` 与 `verifyWith` 新 API，避免旧版算法混淆风险 |
| Hutool | 5.8.48 | 仅用 `LineCaptcha`（随 5.8.48 已修复早期 CVE 问题的版本） |
| EasyExcel | 4.0.3 | 导出/导入，无已知高危 |
| springdoc-openapi | 2.10.2 | prod 关闭 |
| MySQL Connector/J | 由 Spring Boot BOM 管理 | — |
| 前端：Vue 3.5.48、Vue Router 5.7.5、Pinia 4.1.1、Element Plus 2.14.10、Axios 1.22.0、ECharts 6.1.0、Day.js 1.11.23、NProgress 0.2.0 | 均为精确版本锁定（`package.json` 无 `^`/`~`） | 无 `v-html` 等动态代码执行源 |
| 构建/测试：Vite 8.4.4、Vitest 5.1.2、Playwright 1.66.1、happy-dom 21.0.4 | 仅开发依赖 | — |

- 已知限制 L-01：未接入自动化漏洞扫描（`mvn org.owasp:dependency-check-maven:check` / `npm audit`）到 CI；任务范围不含 CI。建议后续补入 `scripts/verify.sh`。

---

## 九、日志与审计

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 操作日志覆盖 | 写操作（新增/编辑/删除/审核/作废/导出/改密/清空日志等）标注 `@OperLog`，切面统一写入 `sys_oper_log`，记录标题、方法、URL、IP、操作人、参数（脱敏截断 2000）、结果（截断 2000）、状态、耗时 | `ReportIT`（导出日志≥5 条）；`LogController`/`LogQueryService` 查询分页 |
| 登录日志 | 成功/失败/停用/绑定/锁定时写入 `sys_login_log`（IP、UA 截断 500、状态、消息） | `AuthIT#loginLogRecordsSuccessAndFailure`；`MiniAuthIT#wxLoginBindFlowProfileAndUnbind` |
| 日志 IP 可信 | 修复后三处统一走 `ClientIpResolver`，默认取 `remoteAddr`（见 S-01）；伪造 XFF 不再污染日志 | `AuthIT#forgedForwardedHeaderCannotBypassRateLimitNorPolluteLoginLog`（登录日志 IP + 操作日志 `oper_ip` 均为 `127.0.0.1`） |
| 日志不回显敏感数据 | 密码字段脱敏；异常堆栈仅服务端日志（`log.error`），不进入响应 | `StrUtilsTest`、`GlobalExceptionHandler` |
| 日志清理 | 清空操作日志接口本身不记 `@OperLog`（防止清空后立即又产生一条，见账本 Task 3 Ruling） | `LogController` |

---

## 十、限流 / 防暴力破解 / 防重放

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 登录 IP 限流 | `lighterp:ratelimit:login:{ip}` 每 IP 每分钟 20 次（PC 登录、小程序 login/bind/dev-login 共用），超过返回 429 | `AuthIT#loginRateLimitedAfter20Requests`；修复后 XFF 伪造不绕过（`AuthIT` 新增用例） |
| 账号失败锁定 | 5 次失败锁 10 分钟（`lighterp:auth:fail:{username}`），PC 与小程序共用；锁定后即使密码正确也 423 | `AuthIT#fiveFailuresLockAccountEvenWithCorrectPassword` |
| 验证码一次性 | PC 登录强制图形验证码，答案 120s 过期、一次即删；小程序 dev-login/bind 无验证码但受 IP 限流 + 失败锁定约束 | `AuthIT#captchaIsOneTimeAndWrongCodeRejected` |
| 防重复提交 | `@RepeatSubmit` + Redis SETNX（`lighterp:repeat:{user}:{method}:{md5}`），覆盖登录外的高风险写接口（新增/审核/作废/扫码入库等）；MultipartFile 摘要含文件名+大小；Redis 异常降级放行 | `PurchaseOrderIT`/`MiniApiIT` 等连续调用前先 `clearRepeat()` 清理 Redis 防重键；扫码入库/出库/移动开单标注 `@RepeatSubmit(interval=2000)` |
| 单据作废幂等/并发 | 审核/作废加行锁并校验状态，重复审核/作废返回 400；库存服务按 `productId` 升序加锁避免死锁 | `SalesOrderIT#duplicateAuditRejected`、`AdjustIT` 再次作废 400、并发 IT |

---

## 十一、小程序绑定安全

| 检查点 | 结论 | 验证 |
| --- | --- | --- |
| 微信登录 | `WeChatService` 两实现：`MockWeChatService`（`wechat.mock=true`，开发/测试，openid=`mock_`+设备号/code）与 `RealWeChatService`（`mock=false`）；**prod 为 `mock=false`**，真实模式下调 `jscode2session`；`code2Session` 由 `MiniAuthService.login` 调用 | `MiniAuthIT#wxLoginBindFlowProfileAndUnbind`；`MiniDevLoginDisabledIT`（mock=false 时 dev-login 403「禁用」） |
| dev-login 后门 | `MiniAuthService.devLogin` 开头 `if (!weChatProperties.isMock()) throw FORBIDDEN`，非 mock 不可用；权限仍按用户角色与 `mini:*` 权限点 | `MiniDevLoginDisabledIT`（独立上下文 `@TestPropertySource(mock=false)`）；E2E 中 dev-login 走 e2e profile mock=true |
| bindTicket | 未绑定返回随机 ticket 存 Redis（5 分钟），成功绑定后删除（一次性，重放失败）；绑定需账号密码 + 失败锁定 + IP 限流；`openid` 唯一性：`sys_user.uk_openid` 唯一索引 + 显式 count 校验，冲突返回 400「该微信已绑定其他账号」 | `MiniAuthIT#bindRejectsExpiredTicketAndOpenidBoundToAnotherUser`（过期 ticket、重放、openid 被占用） |
| 解绑 | `unbind` 用 `LambdaUpdateWrapper.set(openid, null)` 显式置空；解绑后需重新绑定 | `MiniAuthIT#wxLoginBindFlowProfileAndUnbind` |
| 小程序 token | 与 PC 同一 `TokenService`/`JwtTokenProvider`，`client=mini` 写入 claim；登出撤销 jti；401 统一清本地缓存并 reLaunch 登录页（小程序 `utils/request.js`） | `MiniAuthIT#logoutRevokesTokenAndProtectedApisRequireAuth`；E2E `07-mini-api.spec.js` 匿名 401 |
| BASE_URL | `miniapp/utils/request.js` 与 `app.js` 为 `http://localhost:8080/api`（本地开发/真机预览需改局域网 IP，已在验证文档说明） | 代码检索 |
| 本地存储 | token/user/roles/perms 存 `wx.setStorageSync`；无密码存储 | `miniapp/utils/auth.js` |

---

## 十二、安全测试用例清单（任务 17 新增与既有）

| 用例 | 类型 | 结果 |
| --- | --- | --- |
| `SecurityHardeningIT#oversizedPageSizeIsClampedAndNegativePageNormalized`：`pageNum=-5&pageSize=9999` → `pageNum=1, pageSize=100` | 超大分页 | PASS |
| `SecurityHardeningIT#storedXssPayloadIsStoredAsPlainTextAndReturnedAsJson`：`<script>`/`onerror` 载荷按 JSON 原文返回且 `Content-Type: application/json` | XSS 载荷 | PASS |
| `SecurityHardeningIT#adminEndpointsRejectNonAdminAndAnonymous`：SALES 访问 5 个管理端接口 → 403；匿名 → 401 | 越权 403 / 401 | PASS |
| `SecurityHardeningIT#idorDirectIdAccessWithoutFunctionalPermissionIsForbidden`：无权限角色按真实 ID / 不存在 ID 访问销售单均 403；有权限访问不存在 ID → 404 | IDOR | PASS |
| `SecurityHardeningIT#sqlInjectionCharactersInKeywordAreTreatedAsLiterals`：`' OR 1=1 -- ` 关键字返回 0 行 | SQL 注入 | PASS |
| `AuthIT#forgedForwardedHeaderCannotBypassRateLimitNorPolluteLoginLog`：20 次不同伪造 XFF 不触发 429，第 21 次仍 429；登录日志与操作日志 IP 为真实 `127.0.0.1` | 限流绕过 / 日志投毒 | PASS |
| `ProdConfigSecurityTest#prodProfileRequiresJwtSecretFromEnvironmentAndDisablesMockAndSwagger` | 配置安全 | PASS |
| `GlobalExceptionHandlerTest#maxUploadSizeExceededMapsToBadRequest`、`#duplicateKeyMapsToConflictNotServerError` | 错误处理不泄露内部信息 | PASS |
| `FileUploadIT`（6 项：合法 PNG、伪造 PNG 魔数、exe/错误 Content-Type、>2MB、路径穿越、无权限） | 上传伪装 / 大小 / 穿越 | PASS |
| `MiniPermissionIT#rolePermissionsForScanSaleAndVoid` 等（5 角色 × 接口 200/403/401） | 小程序越权 | PASS |
| `FinancePaymentIT#roleBasedDataScopeIsEnforcedServerSide` | 财务数据范围越权 | PASS |
| `AuthIT#loginRateLimitedAfter20Requests`、`#fiveFailuresLockAccountEvenWithCorrectPassword`、`#tamperedTokenRejected`、`#captchaIsOneTimeAndWrongCodeRejected` | 限流 / 锁定 / JWT 篡改 / 验证码 | PASS |
| E2E `06-rbac.spec.js`（6 项：后台菜单 RBAC、403 页、接口级 401/403）；`07-mini-api.spec.js`（6 项：小程序权限隔离与匿名 401）；`01-auth.spec.js`（7 项：验证码、登录失败、退出后保护路由） | 端到端越权与认证 | PASS（44/44） |

---

## 十三、已知限制（记录，不阻塞）

| 编号 | 限制 | 影响与建议 |
| --- | --- | --- |
| L-01 | 未接入自动化依赖漏洞扫描（dependency-check / `npm audit`） | 建议后续加入 `scripts/verify.sh` 或 CI |
| L-02 | 无 HTTPS/TLS 终止配置；`HSTS` 关闭 | 内网/演示 HTTP 部署；生产应由反向代理提供 TLS，并相应开启 `server.forward-headers-strategy` 与 `lighterp.security.trust-forwarded-headers=true`（代码已支持，在可信代理下才信任 XFF） |
| L-03 | 无分布式限流/防重放 nonce（仅 IP 限流 + `@RepeatSubmit` 短窗口） | 轻量单实例部署可接受；多实例共享 Redis 天然生效 |
| L-04 | 演示种子账号默认密码（`admin/admin123` 等）仅用于本地演示，生产部署须改密 | 生产 SQL 不含 demo 用户；README 需提示首次部署改密 |
| L-05 | 报表导出无行数上限（大表导出可能占用内存/耗时） | 轻量数据规模可接受；后续可加分页或流式导出 |
| L-06 | 操作日志/登录日志同步写入主库 | 日志量大时可异步化 |
| L-07 | 图片上传未做二次图像解码重编码（仅魔数与文件头校验） | 已禁用脚本可执行扩展名 + 静态目录 `nosniff`；如需更强可接入图像处理库重编码 |
| L-08 | `SystemRoleController#assignMenus` 有意不 `@Validate`（允许空列表以清空权限） | 见代码审查 S-01 说明；如收紧需同步调整前端清空权限的交互 |
