package com.lighterp.module.basic;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 基础资料集成测试：分类树、商品、客户、供应商、仓库、缓存与权限。
 */
@Transactional
class BasicCrudIT extends BaseIntegrationTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanCache() {
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.categories(),
                CacheKeys.loginFail("admin"), CacheKeys.loginFail("sales"), CacheKeys.loginRate("127.0.0.1"));
        // 清掉本类测试角色可能留下的重复提交 key（Redis 不在事务内回滚）
        redisService.template().delete(redisService.template().keys(CacheKeys.PREFIX + "repeat:*"));
    }

    private String admin() throws Exception {
        return login("admin", "admin123");
    }

    private long createCategory(String token, long parentId, String name) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("parentId", parentId, "name", name, "sort", 1, "status", 1));
        MvcResult r = mockMvc.perform(post("/api/basic/categories").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json(r).path("data").asLong();
    }

    private Map<String, Object> productBody(String sku, String name, Long categoryId, int status) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("skuNo", sku);
        m.put("name", name);
        if (categoryId != null) {
            m.put("categoryId", categoryId);
        }
        m.put("spec", "500ml");
        m.put("unit", "瓶");
        m.put("barcode", sku + "-BAR");
        m.put("purchasePrice", 10.5);
        m.put("salePrice", 15.0);
        m.put("minStock", 5);
        m.put("maxStock", 100);
        m.put("status", status);
        return m;
    }

    private long createProduct(String token, String sku, String name, Long categoryId, int status) throws Exception {
        String body = objectMapper.writeValueAsString(productBody(sku, name, categoryId, status));
        MvcResult r = mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json(r).path("data").asLong();
    }

    @Test
    void categoryTreeCreateUpdateDelete() throws Exception {
        String token = admin();
        long root = createCategory(token, 0, "IT根分类");
        long child = createCategory(token, root, "IT子分类");

        MvcResult tree = mockMvc.perform(get("/api/basic/categories/tree").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode roots = json(tree).path("data");
        JsonNode rootNode = null;
        for (JsonNode n : roots) {
            if (n.path("id").asLong() == root) {
                rootNode = n;
            }
        }
        assertThat(rootNode).isNotNull();
        assertThat(rootNode.path("children").size()).isEqualTo(1);
        assertThat(rootNode.path("children").get(0).path("name").asText()).isEqualTo("IT子分类");

        // 修改
        String upd = objectMapper.writeValueAsString(Map.of("parentId", 0, "name", "IT根分类改名", "sort", 2, "status", 1));
        mockMvc.perform(put("/api/basic/categories/" + root).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(upd))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/categories/" + root).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.name").value("IT根分类改名"));

        // 有子分类不可删
        mockMvc.perform(delete("/api/basic/categories/" + root).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该分类下存在子分类，无法删除"));

        // 删除子分类
        mockMvc.perform(delete("/api/basic/categories/" + child).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        // 删除含商品的分类 → 400
        long child2 = createCategory(token, root, "IT子分类2");
        createProduct(token, "IT-CAT-SKU-1", "分类引用商品", child2, 1);
        mockMvc.perform(delete("/api/basic/categories/" + child2).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该分类下存在商品，无法删除"));
        // 删除根分类（无子分类、无商品）
        mockMvc.perform(delete("/api/basic/categories/" + root).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest()); // 仍有子分类 child2
    }

    @Test
    void productCrudFiltersBarcodeOptionsAndValidation() throws Exception {
        String token = admin();
        long cat = createCategory(token, 0, "IT商品分类A");
        long pid = createProduct(token, "IT-SKU-001", "测试可乐", cat, 1);

        // 详情
        mockMvc.perform(get("/api/basic/products/" + pid).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skuNo").value("IT-SKU-001"))
                .andExpect(jsonPath("$.data.categoryName").value("IT商品分类A"))
                .andExpect(jsonPath("$.data.barcode").value("IT-SKU-001-BAR"));
        // 分页关键字
        mockMvc.perform(get("/api/basic/products").header("Authorization", bearer(token))
                        .param("keyword", "测试可乐"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(pid));
        // 分类筛选（父分类含子分类）
        mockMvc.perform(get("/api/basic/products").header("Authorization", bearer(token))
                        .param("categoryId", String.valueOf(cat)))
                .andExpect(jsonPath("$.data.total").value(1));
        // 状态筛选
        mockMvc.perform(get("/api/basic/products").header("Authorization", bearer(token))
                        .param("status", "0"))
                .andExpect(jsonPath("$.data.total").value(0));
        // 条码检索
        mockMvc.perform(get("/api/basic/products/barcode/IT-SKU-001-BAR").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(pid));
        mockMvc.perform(get("/api/basic/products/barcode/NOT-EXIST-BAR").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
        // options 包含启用商品
        mockMvc.perform(get("/api/basic/products/options").header("Authorization", bearer(token)).param("keyword", "IT-SKU-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(pid));
        // 修改
        Map<String, Object> upd = productBody("IT-SKU-001", "测试可乐改名", cat, 1);
        upd.put("salePrice", 16.5);
        mockMvc.perform(put("/api/basic/products/" + pid).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(upd)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/products/" + pid).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.name").value("测试可乐改名"))
                .andExpect(jsonPath("$.data.salePrice").value(16.5));
        // 唯一 sku_no 重复 → 400（换名称避免触发 @RepeatSubmit 同摘要）
        Map<String, Object> dup = productBody("IT-SKU-001", "另一个名字", cat, 1);
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(dup)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("商品编码已存在"));
        // 负价格 → 400
        Map<String, Object> neg = productBody("IT-SKU-NEG", "负价商品", cat, 1);
        neg.put("purchasePrice", -1);
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(neg)))
                .andExpect(status().isBadRequest());
        // 数量精度 >3 位 → 400
        Map<String, Object> prec = productBody("IT-SKU-PREC", "精度商品", cat, 1);
        prec.put("minStock", new java.math.BigDecimal("1.2345"));
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(prec)))
                .andExpect(status().isBadRequest());
        // 停用后不在 options
        mockMvc.perform(put("/api/basic/products/" + pid + "/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/products/options").header("Authorization", bearer(token)).param("keyword", "IT-SKU-001"))
                .andExpect(jsonPath("$.data.length()").value(0));
        // 删除（未引用）成功
        mockMvc.perform(delete("/api/basic/products/" + pid).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/products/" + pid).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void productReferencedByStockCannotBeDeleted() throws Exception {
        String token = admin();
        long pid = createProduct(token, "IT-SKU-STK", "有库存商品", null, 1);
        jdbcTemplate.update("INSERT INTO inv_stock (warehouse_id, product_id, quantity, avg_cost) VALUES (9002, ?, 1, 1)", pid);
        mockMvc.perform(delete("/api/basic/products/" + pid).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该商品已被库存或业务单据引用，无法删除"));
    }

    @Test
    void customerAndSupplierCrudAndUniqueCode() throws Exception {
        String token = admin();
        String c1 = objectMapper.writeValueAsString(Map.of("code", "IT-CUS-1", "name", "测试客户", "contact", "张三",
                "phone", "13800000000", "initReceivable", 100.5, "status", 1));
        MvcResult r = mockMvc.perform(post("/api/basic/customers").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(c1))
                .andExpect(status().isOk()).andReturn();
        long cid = json(r).path("data").asLong();
        // 唯一 code
        String cDup = objectMapper.writeValueAsString(Map.of("code", "IT-CUS-1", "name", "重复客户"));
        mockMvc.perform(post("/api/basic/customers").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(cDup))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("客户编码已存在"));
        // 列表/详情/修改/options/状态
        mockMvc.perform(get("/api/basic/customers").header("Authorization", bearer(token)).param("keyword", "IT-CUS-1"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].initReceivable").value(100.5));
        String cUpd = objectMapper.writeValueAsString(Map.of("code", "IT-CUS-1", "name", "测试客户改名", "status", 1));
        mockMvc.perform(put("/api/basic/customers/" + cid).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(cUpd))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/customers/" + cid).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.name").value("测试客户改名"));
        mockMvc.perform(get("/api/basic/customers/options").header("Authorization", bearer(token)).param("keyword", "IT-CUS-1"))
                .andExpect(jsonPath("$.data.length()").value(1));
        mockMvc.perform(put("/api/basic/customers/" + cid + "/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/customers/options").header("Authorization", bearer(token)).param("keyword", "IT-CUS-1"))
                .andExpect(jsonPath("$.data.length()").value(0));
        // 客户被引用不可删
        jdbcTemplate.update("UPDATE bas_customer SET status=1 WHERE id=?", cid);
        jdbcTemplate.update("INSERT INTO sal_order (order_no, customer_id, warehouse_id, order_date, total_qty, total_amount, status) "
                + "VALUES ('IT-XS-REF', ?, 1, '2026-12-01', 1, 1, 1)", cid);
        mockMvc.perform(delete("/api/basic/customers/" + cid).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该客户已被业务单据引用，无法删除"));

        // 供应商
        String s1 = objectMapper.writeValueAsString(Map.of("code", "IT-SUP-1", "name", "测试供应商", "initPayable", 50, "status", 1));
        long sid = json(mockMvc.perform(post("/api/basic/suppliers").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(s1)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        String sDup = objectMapper.writeValueAsString(Map.of("code", "IT-SUP-1", "name", "重复供应商"));
        mockMvc.perform(post("/api/basic/suppliers").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(sDup))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("供应商编码已存在"));
        mockMvc.perform(get("/api/basic/suppliers").header("Authorization", bearer(token)).param("keyword", "IT-SUP-1"))
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/basic/suppliers/options").header("Authorization", bearer(token)).param("keyword", "IT-SUP-1"))
                .andExpect(jsonPath("$.data.length()").value(1));
        jdbcTemplate.update("INSERT INTO pur_order (order_no, supplier_id, warehouse_id, order_date, total_qty, total_amount, status) "
                + "VALUES ('IT-CG-REF', ?, 1, '2026-12-01', 1, 1, 1)", sid);
        mockMvc.perform(delete("/api/basic/suppliers/" + sid).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该供应商已被业务单据引用，无法删除"));
    }

    @Test
    void warehouseCrudDefaultUniqueAndCacheEviction() throws Exception {
        String token = admin();
        // 预热缓存
        mockMvc.perform(get("/api/basic/warehouses/options").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        assertThat(redisService.hasKey(CacheKeys.warehouses())).isTrue();
        // 新增默认仓库 → 原默认置 0，且缓存被删
        String w1 = objectMapper.writeValueAsString(Map.of("code", "IT-WH-1", "name", "测试仓", "isDefault", 1, "status", 1));
        long wid = json(mockMvc.perform(post("/api/basic/warehouses").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(w1)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        assertThat(redisService.hasKey(CacheKeys.warehouses())).isFalse();
        // 默认标记唯一
        mockMvc.perform(get("/api/basic/warehouses").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].isDefault").value(1))
                .andExpect(jsonPath("$.data[0].code").value("IT-WH-1"));
        Integer defaults = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bas_warehouse WHERE is_default=1 AND deleted=0", Integer.class);
        assertThat(defaults).isEqualTo(1);
        // 唯一 code
        String dup = objectMapper.writeValueAsString(Map.of("code", "IT-WH-1", "name", "重复仓"));
        mockMvc.perform(post("/api/basic/warehouses").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(dup))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("仓库编码已存在"));
        // 修改
        String wUpd = objectMapper.writeValueAsString(Map.of("code", "IT-WH-1", "name", "测试仓改名", "isDefault", 1, "status", 1));
        mockMvc.perform(put("/api/basic/warehouses/" + wid).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(wUpd))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/basic/warehouses/" + wid).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.name").value("测试仓改名"));
        // 被库存引用不可删
        jdbcTemplate.update("INSERT INTO inv_stock (warehouse_id, product_id, quantity, avg_cost) VALUES (?, 9003, 1, 1)", wid);
        mockMvc.perform(delete("/api/basic/warehouses/" + wid).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("该仓库已被业务单据或库存引用，无法删除"));
        // 默认仓库不可删：新建一个无引用的默认仓库
        String w2 = objectMapper.writeValueAsString(Map.of("code", "IT-WH-2", "name", "默认仓2", "isDefault", 1, "status", 1));
        long wid2 = json(mockMvc.perform(post("/api/basic/warehouses").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(w2)).andExpect(status().isOk()).andReturn()).path("data").asLong();
        mockMvc.perform(delete("/api/basic/warehouses/" + wid2).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("默认仓库不能删除"));
    }

    @Test
    void permissionsForBasicResources() throws Exception {
        String sales = login("sales", "123456");
        String warehouse = login("warehouse", "123456");
        // SALES 新增商品 → 403
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productBody("IT-SKU-PERM", "权限商品", null, 1))))
                .andExpect(status().isForbidden());
        // WAREHOUSE 读商品列表 → 200
        mockMvc.perform(get("/api/basic/products").header("Authorization", bearer(warehouse)))
                .andExpect(status().isOk());
        // 无 token → 401
        mockMvc.perform(get("/api/basic/products")).andExpect(status().isUnauthorized());
        // SALES 读基础资料列表 → 200
        mockMvc.perform(get("/api/basic/customers").header("Authorization", bearer(sales)))
                .andExpect(status().isOk());
    }
}
