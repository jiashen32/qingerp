package com.lighterp.module.finance;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 收付款记录查询集成测试：数据范围按角色强制过滤（SALES 仅收款 / PURCHASER 仅付款 / 其余全部）、
 * 传 type 被强制覆盖、越权详情 403、无权限 403、条件筛选与关键字转义。
 */
@Transactional
class FinancePaymentIT extends ErpBaseIT {

    private long supplier;
    private long customer;
    private long warehouse;
    private long product;
    private long receiptId;
    private long paymentId;

    private void seed(String token) throws Exception {
        supplier = createSupplier(token, uniq("FSUP"), "财务测试供应商");
        customer = createCustomer(token, uniq("FCUS"), "财务测试客户");
        warehouse = createWarehouse(token, uniq("FWH"), "财务测试仓");
        product = createProduct(token, uniq("FSKU"), "财务测试商品", "10", "15", "0", "0");

        // 采购入库 10 件 @ 10 → 审核 → 付款 40
        Map<String, Object> po = new LinkedHashMap<>();
        po.put("supplierId", supplier);
        po.put("warehouseId", warehouse);
        po.put("orderDate", java.time.LocalDate.now().toString());
        Map<String, Object> pit = new LinkedHashMap<>();
        pit.put("productId", product);
        pit.put("qty", new BigDecimal("10"));
        pit.put("price", new BigDecimal("10"));
        po.put("items", List.of(pit));
        long purId = postOk(token, "/api/purchase/orders", po).asLong();
        postOk(token, "/api/purchase/orders/" + purId + "/audit", "");
        paymentId = postOk(token, "/api/purchase/orders/" + purId + "/payments",
                Map.of("amount", 40, "method", 2, "remark", "首付款")).asLong();

        // 销售出库 5 件 @ 15 → 审核 → 收款 30
        Map<String, Object> so = new LinkedHashMap<>();
        so.put("customerId", customer);
        so.put("warehouseId", warehouse);
        so.put("orderDate", java.time.LocalDate.now().toString());
        Map<String, Object> sit = new LinkedHashMap<>();
        sit.put("productId", product);
        sit.put("qty", new BigDecimal("5"));
        sit.put("price", new BigDecimal("15"));
        so.put("items", List.of(sit));
        long salId = postOk(token, "/api/sales/orders", so).asLong();
        postOk(token, "/api/sales/orders/" + salId + "/audit", "");
        receiptId = postOk(token, "/api/sales/orders/" + salId + "/receipts",
                Map.of("amount", 30, "method", 3, "remark", "部分收款")).asLong();
    }

    private JsonNode findInList(JsonNode list, long id) {
        for (JsonNode n : list) {
            if (n.path("id").asLong() == id) {
                return n;
            }
        }
        return null;
    }

    @Test
    void roleBasedDataScopeIsEnforcedServerSide() throws Exception {
        String admin = admin();
        seed(admin);
        String sales = login("sales", "123456");
        String purchaser = login("purchaser", "123456");
        String warehouseTok = login("warehouse", "123456");
        String boss = login("boss", "123456");

        // SALES：只看到收款记录（type=1），看不到付款记录
        JsonNode salesPage = getOk(sales, "/api/finance/payments?pageSize=50&keyword=财务测试");
        assertThat(findInList(salesPage.path("list"), receiptId)).isNotNull();
        assertThat(findInList(salesPage.path("list"), paymentId)).isNull();
        for (JsonNode n : salesPage.path("list")) {
            assertThat(n.path("type").asInt()).isEqualTo(1);
        }
        // SALES 传 type=2 仍被强制覆盖为收款
        JsonNode salesForced = getOk(sales, "/api/finance/payments?type=2&pageSize=50&keyword=财务测试");
        assertThat(findInList(salesForced.path("list"), receiptId)).isNotNull();
        assertThat(findInList(salesForced.path("list"), paymentId)).isNull();
        for (JsonNode n : salesForced.path("list")) {
            assertThat(n.path("type").asInt()).isEqualTo(1);
        }

        // PURCHASER：只看到付款记录（type=2）
        JsonNode purPage = getOk(purchaser, "/api/finance/payments?pageSize=50&keyword=财务测试");
        assertThat(findInList(purPage.path("list"), paymentId)).isNotNull();
        assertThat(findInList(purPage.path("list"), receiptId)).isNull();
        for (JsonNode n : purPage.path("list")) {
            assertThat(n.path("type").asInt()).isEqualTo(2);
        }
        // PURCHASER 传 type=1 仍被强制覆盖为付款
        JsonNode purForced = getOk(purchaser, "/api/finance/payments?type=1&pageSize=50&keyword=财务测试");
        assertThat(findInList(purForced.path("list"), paymentId)).isNotNull();
        assertThat(findInList(purForced.path("list"), receiptId)).isNull();

        // ADMIN / WAREHOUSE / BOSS：看到全部（收款 + 付款）
        for (String t : new String[]{admin, warehouseTok, boss}) {
            JsonNode all = getOk(t, "/api/finance/payments?pageSize=50&keyword=财务测试");
            assertThat(findInList(all.path("list"), receiptId)).as("应看到收款记录").isNotNull();
            assertThat(findInList(all.path("list"), paymentId)).as("应看到付款记录").isNotNull();
        }
        // ADMIN 可按 type 筛选
        JsonNode adminType1 = getOk(admin, "/api/finance/payments?type=1&pageSize=50&keyword=财务测试");
        assertThat(findInList(adminType1.path("list"), receiptId)).isNotNull();
        assertThat(findInList(adminType1.path("list"), paymentId)).isNull();
        JsonNode adminType2 = getOk(admin, "/api/finance/payments?type=2&pageSize=50&keyword=财务测试");
        assertThat(findInList(adminType2.path("list"), paymentId)).isNotNull();
        assertThat(findInList(adminType2.path("list"), receiptId)).isNull();

        // 详情：同类型可见（SALES 看收款 → 200），越权类型 → 403（SALES 看付款、PURCHASER 看收款）
        JsonNode receiptDetail = getOk(sales, "/api/finance/payments/" + receiptId);
        assertThat(receiptDetail.path("type").asInt()).isEqualTo(1);
        assertThat(receiptDetail.path("typeName").asText()).isEqualTo("收款");
        assertThat(receiptDetail.path("methodName").asText()).isEqualTo("微信");
        assertThat(receiptDetail.path("partnerId").asLong()).isEqualTo(customer);
        assertThat(receiptDetail.path("partnerName").asText()).isEqualTo("财务测试客户");
        assertThat(receiptDetail.path("amount").decimalValue()).isEqualByComparingTo("30.00");
        assertThat(receiptDetail.path("paymentNo").asText()).startsWith("SK");
        assertThat(receiptDetail.path("payDate").asText()).isNotBlank();
        assertThat(receiptDetail.path("createByName").asText()).isNotBlank();
        JsonNode paymentDetail = getOk(purchaser, "/api/finance/payments/" + paymentId);
        assertThat(paymentDetail.path("type").asInt()).isEqualTo(2);
        assertThat(paymentDetail.path("typeName").asText()).isEqualTo("付款");
        assertThat(paymentDetail.path("methodName").asText()).isEqualTo("银行转账");
        assertThat(paymentDetail.path("partnerId").asLong()).isEqualTo(supplier);
        assertThat(paymentDetail.path("paymentNo").asText()).startsWith("FK");
        mockMvc.perform(authGet("/api/finance/payments/" + paymentId, sales))
                .andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/finance/payments/" + receiptId, purchaser))
                .andExpect(status().isForbidden());
        // ADMIN 可看任意类型
        mockMvc.perform(authGet("/api/finance/payments/" + paymentId, admin)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/finance/payments/" + receiptId, admin)).andExpect(status().isOk());
        // 不存在 → 404
        mockMvc.perform(authGet("/api/finance/payments/999999999", admin)).andExpect(status().isNotFound());
    }

    @Test
    void filtersKeywordDateAndPagination() throws Exception {
        String admin = admin();
        seed(admin);
        // 关键字匹配单号/关联单号/往来方名称
        JsonNode byPartner = getOk(admin, "/api/finance/payments?keyword=财务测试客户");
        assertThat(byPartner.path("total").asInt()).isEqualTo(1);
        assertThat(byPartner.path("list").get(0).path("id").asLong()).isEqualTo(receiptId);
        JsonNode byNo = getOk(admin, "/api/finance/payments?keyword=SK" + java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.BASIC_ISO_DATE));
        assertThat(byNo.path("total").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(findInList(byNo.path("list"), receiptId)).isNotNull();
        // 日期：今天在范围内；昨天之前无记录
        String today = java.time.LocalDate.now().toString();
        String yesterday = java.time.LocalDate.now().minusDays(1).toString();
        JsonNode inRange = getOk(admin, "/api/finance/payments?beginDate=" + today + "&endDate=" + today
                + "&keyword=财务测试");
        assertThat(inRange.path("total").asInt()).isEqualTo(2);
        JsonNode outRange = getOk(admin, "/api/finance/payments?endDate=" + yesterday + "&keyword=财务测试");
        assertThat(outRange.path("total").asInt()).isZero();
        // 关键字通配符转义：% 不应匹配全部
        JsonNode wildcard = getOk(admin, "/api/finance/payments?keyword=%25");
        assertThat(wildcard.path("total").asInt()).isZero();
        // 分页：pageSize=1 → 1 条
        mockMvc.perform(authGet("/api/finance/payments?keyword=财务测试&pageNum=1&pageSize=1", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list.length()").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.pageNum").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(1));
        // 非法日期 → 400
        MvcResult badDate = mockMvc.perform(authGet("/api/finance/payments?beginDate=not-a-date", admin)).andReturn();
        assertThat(badDate.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void withoutPermissionIsForbidden() throws Exception {
        String admin = admin();
        seed(admin);
        // 自定义角色：只授予「收付款记录」菜单本身以外的一个权限（如 basic:product:list），不含 finance:payment:list
        // 直接查库造角色/用户（测试事务内回滚）
        jdbcTemplate.update("INSERT INTO sys_role (role_name, role_code, sort, status) VALUES ('财务无权角色', ?, 98, 1)",
                uniq("NOFIN"));
        Long roleId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbcTemplate.update("INSERT INTO sys_user (username, password, nickname, status, deleted) "
                + "SELECT ?, password, '无权用户', 1, 0 FROM sys_user WHERE id = 2", uniq("nofin"));
        Long userId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", userId, roleId);
        String username = jdbcTemplate.queryForObject("SELECT username FROM sys_user WHERE id = ?", String.class, userId);
        String token = login(username, "123456");
        // 无 finance:payment:list → 列表 403；无 finance:payment:query → 详情 403
        mockMvc.perform(get("/api/finance/payments").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/finance/payments/" + receiptId, token))
                .andExpect(status().isForbidden());
        // 未登录 → 401
        mockMvc.perform(get("/api/finance/payments")).andExpect(status().isUnauthorized());
    }
}
