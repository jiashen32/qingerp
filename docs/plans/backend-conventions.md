# 后端与测试实现约定（backend-conventions）

> 本文件是 `2026-12-18-lighterp-implementation-plan.md` 的配套基准，所有后端模块实现必须遵守。设计依据见 `docs/superpowers/specs/2026-12-18-lighterp-design.md`。

## 0. 工程与构建

- 后端目录 `backend/`，Maven 构建命令统一用 `./scripts/mvn.sh -f backend/pom.xml <goals>`（已在 F 盘，勿用 C 盘 `~/.m2`）。
- 根包 `com.lighterp`；启动类 `LightErpApplication`（`@MapperScan("com.lighterp.module.**.mapper")`、`@ConfigurationPropertiesScan`）。
- 模块包：`com.lighterp.module.{system,basic,inventory,purchase,sales,finance,report,miniapp}`，每个模块内固定分层：`controller / service / mapper / entity / dto / vo`（按需建）。
- `com.lighterp.common`：`Result`、`PageResult`、`ErrorCode`、`BizException`、`GlobalExceptionHandler`、`BaseEntity`、`PageQuery`、`PageUtil`、`StrUtils`、`JsonUtils`、`SecurityUtils`、`RedisService`、`CacheKeys`、`SeqService`、枚举（`OrderStatus`、`BizType`、`AdjustType`、`PaymentType`、`BusinessType`）、`exception.InsufficientStockException`。
- `com.lighterp.config`：`MybatisPlusConfig`、`AuditMetaObjectHandler`、`JacksonConfig`、`WebMvcConfig`、`SecurityConfig`、`OpenApiConfig`。
- `com.lighterp.security`：`LoginUser`、`JwtProperties`、`SecurityProperties`、`WeChatProperties`、`UploadProperties`、`JwtTokenProvider`、`TokenService`、`JwtAuthenticationFilter`、`PermissionService`（Bean 名 `ss`）、`RepeatSubmit`（注解）、`RepeatSubmitAspect`、`OperLog`（注解）、`OperLogAspect`、`RestAuthenticationEntryPoint`、`RestAccessDeniedHandler`。
- 控制器全部加 `@Tag`、`@Operation`；写接口加 `@OperLog`；审核/作废/提交类接口加 `@RepeatSubmit`。
- 测试类命名 `XxxServiceTest`（单元，无 Spring 容器）/ `XxxIT`（集成，`@SpringBootTest`+`MockMvc`）。Maven Surefire 运行 `*Test` 与 `*IT`（pom 已含 `spring-boot-starter-test`）。

## 1. 统一响应与异常

```java
public class Result<T> { int code; String msg; T data; long timestamp;
  static <T> Result<T> ok(); static <T> Result<T> ok(T data);
  static <T> Result<T> fail(ErrorCode ec); static <T> Result<T> fail(int code, String msg); }

public class PageResult<T> { List<T> list; long total; int pageNum; int pageSize;
  static <T> PageResult<T> of(IPage<T> page); static <T> PageResult<T> of(List<T> list, long total, int pageNum, int pageSize); }

public enum ErrorCode {
  SUCCESS(200,"操作成功"), BAD_REQUEST(400,"请求参数错误"), UNAUTHORIZED(401,"未登录或登录已过期"),
  FORBIDDEN(403,"没有权限执行此操作"), NOT_FOUND(404,"数据不存在"), CONFLICT(409,"操作冲突"),
  LOCKED(423,"账号已锁定"), TOO_MANY_REQUESTS(429,"请求过于频繁"), INTERNAL_ERROR(500,"系统异常，请稍后重试");
  final int code; final String msg; }

public class BizException extends RuntimeException { final int code;
  BizException(String msg)            // code = 400
  BizException(ErrorCode ec, String msg) // code = ec.code
  BizException(int code, String msg) }
```

- **HTTP 状态码 = Result.code**（成功 200；业务/校验 400；404；409；423；429；500）。全局异常处理器用 `ResponseEntity<Result<Void>>`。
- `GlobalExceptionHandler` 处理：`BizException` → 映射 HTTP 状态；`MethodArgumentNotValidException`、`BindException`、`ConstraintViolationException`、`HttpMessageNotReadableException`、`MissingServletRequestParameterException`、`MethodArgumentTypeMismatchException` → 400，msg 取第一个字段错误信息；`InsufficientStockException` → 400；`AccessDeniedException`、`AuthenticationException` → 交给 Security 处理器（403/401）；其他 `Exception` → 500，日志记堆栈，响应 msg 固定「系统异常，请稍后重试」，**不泄露堆栈/SQL**。
- 参数校验失败提示直接使用注解 message（中文）。
- 校验规则：数量 `@NotNull @DecimalMin("0.001") @Digits(integer=11, fraction=3)`；单价 `@NotNull @DecimalMin("0") @Digits(integer=10, fraction=4)`；金额一律服务端 `BigDecimal` 计算并 `setScale(2, RoundingMode.HALF_UP)`。`double/float` 禁止用于金额数量。
- 业务日期：`LocalDate`，不得晚于今天，否则 `BizException("单据日期不能晚于今天")`。默认值 `LocalDate.now()`。

## 2. 认证、登录态与权限

### 2.1 JWT 与 Redis 登录态
- `JwtProperties`（前缀 `lighterp.jwt`）：`secret`、`expireHours`（默认 2）、`refreshMinutes`（默认 30）。
- `JwtTokenProvider`：`String generateToken(Long userId, String username, String client, String jti)`；`Claims parse(String token)`（非法/过期抛 `JwtException`）；HS256，`secret` 的 UTF-8 字节直接作 key（≥32 字节）。claims：`uid`(Long)、`username`、`client`(`pc`/`mini`)、`jti`，`subject = userId`。
- `TokenService`：`TokenInfo createToken(Long userId, String username, String client)`（jti=UUID 去横线；写 Redis `lighterp:auth:token:{jti}` = `userId:client`，TTL refreshMinutes；返回 `TokenInfo(token, expiresIn=expireHours*3600)`）；`boolean validateAndRenew(String jti)`（key 存在则 `expire` 续期 refreshMinutes 返回 true，否则 false）；`void revoke(String jti)`；`void revokeAllOfUser(Long userId)`（可选：按 `lighterp:auth:tokens:{userId}` 集合实现，登录时加入、登出移除、修改密码/禁用时全部 revoke；用 `Set` 存 jti，TTL 同 token）。
- `JwtAuthenticationFilter`：读 `Authorization: Bearer <token>`；解析失败或 `validateAndRenew(jti)==false` → 不设置认证（继续过滤链，由 EntryPoint 返回 401）；成功 → 调 `UserAuthLoader.loadLoginUser(userId, client, jti)` 从 DB 加载用户+角色+权限 → 用户不存在/`status!=1`/已删除则 `revoke(jti)` 且不设置认证；否则 `UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities())` 放入 `SecurityContextHolder`。
- `LoginUser implements UserDetails`：`userId, username, nickname, avatar, status(Integer), roles(List<String> 角色编码), perms(Set<String> 权限标识), client, jti`。`getAuthorities()` 返回 perms → `SimpleGrantedAuthority`。`isEnabled()` = status==1。
- `SecurityConfig`：无状态、CSRF 关闭、formLogin/httpBasic 关闭；`headers` 加 `X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、`Referrer-Policy: no-referrer`、`Cache-Control` for api?（可省）；CORS：`CorsConfigurationSource` 使用 `lighterp.security.allowed-origins`（逗号分隔），允许方法 GET/POST/PUT/DELETE/OPTIONS，允许头 `Authorization, Content-Type`，允许凭证 false，maxAge 3600；`authorizeHttpRequests`：放行 `OPTIONS /**`、`/api/auth/captcha`、`/api/auth/login`、`/api/mini/auth/login`、`/api/mini/auth/bind`、`/api/mini/auth/dev-login`、`/uploads/**`、`/swagger-ui.html`、`/swagger-ui/**`、`/v3/api-docs/**`、`/error`；其余 `authenticated()`；`anyRequest().denyAll()` 不放（已由 authenticated 覆盖）。`exceptionHandling` 配 `RestAuthenticationEntryPoint`(401, Result.fail(ErrorCode.UNAUTHORIZED,"未登录或登录已过期"))、`RestAccessDeniedHandler`(403, Result.fail(ErrorCode.FORBIDDEN,"没有权限执行此操作"))，输出 `application/json;charset=UTF-8`。`@EnableMethodSecurity`。`PasswordEncoder` = `new BCryptPasswordEncoder()`。
- 401 唯一合法未认证；`/api/auth/logout` 需要认证，删除当前 jti。

### 2.2 权限服务
```java
@Component("ss") public class PermissionService {
  public boolean hasPerm(String perm);        // 未登录 false；roles 含 ADMIN → true；perms 含 perm → true
  public boolean hasAnyPerm(String... perms); // 任一满足
}
```
- 控制器写法：`@PreAuthorize("@ss.hasPerm('purchase:order:list')")` / `@PreAuthorize("@ss.hasAnyPerm('mini:stock:scan','mini:sale:create')")`。
- 小程序内部需要复用 PC 服务时：PC 控制器上的 `@PreAuthorize` 只作用于 Controller；Service 方法不做权限注解，由调用方 Controller 把关。

### 2.3 权限码清单（`sys_menu.perms` 唯一来源）
- 系统：`system:user:list|add|edit|delete|resetPwd|status|role`；`system:role:list|add|edit|delete|menu`；`system:menu:list|add|edit|delete`；`system:operlog:list|clear`；`system:loginlog:list`
- 基础：`basic:category:list|add|edit|delete`；`basic:product:list|add|edit|delete|import|export|status`；`basic:customer:list|add|edit|delete|status`；`basic:supplier:list|add|edit|delete|status`；`basic:warehouse:list|add|edit|delete|status`；`basic:file:upload`
- 采购：`purchase:order:list|add|edit|delete|query|audit|void|pay`；`purchase:return:list|add|edit|delete|query|audit|void`
- 销售：`sales:order:list|add|edit|delete|query|audit|void|receipt`；`sales:return:list|add|edit|delete|query|audit|void`
- 财务：`finance:payment:list`（查看收付款记录页）、`finance:payment:query`（查看详情）。数据范围按角色在服务端强制过滤（见 §7 财务查询与设计 §4.4）：SALES 只见收款(type=1)，PURCHASER 只见付款(type=2)，WAREHOUSE/BOSS/ADMIN 见全部；`finance:payment:list` 授予 PURCHASER、SALES、WAREHOUSE、BOSS、ADMIN。
- 库存：`inventory:stock:list`；`inventory:flow:list`；`inventory:adjust:list|add|edit|delete|query|audit|void`；`inventory:check:list|add|edit|delete|query|audit`；`inventory:transfer:list|add|edit|delete|query|audit|void`；`inventory:warning:list`
- 报表：`report:dashboard:view`、`report:stock:view`、`report:sales:view`、`report:purchase:view`、`report:profit:view`、`report:receivable:view`、`report:export`
- 小程序：`mini:stock:view`、`mini:stock:scan`、`mini:sale:create`、`mini:check:do`、`mini:order:view`、`mini:order:void`、`mini:report:view`

### 2.4 角色 → 权限（种子数据 `02_init_data.sql` 按此生成）
- 角色：`ADMIN`(超级管理员)、`PURCHASER`(采购员)、`SALES`(销售员)、`WAREHOUSE`(仓管员)、`BOSS`(老板)。
- **ADMIN**：全部菜单与权限（role_menu 插入全部）。
- **PURCHASER**：基础只读 `basic:category:list, basic:product:list, basic:customer:list, basic:supplier:list, basic:warehouse:list`；采购全部 `purchase:order:*`、`purchase:return:*`；`finance:payment:list, finance:payment:query`（仅见付款）；库存只读 `inventory:stock:list, inventory:flow:list, inventory:warning:list`；报表 `report:stock:view, report:purchase:view, report:export`；小程序 `mini:stock:view, mini:order:view`。
- **SALES**：基础只读（同五条 list）；销售全部 `sales:order:*`、`sales:return:*`；`finance:payment:list, finance:payment:query`（仅见收款）；库存只读三条；报表 `report:stock:view, report:sales:view, report:profit:view, report:receivable:view, report:export`；小程序 `mini:stock:view, mini:order:view, mini:sale:create`。
- **WAREHOUSE**：基础只读五条；`purchase:order:list, purchase:order:query, purchase:return:list, purchase:return:query, sales:order:list, sales:order:query, sales:return:list, sales:return:query`；`finance:payment:list, finance:payment:query`（见全部）；库存 `inventory:stock:list, inventory:flow:list, inventory:warning:list, inventory:adjust:* , inventory:check:*, inventory:transfer:*`；报表 `report:stock:view, report:export`；小程序 `mini:stock:view, mini:stock:scan, mini:check:do, mini:order:view, mini:order:void`。
- **BOSS**：全部只读权限：基础五条 list；`purchase:order:list|query`、`purchase:return:list|query`、`sales:order:list|query`、`sales:return:list|query`、`finance:payment:list, finance:payment:query`（见全部）、`inventory:stock:list`、`inventory:flow:list`、`inventory:warning:list`、`inventory:adjust:list|query`、`inventory:check:list|query`、`inventory:transfer:list|query`、`report:*`（全部 view + export）；小程序 `mini:stock:view, mini:order:view, mini:report:view`。
- role_menu 生成方式：每个角色插入「全部目录型菜单（M）」+「权限码在集合内的菜单/按钮」；ADMIN 插入全部。SQL 用 `INSERT INTO sys_role_menu(role_id, menu_id) SELECT ... FROM sys_role r JOIN sys_menu m ON (...)` 形式。

### 2.5 登录与账号规则
- 登录入参 `{username, password, captchaUuid, captchaCode}`；顺序：IP 限流 → 锁定检查 → 验证码校验（一次性，忽略大小写）→ 用户校验（BCrypt）→ 状态校验 → 重置失败计数 → 生成 token → 更新 `last_login_time` → 写 `sys_login_log`（成功）。
- 失败计数 key `lighterp:auth:fail:{username}`：`INCR`，首次设 TTL `login-fail-minutes`(10)；达到 `login-fail-limit`(5) 后返回 423「密码错误次数过多，请 10 分钟后再试」。登录成功删除 key。失败（用户不存在/密码错）统一 400「用户名或密码错误」并写登录日志（status=1，msg 记录原因）；账号停用 → 400「账号已停用」。
- IP 限流：`lighterp:ratelimit:login:{ip}`，60 秒内最多 20 次，超出 429「请求过于频繁，请稍后再试」。
- 图形验证码：Hutool `LineCaptcha(120, 40, 4, 20)`；返回 `{uuid, img: "data:image/png;base64,..."}`；答案小写存 `lighterp:auth:captcha:{uuid}`，TTL `captcha-expire-seconds`(120)。
- 初始密码：管理员 `admin / admin123`；`purchaser / sales / warehouse / boss` 均为 `123456`；`PUT /api/system/users/{id}/reset-password` 重置为 `123456`。
- 保护规则：`admin`(id=1) 不可删除、不可禁用，不可被非本人改角色；当前登录用户不可删除/禁用自己；用户名唯一。
- 修改密码：`PUT /api/auth/password {oldPassword,newPassword}`；新密码 6–20 位；成功后 `revokeAllOfUser`。

### 2.6 `@OperLog` 与 `@RepeatSubmit`
```java
@Target(METHOD) @Retention(RUNTIME) public @interface OperLog { String title(); BusinessType businessType() default BusinessType.OTHER; }
public enum BusinessType { OTHER, INSERT, UPDATE, DELETE, AUDIT, VOID, EXPORT, IMPORT, PAY, RECEIPT }
@Target(METHOD) @Retention(RUNTIME) public @interface RepeatSubmit { long interval() default 3000; }
```
- `OperLogAspect`（`@Around("@annotation(operLog)")`）：记录 `title, businessType.name(), method=类名.方法名, requestMethod, operId, operName, operUrl, operIp, operParam(JSON，截断 2000，字段名含 password/oldPassword/newPassword 的值替换为 `******`), jsonResult(截断 2000), status(0 成功/1 失败), errorMsg, costTime(ms), operTime`，写入 `sys_oper_log`（try/catch 吞掉日志写入异常，不影响主流程）。异常时记录后继续抛出。
- `RepeatSubmitAspect`：key = `lighterp:repeat:{userId或anonymous}:{类名.方法名}:{md5(参数 JSON)}`，`setIfAbsent(key,"1",interval)` 失败 → `BizException(ErrorCode.CONFLICT, "请勿重复提交")`。参数序列化失败时 md5 取 `"na"`。
- 建议标注：登录（不加 RepeatSubmit，歪用限流）、`POST` 新增/审核/作废/收付款/盘点审核等写接口加 `@OperLog` + `@RepeatSubmit`（`interval=2000`）。

## 3. Redis 约定

`RedisService`（封装 `StringRedisTemplate`）：
```java
void set(String key, String value); void set(String key, String value, long ttl, TimeUnit unit);
String get(String key); void delete(String... keys); boolean hasKey(String key);
void expire(String key, long ttl, TimeUnit unit); Long increment(String key);
boolean setIfAbsent(String key, String value, long timeoutMillis);
void setObject(String key, Object value, long ttl, TimeUnit unit); <T> T getObject(String key, Class<T> type);
```
- `CacheKeys`：`PREFIX="lighterp:"`；`token(jti)="lighterp:auth:token:"+jti`；`userTokens(uid)="lighterp:auth:tokens:"+uid`；`captcha(uuid)="lighterp:auth:captcha:"+uuid`；`loginFail(username)="lighterp:auth:fail:"+username`；`loginRate(ip)="lighterp:ratelimit:login:"+ip`；`bind(ticket)="lighterp:auth:bind:"+ticket`；`seq(prefix,date)="lighterp:seq:"+prefix+":"+date`；`dashboard()="lighterp:cache:dashboard"`；`brief()="lighterp:cache:brief"`；`warehouses()="lighterp:cache:basic:warehouses"`；`categories()="lighterp:cache:basic:categories"`；`stock(wid,pid)="lighterp:stock:"+wid+":"+pid`；`stockDetail(pid)="lighterp:stock:detail:"+pid`；`repeat(...)="lighterp:repeat:"+...`。
- 读缓存降级：`getObject` 外包 try/catch（`DataAccessException` 记 warn 返回 null）。写、认证、验证码、限流不降级。
- 缓存失效：基础资料写操作后删对应 key；库存变更删 `stock(wid,pid)` 与 `stockDetail(pid)`；单据审核/作废/收付款后删 `dashboard()`、`brief()`。
- `JsonUtils`：静态 `ObjectMapper`（注册 `JavaTimeModule`，`LocalDateTime` 格式 `yyyy-MM-dd HH:mm:ss`，`LocalDate` `yyyy-MM-dd`，`FAIL_ON_UNKNOWN_PROPERTIES=false`）；`toJson(Object)`、`fromJson(String, Class<T>)`、`fromJson(String, TypeReference<T>)`。

## 4. 单号生成

`SeqService.nextNo(String prefix, Supplier<String> maxNoSupplier)`：
- key `lighterp:seq:{prefix}:{yyyyMMdd}` `INCR`；若结果为 1 → `expire` 2 天；解析 `maxNoSupplier.get()` 的尾部数字（无则 0），若当前序号 ≤ max → 以 max+1 覆盖 key 并返回之。返回 `prefix + yyyyMMdd + 4 位序号`（超过 9999 自然变 5 位）。
- 前缀：`CG` 采购入库、`CT` 采购退货、`XS` 销售出库、`XT` 销售退货、`SK` 收款、`FK` 付款、`TZ` 库存调整、`PD` 盘点、`DB` 调拨。
- 各 Service 传给 `maxNoSupplier` 的查询：`SELECT MAX(order_no) FROM <表> WHERE order_no LIKE CONCAT(#{dayPrefix}, '%')`（MyBatis-Plus `QueryWrapper.select("MAX(order_no)").likeRight("order_no", dayPrefix)` → `selectObjs`）。

## 5. 库存服务（所有业务模块的唯一库存变更入口）

```java
package com.lighterp.module.inventory.service;

public record StockCommand(
    Long warehouseId, Long productId, BigDecimal quantity,   // quantity > 0
    BigDecimal price,                                          // 仅 stockIn 使用：入库单位成本(4位)；null=自动(当前均价→商品参考进价)
    BizType bizType, Long bizId, String bizNo, LocalDate bizDate,
    String remark) {}

public record StockChangeResult(BigDecimal beforeQty, BigDecimal afterQty,
    BigDecimal price, BigDecimal amount, BigDecimal avgCostAfter) {}

public interface StockService {
    StockChangeResult stockIn(StockCommand cmd);   // 入库：按移动加权平均更新 avg_cost；amount = round(quantity*price,2)
    StockChangeResult stockOut(StockCommand cmd);  // 出库：库存不足抛 InsufficientStockException；price=当前均价；amount=round(quantity*avgCost,2)；均价不变
    StockSnapshot getForUpdate(Long warehouseId, Long productId); // 只加锁读取（供特殊校验）
}

public class InsufficientStockException extends BizException {
    // message: "商品【{productName}】库存不足（当前 {qty}，需要 {need}）"；code=400
}
```
- **加锁**：`stockIn/stockOut` 必须在调用方事务内执行（`@Transactional(propagation = Propagation.MANDATORY)`）。实现流程：`invStockMapper.lockOrInit(wid,pid)`（`INSERT INTO inv_stock(warehouse_id, product_id, quantity, avg_cost, update_time) VALUES(#{wid},#{pid},0,0,NOW()) ON DUPLICATE KEY UPDATE quantity = quantity`）→ `invStockMapper.selectForUpdate(wid,pid)` → 计算 → `UPDATE inv_stock SET quantity=?, avg_cost=?, update_time=NOW() WHERE id=?` → 插入 `inv_flow`（direction: 入库 1 / 出库 -1；quantity=变动数量正数；price, amount；before_qty, after_qty；oper_id/oper_name 取 `SecurityUtils` 当前用户（无则 null/"system"）；oper_time=NOW()；biz_date=cmd.bizDate()；remark）。
- **多行排序**：调用方在循环调用前，把要变更的 (warehouseId, productId) 集合按 `warehouseId` 升序、同仓按 `productId` 升序排序后依次调用（避免死锁）。**同一单据内同一商品多行**：服务层应允许（逐行调用即可），或由调用方合并——不强制。
- **StockCalculator**（`com.lighterp.module.inventory.service.StockCalculator`，纯静态，无 Spring 依赖）：
  ```java
  public static BigDecimal inboundAvg(BigDecimal oldQty, BigDecimal oldAvgCost, BigDecimal inQty, BigDecimal inAmount)
      // newQty = oldQty + inQty; newQty == 0 → oldAvgCost; 否则 (oldAvgCost*oldQty + inAmount) / newQty, scale 4, HALF_UP
  public static BigDecimal lineAmount(BigDecimal qty, BigDecimal price) // qty*price → scale 2 HALF_UP
  public static BigDecimal outboundCost(BigDecimal qty, BigDecimal avgCost) // qty*avgCost → scale 2 HALF_UP
  ```
- **入库价格解析**（stockIn 内）：`price != null` 用之；否则若当前 `avgCost > 0` 用当前 `avgCost`；否则用商品 `bas_product.purchase_price`（为 null 用 0）。`newAvg = inboundAvg(...)` 用 `inAmount = lineAmount(qty, price)`。若 `newQty == 0` 保持 `oldAvgCost`。
- **出库**：`if (stock.quantity.compareTo(qty) < 0) throw new InsufficientStockException(productName, stock.quantity, qty)`；`amount = outboundCost(qty, avgCost)`；新数量 = old − qty；均价不变。
- **库存读**：`StockQueryService`：`getStock(warehouseId, productId)`（缓存 `stock(wid,pid)` 60s，缓存 JSON 为 `{warehouseId, productId, quantity, avgCost}`）；`getProductStockDetail(productId)`（各仓库存列表 + 最近 10 条流水按 oper_time desc，缓存 `stockDetail(pid)` 60s）。库存列表分页 SQL 直接查库（不走缓存）。
- **事务**：业务 Service 的审核/作废方法 `@Transactional(rollbackFor = Exception.class)`；任何 `BizException`/`InsufficientStockException` 均回滚。

## 6. 业务模块公共接口（供小程序/其他模块复用）

```java
// purchase
public interface PurOrderService {
    PageResult<PurOrderVO> page(PurOrderQuery q);
    PurOrderDetailVO detail(Long id);
    Long create(PurOrderSaveRequest req);
    void update(Long id, PurOrderSaveRequest req);
    void delete(Long id);                 // 仅草稿
    void audit(Long id);
    void voidOrder(Long id);
    List<ReturnableItemVO> returnableItems(Long orderId);
    Long pay(Long orderId, PaymentRequest req);
    Long createAndAuditOrder(PurOrderSaveRequest req); // 小程序扫码入库：同事务建草稿+审核
}
public interface PurReturnService { page/get/create/update/delete/audit/void + List<ReturnSourceVO> ... }

// sales
public interface SalOrderService {
    PageResult<SalOrderVO> page(SalOrderQuery q); SalOrderDetailVO detail(Long id);
    Long create(SalOrderSaveRequest req); void update(Long id, SalOrderSaveRequest req); void delete(Long id);
    void audit(Long id); void voidOrder(Long id);
    List<ReturnableItemVO> returnableItems(Long orderId);
    Long receipt(Long orderId, PaymentRequest req);
    Long createAndAuditOrder(SalOrderSaveRequest req); // 小程序移动开单/扫码出库
}
public interface SalReturnService { page/get/create/update/delete/audit/void }

// inventory docs
public interface AdjustService { ... } public interface CheckService { ... } public interface TransferService { ... }
public interface WarningService { PageResult<WarningVO> page(WarningQuery q); long countWarnings(); }
public interface StockQueryService { ... }

// finance
public interface FinancePaymentService { PageResult<FinPaymentVO> page(FinPaymentQuery q); FinPaymentVO detail(Long id); }

// report
public interface ReportService {
    DashboardVO dashboard(); StockSummaryPage stockSummary(ReportQuery q);
    List<NamedAmountVO> sales(ReportQuery q); List<NamedAmountVO> purchase(ReportQuery q);
    List<ProfitRowVO> profit(ReportQuery q);
    ReceivablePage receivable(ReceivableQuery q); List<ReceivableDetailRowVO> receivableDetail(String type, Long partnerId);
    List<?> exportData(String report, ReportQuery q); // 导出由 Controller 用 EasyExcel 写响应流
    BriefVO brief();
}
```
- 小程序与服务共享：`PurOrderService.createAndAuditOrder` / `SalOrderService.createAndAuditOrder` 在一个事务内：生成单号 → 建单（经办人=当前用户，orderDate=今天）→ `audit` 核心逻辑（内部方法不带事务注解重入问题：直接调用 `this.auditInternal(id)`，事务在 `createAndAuditOrder` 外层）。
- 所有 `voidXxx` 在事务内先 `select ... FOR UPDATE` 锁主表行再校验状态与下游依赖。

## 7. 各模块业务规则要点（实现必须逐条满足）

- **作废/退货规则**：见设计文档 5.1–5.11、6.6。已收/已付>0 不可作废；存在未作废（草稿或已生效、未删除）退货单的原单不可作废；已退数量只计已生效退货单；草稿只能删除；盘点已审核不可作废。
- **采购入库审核**：按明细 `(warehouseId, productId)` 排序 → `stockIn(wh, product, qty, price, PURCHASE_IN, orderId, orderNo, orderDate, "采购入库")` → 状态 1、auditBy、auditTime → 清报表缓存。金额校验：`total_amount = Σ lineAmount(qty, price)`，`total_qty = Σ qty`，服务端重算，忽略客户端传入。
- **销售出库审核**：排序 → `stockOut(..., SALES_OUT, ..., "销售出库")` → 回填明细 `cost_price=result.price`、`cost_amount=result.amount` → 状态 1 → 清报表缓存。
- **采购退货审核**：锁退货单 → 锁原采购单行 → 复核可退（按商品汇总比较：原单该商品数量 − 已生效退货同商品数量 ≥ 本单该商品数量）→ 排序 `stockOut(..., PURCHASE_RETURN, returnId, returnNo, returnDate, "采购退货")` → 回填 cost_price/cost_amount → 状态 1。
- **采购退货作废**：排序 `stockIn(..., price=item.costPrice, PURCHASE_RETURN, ..., "采购退货单作废冲销")` → 状态 2。
- **销售退货审核**：锁退货单 → 锁原销售单行 → 复核可退 → 每行 `price = 原销售明细.costPrice`（若 null 或 ≤0 → 传入 null 让 stockIn 走自动价）→ `stockIn(..., SALES_RETURN, ..., "销售退货")` → 回填 cost_price=result.price、cost_amount=result.amount → 状态 1。
- **销售退货作废**：排序 `stockOut(..., SALES_RETURN, ..., "销售退货单作废冲销")` → 状态 2。
- **采购/销售入库/出库作废**：采购单：已付>0 → 「已付款的采购单不可作废，请先处理付款记录」（简化为直接禁止）；存在未作废采购退货 → 「存在未作废的采购退货单，无法作废」；排序 `stockOut(..., PURCHASE_IN, ..., "采购入库单作废冲销")` → 状态 2。销售单：已收>0 → 「已收款的销售单不可作废」；存在未作废销售退货 → 「存在未作废的销售退货单，无法作废」；排序 `stockIn(..., price=item.costPrice, SALES_OUT, ..., "销售出库单作废冲销")` → 状态 2。
- **收付款** `POST /api/sales/orders/{id}/receipts` 与 `POST /api/purchase/orders/{id}/payments`：`PaymentRequest {amount, payDate, method, remark}`；`method` 枚举 1 现金 2 银行转账 3 微信 4 支付宝 5 其他（默认 1）；锁原单 → 必须已生效 → `amount>0` 且 `received/paid + amount ≤ total_amount`（否则 400「收款金额超过未收金额」/「付款金额超过未付金额」）→ 生成 `fin_payment`（单号 SK/FK；partner_id=客户/供应商 id；partner_name；source_order_id；source_order_no；create_by/current）→ 更新原单 `received_amount/paid_amount` → 清报表缓存。
- **调整单**：明细 `qty` 非零（正负均可），`price` 可空（正数行用：空则自动价）。审核：排序后逐行：qty>0 → stockIn(ADJUST_GAIN, "库存调整-{类型名}")；qty<0 → stockOut(abs(qty)+qty 取绝对值, ADJUST_LOSS)；回填 item.price/amount。作废：qty>0 → stockOut(ADJUST_GAIN,"库存调整单作废冲销")；qty<0 → stockIn(abs, price=item.price, ADJUST_LOSS,"库存调整单作废冲销")。
- **盘点单**：创建 `POST /api/inventory/checks {warehouseId}`：事务内锁仓库行（`SELECT id FROM bas_warehouse WHERE id=? FOR UPDATE`）→ 检查同仓库是否存在 `status=0 AND deleted=0` → 存在则 400「该仓库已有未完成的盘点单」→ 取该仓库 `inv_stock.quantity > 0` 的商品生成明细（`book_qty=quantity, actual_qty=null, diff_qty=null`）。保存实盘 `PUT /api/inventory/checks/{id}/items [{id, actualQty}]`（仅草稿；actualQty ≥ 0 可空表示未盘）。审核：锁盘点单 → 必须草稿 → 至少一行有实盘数（否则 400「请至少录入一行实盘数量」）→ 按 `(warehouseId, productId)` 排序逐行：实时库存 = `selectForUpdate`；`book_qty=实时数量`；`diff = actual − book`；diff>0 → stockIn(CHECK_GAIN, price=null 自动价, "盘盈") 回填 cost_price=result.price；diff<0 → stockOut(CHECK_LOSS, "盘亏") 回填 cost_price=result.price；`diff_qty=diff`；空实盘行 diff=0、跳过。状态 1。删除仅草稿。`GET /checks/{id}` 返回明细+实时库存? 明细含 book_qty, actual_qty, diff_qty, cost_price, productName, spec, unit。列表返回单头+仓库名+明细条数。
- **调拨单**：调出≠调入；明细 qty>0；审核：收集全部操作对象（每行出库(from,product) + 每行入库(to,product)）先按 (warehouseId, productId) 排序执行（出库全部完成后入库同成本）——实现为：先把所有 (from, product) 与 (to, product) 合并排序后依次执行对应指令；记录 item.cost_price = 出库 result.price；状态 1。作废：排序执行 `stockOut(to, qty, TRANSFER_IN, "调拨单作废冲销")` 然后 `stockIn(from, qty, price=item.cost_price, TRANSFER_OUT, "调拨单作废冲销")`；调入仓不足抛 InsufficientStockException 整体回滚；状态 2。
- **库存预警**：`WHERE p.status=1 AND p.deleted=0`，left join `inv_stock`（quantity 默认 0）：缺货 `IFNULL(quantity,0) < p.min_stock`（且 `p.min_stock > 0`）；积压 `p.max_stock > 0 AND IFNULL(quantity,0) > p.max_stock`。仅返回有库存记录或 min_stock>0 的行（即 left join 条件 `(s.id IS NOT NULL OR p.min_stock > 0)`）。字段：warehouseId/warehouseName(可空 "—")、productId/productName/spec/unit、quantity、minStock、maxStock、type(low/high)、suggestQty。`WarningQuery {type: low|high|all, warehouseId, keyword, pageNum, pageSize}`。`countWarnings()` = 仅 low 类型数量（用于看板/简报）。
- **基础资料删除约束**：分类有子分类或商品引用 → 400「该分类下存在商品或子分类，无法删除」；商品被 `inv_stock`(quantity>0 或任意记录)/任一单据明细引用 → 400「该商品已被业务单据引用，无法删除」；客户/供应商/仓库被单据或往来引用 → 400 类似提示。物理删除禁止，一律逻辑删除 `deleted=1`（`@TableLogic`）。
- **状态切换**：`PUT /{res}/{id}/status {status}`，仅 0/1；商品停用后不可在新建单据中选择（options 只返回 status=1 且未删除）。
- **商品导入**（EasyExcel）：模板列固定 `商品编码* | 商品名称* | 分类名称 | 规格 | 单位 | 条码 | 参考进价 | 参考售价 | 库存下限 | 库存上限 | 备注`，首行表头；逐行校验：编码/名称必填、编码不重复（库内+文件内）、价格/库存数字合法；分类不存在自动创建（一级）。返回 `{successCount, failCount, errors:[{row, message}]}`；全部失败/部分失败均返回 200 + 结果对象。导出：`GET /api/basic/products/export`（EasyExcel web 写入 response，Content-Type xlsx，文件名 `商品列表.xlsx`）。
- **报表导出** `GET /api/reports/export?report=sales|purchase|profit|stock-summary|receivable&...`：按报表类型生成对应 DTO 列表，EasyExcel 写出，文件名 `销售报表.xlsx` 等。权限 `report:export`。
- **文件上传** `POST /api/basic/files/upload`（multipart 字段 `file`）：权限 `basic:file:upload`；白名单 jpg/jpeg/png/gif/webp；大小 ≤ 2MB；校验扩展名 + 请求 Content-Type + 文件头魔数；保存至 `{lighterp.upload.dir}/{yyyyMMdd}/{uuid}.{ext}`；返回 `{url: "/uploads/yyyyMMdd/uuid.ext"}`。`WebMvcConfig` 映射 `/uploads/**` → `file:{upload.dir}/`（末尾带 `/`）。非法 → 400「仅支持 jpg/png/gif/webp 图片，且不超过 2MB」。

## 8. 报表 SQL 约定（按设计 6.6 逐条实现）

- 全部手写 XML（`backend/src/main/resources/mapper/report/ReportMapper.xml`），只用 `#{}` 占位；日期范围参数 `beginDate`/`endDate`（含端点，`biz_date BETWEEN` 或 `order_date BETWEEN`）。
- `dashboard` 组件：`todaySales` = Σ 今天 `order_date` 已生效销售出库 `total_amount`；`todayPurchase` 同理采购；`monthSales` = 本月净额（销售出库 − 销售退货）；`monthPurchase` 同理；`monthProfit` = 净销售额 − 净成本；`stockValue` = Σ `inv_stock.quantity * avg_cost`（scale 2）；`warningCount`；`receivableTotal` = Σ 客户应收余额（≥0 的正数求和）；`payableTotal` = Σ 供应商应付余额（>0 求和）；`trend` 30 天（今天往前 29 天）每日 `{date, salesAmount, purchaseAmount}`；`topProducts` 近 30 天已生效销售出库明细按商品汇总 `amount` 降序取 5（`{productName, qty, amount}`）；`recentOrders` 最近 6 条 `pur_order`/`sal_order` 合并（含草稿），按 `create_time` 降序（`{type:"purchase"|"sales", id, no, partnerName, amount, status, createTime}`）。
- `brief`：`{todaySales, todayPurchase, monthSales, monthPurchase, monthProfit, stockValue, warningCount, receivableTotal, payableTotal, weekTrend:[{date, salesAmount}]（近 7 天含今天）, topProducts(近 30 天 Top3)}`。
- `stock-summary`：SQL 按 `inv_flow` 分三段聚合（期初 `< beginDate`、本期 `BETWEEN`）再 FULL JOIN 商品/仓库维度（以 flow 出现过的 (warehouse_id, product_id) 为行集合）；返回分页 + 合计行。默认日期：`beginDate` = 本月 1 日、`endDate` = 今天。字段：`warehouseId, warehouseName, productId, productName, spec, unit, beginQty, beginAmount, inQty, inAmount, outQty, outAmount, endQty, endAmount`。
- `sales` / `purchase`：`groupBy ∈ product|customer|supplier|salesperson|day`（sales 支持 product/customer/salesperson/day；purchase 支持 product/supplier/day）。返回 `List<NamedAmountVO>{name, qty, amount, orderCount}`（净额：出库/入库 − 退货，按业务日期；`day` 的 name=`yyyy-MM-dd`）。退货按原单的客户/供应商/业务员归属分组。
- `profit`：`groupBy ∈ product|customer|day`；`ProfitRowVO {name, qty, salesAmount, costAmount, profit, profitRate}`；`profitRate` = profit/salesAmount×100 保留 1 位（分母 0 → null）。
- `receivable`：`type=customer|supplier`；行 `{partnerId, code, name, initAmount, orderAmount, returnAmount, settledAmount, balance}`；明细 `receivableDetail`：行 `{date, type("期初"|"销售出库"|"销售退货"|"收款"), no, amount, settled, balance}`（amount 带符号：销售出库为正、销售退货/收款为负；balance 累计）。
- 数值 BigDecimal，`COALESCE(...,0)`，金额 `ROUND(x,2)`，数量 `ROUND(x,3)`。默认日期用 service 层补全。

## 9. 分页、查询与安全编码约定

- `PageQuery { Integer pageNum=1; Integer pageSize=10; }`；`PageUtil.of(pageNum, pageSize)`：pageNum ≥1，pageSize 1–100（>100 截为 100，<1 置 1）；`new Page<>(pageNum, pageSize)`。
- 模糊查询：`StrUtils.like(keyword)` 转义 `\`、`%`、`_` 后返回 `"%" + escaped + "%"`，XML 用 `LIKE #{keyword}`（已含 %）；Wrapper 用 `.apply("name LIKE {0}", like)` 或直接 `like` 前先 escape（避免通配符注入语义）。所有输入模糊查询一律转义。
- 排序固定写死（如 `ORDER BY create_time DESC, id DESC`），不接受客户端传入的排序表达式。`groupBy` 用枚举/switch 映射到固定 SQL 片段。
- XML 中禁止 `${}`；动态列仅允许 `<choose>` 分支。
- 所有响应 VO 不返回 `password`/`openid`/内部删除标记等敏感字段（用户列表返回 `hasOpenid` 布尔代替 openid）。
- 时间字段：`LocalDateTime` 序列化 `yyyy-MM-dd HH:mm:ss`；`LocalDate` `yyyy-MM-dd`。
- 审计字段由 `AuditMetaObjectHandler` 填充：`createTime`/`updateTime` 插入/更新时 `LocalDateTime.now()`；`createBy`/`updateBy` 插入时取 `SecurityUtils.getUserId()`（空则 null）。实体字段加 `@TableField(fill = FieldFill.INSERT)` / `INSERT_UPDATE`。
- 实体与表：`@TableName("表名")`，主键 `@TableId(type = IdType.AUTO)`；逻辑删除字段 `deleted` 加 `@TableLogic`（全局配置已设）。`BaseEntity { Long createBy; LocalDateTime createTime; Long updateBy; LocalDateTime updateTime; }` 供继承（无审计字段的表不继承）。注意本身含 `deleted` 的实体需自行声明 `@TableLogic Integer deleted`。

## 10. 集成测试约定

- 测试 profile：`test`（`lighterp_test` 库、Redis DB 15、`wechat.mock=true`）；前置：`scripts/db-init.sh` 已建库并导入 `01_schema.sql` + `02_init_data.sql`。
- `com.lighterp.support.BaseIntegrationTest`：`@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")`；注入 `MockMvc mockMvc`、`ObjectMapper objectMapper`、`RedisService redisService`、`StringRedisTemplate stringRedisTemplate`；工具方法：
  - `String captchaUuid()`：GET `/api/auth/captcha` → 取 `data.uuid`；
  - `String login(String username, String password)`：captcha → 从 Redis 读 `lighterp:auth:captcha:{uuid}` 得 code → POST `/api/auth/login` → 取 `data.token`；
  - `String loginMini(String username, String password)`：POST `/api/mini/auth/dev-login` → token；
  - `Result`/JSON 解析辅助：`jsonPath` 断言为主。
- 普通集成测试类加 `@Transactional`（测试结束回滚 DB）；**并发测试不加**，在 `@AfterEach` 用 `JdbcTemplate` 清理本用例创建的记录并删除相关 Redis key。
- 断言使用 MockMvc + `jsonPath`；需要取 ID 时用 `JsonPath.read` 或 `objectMapper.readTree`。
- 单元测试（`*Test`）：不启动 Spring，JUnit5 + AssertJ + Mockito。

## 11. 种子数据（`sql/02_init_data.sql`）必须包含

- 5 个角色；5 个用户（admin/admin123 全角色 ADMIN；purchaser、sales、warehouse、boss 各绑定对应角色，初始密码 123456，**密码为 BCrypt 哈希**，不得明文）。
- 8 个目录 + 全部页面菜单 + 按钮权限点（perms 与 §2.3 完全一致，一个不少、一个不多）。
- role_menu：按 §2.4。
- 至少 1 个默认仓库（`is_default=1`）。
- 不包含业务演示数据（演示数据放 `03_demo_data.sql`）。

## 12. 前端 / 小程序接口层约定（供前后端联调）

- 所有后端路径前缀 `/api`；成功响应 `{code:200,msg,data,timestamp}`。
- PC 端 axios：`baseURL: '/api'`；请求头 `Authorization: Bearer <token>`（token 存 `localStorage['lighterp_token']`）；响应：2xx 且 `code===200` → resolve `data`；非 2xx → 读 `error.response.data.msg` 提示，401 → 清 token 跳 `/login`，403 → 提示「没有权限执行此操作」。Blob 响应直接 resolve。
- 分页响应结构 `{list,total,pageNum,pageSize}`。
- 小程序请求封装 `utils/request.js`：`baseURL` 常量 `http://localhost:8080/api`；token 存 `wx.getStorageSync('lighterp_token')`；同理 401 → 跳登录页。
- 扫码商品码格式：`LERP-P-{productId}` 或商品条码（`bas_product.barcode`）。
