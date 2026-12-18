package com.lighterp.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.module.inventory.service.StockService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 业务模块集成测试基类：提供管理员登录、基础资料造数、单据类 POST 等常用助手。
 * 使用前需先通过 {@link #admin()} 获取管理员 token（方法内部会清理登录限流 key）。
 */
public abstract class ErpBaseIT extends BaseIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() % 100000);

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected StockService stockService;

    /** 生成唯一后缀，避免与种子/其他用例数据冲突 */
    protected static String uniq(String prefix) {
        return prefix + SEQ.incrementAndGet();
    }

    protected String admin() throws Exception {
        return login("admin", "admin123");
    }

    /** 清理防重复提交 Redis key（测试里对同一接口连续调用时需要） */
    protected void clearRepeat() {
        var keys = redisService.template().keys(CacheKeys.PREFIX + "repeat:*");
        if (keys != null && !keys.isEmpty()) {
            redisService.template().delete(keys);
        }
    }

    /** 以管理员身份 POST JSON 并断言 200，返回 data 节点 */
    protected JsonNode postOk(String token, String url, Object body) throws Exception {
        clearRepeat();
        MvcResult r = mockMvc.perform(post(url).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(jsonOf(body)))
                .andExpect(status().isOk()).andReturn();
        return json(r).path("data");
    }

    /** POST JSON，不校验状态码，返回完整 MvcResult（用于断言 4xx） */
    protected MvcResult postRaw(String token, String url, Object body) throws Exception {
        clearRepeat();
        return mockMvc.perform(post(url).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(jsonOf(body)))
                .andReturn();
    }

    protected MvcResult postNoAuth(String url, Object body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(jsonOf(body))).andReturn();
    }

    protected String jsonOf(Object body) throws Exception {
        return body instanceof String s ? s : objectMapper.writeValueAsString(body);
    }

    protected long idOf(JsonNode data) {
        return data.isNumber() || data.isTextual() ? data.asLong() : data.path("id").asLong();
    }

    // ---------------- 基础资料造数 ----------------

    protected long createWarehouse(String token, String code, String name) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("status", 1);
        m.put("isDefault", 0);
        return postOk(token, "/api/basic/warehouses", m).asLong();
    }

    protected long createProduct(String token, String sku, String name, String purchasePrice, String salePrice,
                                 String minStock, String maxStock) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("skuNo", sku);
        m.put("name", name);
        m.put("spec", "规格");
        m.put("unit", "件");
        m.put("purchasePrice", new BigDecimal(purchasePrice));
        m.put("salePrice", new BigDecimal(salePrice));
        m.put("minStock", new BigDecimal(minStock));
        m.put("maxStock", new BigDecimal(maxStock));
        m.put("status", 1);
        return postOk(token, "/api/basic/products", m).asLong();
    }

    protected long createSupplier(String token, String code, String name) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("status", 1);
        return postOk(token, "/api/basic/suppliers", m).asLong();
    }

    protected long createCustomer(String token, String code, String name) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("status", 1);
        return postOk(token, "/api/basic/customers", m).asLong();
    }

    // ---------------- 库存读取 ----------------

    protected BigDecimal stockQty(long warehouseId, long productId) {
        BigDecimal q = jdbcTemplate.query("SELECT quantity FROM inv_stock WHERE warehouse_id=? AND product_id=?",
                rs -> rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO, warehouseId, productId);
        return q == null ? BigDecimal.ZERO : q;
    }

    protected BigDecimal stockAvg(long warehouseId, long productId) {
        BigDecimal q = jdbcTemplate.query("SELECT avg_cost FROM inv_stock WHERE warehouse_id=? AND product_id=?",
                rs -> rs.next() ? rs.getBigDecimal(1) : null, warehouseId, productId);
        return q;
    }

    protected int flowCount(long warehouseId, long productId) {
        Integer c = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM inv_flow WHERE warehouse_id=? AND product_id=?",
                Integer.class, warehouseId, productId);
        return c == null ? 0 : c;
    }

    /** 直接通过库存服务设定初始库存（测试事务内执行） */
    protected void stockIn(long warehouseId, long productId, String qty, String price) {
        stockService.stockIn(StockService.in(warehouseId, productId, new BigDecimal(qty),
                price == null ? null : new BigDecimal(price),
                com.lighterp.common.enums.BizType.PURCHASE_IN, 0L, "INIT", java.time.LocalDate.now(), "测试初始化"));
    }

    protected MockHttpServletRequestBuilder authGet(String url, String token) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
                .header("Authorization", bearer(token));
    }

    protected MockHttpServletRequestBuilder authDelete(String url, String token) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url)
                .header("Authorization", bearer(token));
    }

    protected MockHttpServletRequestBuilder authPut(String url, String token) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .header("Authorization", bearer(token));
    }

    /** PUT JSON 并断言 200 */
    protected void putOk(String token, String url, Object body) throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(jsonOf(body)))
                .andExpect(status().isOk());
    }

    /** PUT JSON，不校验状态码 */
    protected MvcResult putRaw(String token, String url, Object body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(jsonOf(body)))
                .andReturn();
    }

    /** DELETE 并断言 200 */
    protected void deleteOk(String token, String url) throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    /** GET 并断言 200，返回 data 节点 */
    protected JsonNode getOk(String token, String url) throws Exception {
        MvcResult r = mockMvc.perform(authGet(url, token)).andExpect(status().isOk()).andReturn();
        return json(r).path("data");
    }

    /**
     * 非事务集成测试清理：按测试造的仓库/商品/往来单位 id 精确删除相关单据、库存与基础数据，并清理相关缓存。
     * 仅用于 @AfterEach（幂等，可重复调用）。
     *
     * @param warehouseId 测试仓库 id（可空）
     * @param productIds  测试商品 id 列表（可空）
     * @param customerId  测试客户 id（可空）
     * @param supplierId  测试供应商 id（可空）
     */
    protected void cleanupErpData(Long warehouseId, List<Long> productIds, Long customerId, Long supplierId) {
        if (customerId != null) {
            jdbcTemplate.update("DELETE FROM fin_payment WHERE partner_id = ?", customerId);
            jdbcTemplate.update("DELETE FROM sal_return_item WHERE return_id IN (SELECT id FROM sal_return WHERE customer_id = ?)", customerId);
            jdbcTemplate.update("DELETE FROM sal_return WHERE customer_id = ?", customerId);
            jdbcTemplate.update("DELETE FROM sal_order_item WHERE order_id IN (SELECT id FROM sal_order WHERE customer_id = ?)", customerId);
            jdbcTemplate.update("DELETE FROM sal_order WHERE customer_id = ?", customerId);
            jdbcTemplate.update("DELETE FROM bas_customer WHERE id = ?", customerId);
        }
        if (supplierId != null) {
            jdbcTemplate.update("DELETE FROM fin_payment WHERE partner_id = ?", supplierId);
            jdbcTemplate.update("DELETE FROM pur_return_item WHERE return_id IN (SELECT id FROM pur_return WHERE supplier_id = ?)", supplierId);
            jdbcTemplate.update("DELETE FROM pur_return WHERE supplier_id = ?", supplierId);
            jdbcTemplate.update("DELETE FROM pur_order_item WHERE order_id IN (SELECT id FROM pur_order WHERE supplier_id = ?)", supplierId);
            jdbcTemplate.update("DELETE FROM pur_order WHERE supplier_id = ?", supplierId);
            jdbcTemplate.update("DELETE FROM bas_supplier WHERE id = ?", supplierId);
        }
        if (warehouseId != null) {
            jdbcTemplate.update("DELETE FROM inv_flow WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_stock WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_adjust_item WHERE adjust_id IN (SELECT id FROM inv_adjust WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_adjust WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_check_item WHERE check_id IN (SELECT id FROM inv_check WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_check WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM inv_transfer_item WHERE transfer_id IN (SELECT id FROM inv_transfer WHERE from_warehouse_id = ? OR to_warehouse_id = ?)", warehouseId, warehouseId);
            jdbcTemplate.update("DELETE FROM inv_transfer WHERE from_warehouse_id = ? OR to_warehouse_id = ?", warehouseId, warehouseId);
            jdbcTemplate.update("DELETE FROM sal_return_item WHERE return_id IN (SELECT id FROM sal_return WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM sal_return WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM sal_order_item WHERE order_id IN (SELECT id FROM sal_order WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM sal_order WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM pur_return_item WHERE return_id IN (SELECT id FROM pur_return WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM pur_return WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM pur_order_item WHERE order_id IN (SELECT id FROM pur_order WHERE warehouse_id = ?)", warehouseId);
            jdbcTemplate.update("DELETE FROM pur_order WHERE warehouse_id = ?", warehouseId);
            jdbcTemplate.update("DELETE FROM bas_warehouse WHERE id = ?", warehouseId);
        }
        if (productIds != null) {
            for (Long pid : productIds) {
                if (pid == null || pid <= 0) {
                    continue;
                }
                jdbcTemplate.update("DELETE FROM bas_product WHERE id = ?", pid);
                redisService.deleteQuietly(CacheKeys.stockDetail(pid));
                if (warehouseId != null) {
                    redisService.deleteQuietly(CacheKeys.stock(warehouseId, pid));
                }
            }
        }
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.categories(), CacheKeys.dashboard(), CacheKeys.brief());
    }
}
