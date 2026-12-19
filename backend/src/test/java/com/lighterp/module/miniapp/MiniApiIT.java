package com.lighterp.module.miniapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 小程序业务接口集成测试（非事务，验证真实提交与回滚）：
 * 首页数据、库存查询/条码/详情、扫码出入库、移动开单、库存不足拒绝且不生成单据、防重复提交、
 * 单据列表/详情/作废、盘点创建→录实盘→审核、经营简报数值、下拉选项仅启用项。
 */
class MiniApiIT extends ErpBaseIT {

    private String kw;
    private String warehouseName;
    private String supplierName;
    private String customerName;
    private long warehouseId;
    private long supplierId;
    private long customerId;
    private long firstProduct;
    private final List<Long> productIds = new ArrayList<>();
    private final List<Long> extraCustomerIds = new ArrayList<>();
    private final List<Long> extraSupplierIds = new ArrayList<>();
    private final List<Long> extraWarehouseIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        cleanupErpData(warehouseId > 0 ? warehouseId : null, productIds,
                customerId > 0 ? customerId : null, supplierId > 0 ? supplierId : null);
        for (Long cid : extraCustomerIds) {
            cleanupErpData(null, null, cid, null);
        }
        for (Long sid : extraSupplierIds) {
            cleanupErpData(null, null, null, sid);
        }
        for (Long wid : extraWarehouseIds) {
            cleanupErpData(wid, null, null, null);
        }
        clearRepeat();
        redisService.deleteQuietly(CacheKeys.brief(), CacheKeys.dashboard(), CacheKeys.warehouses(),
                CacheKeys.loginRate("127.0.0.1"), CacheKeys.loginFail("warehouse"),
                CacheKeys.loginFail("sales"), CacheKeys.loginFail("boss"));
    }

    // ---------------- 造数与请求助手 ----------------

    private void seed() throws Exception {
        String admin = admin();
        kw = uniq("MA");
        warehouseName = "小程序测试仓";
        supplierName = "小程序供应商" + kw;
        customerName = "小程序客户" + kw;
        warehouseId = createWarehouse(admin, uniq("MW"), warehouseName);
        supplierId = createSupplier(admin, uniq("MS"), supplierName);
        customerId = createCustomer(admin, uniq("MC"), customerName);
        firstProduct = createProduct(admin, uniq("MSKU-A"), kw + "商品A", "10", "15", "0", "0");
        productIds.add(firstProduct);
    }

    private Map<String, Object> item(long productId, String qty, String price) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("productId", productId);
        it.put("qty", new BigDecimal(qty));
        it.put("price", new BigDecimal(price));
        return it;
    }

    @SafeVarargs
    private Map<String, Object> scanBody(long spId, long whId, Map<String, Object>... items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("supplierId", spId);
        m.put("warehouseId", whId);
        m.put("remark", "小程序扫码入库");
        m.put("items", List.of(items));
        return m;
    }

    @SafeVarargs
    private Map<String, Object> saleBody(long cusId, long whId, Map<String, Object>... items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerId", cusId);
        m.put("warehouseId", whId);
        m.put("remark", "小程序扫码出库");
        m.put("items", List.of(items));
        return m;
    }

    private JsonNode findByNo(JsonNode list, String no) {
        if (list == null || !list.isArray()) {
            return null;
        }
        for (JsonNode n : list) {
            if (no.equals(n.path("no").asText())) {
                return n;
            }
        }
        return null;
    }

    private boolean containsId(JsonNode arr, long id) {
        if (arr == null || !arr.isArray()) {
            return false;
        }
        for (JsonNode n : arr) {
            if (n.path("id").asLong() == id) {
                return true;
            }
        }
        return false;
    }

    // ---------------- 用例 ----------------

    @Test
    void homeFieldsStocksBarcodeAndProductDetail() throws Exception {
        String admin = admin();
        kw = uniq("MK");
        warehouseId = createWarehouse(admin, uniq("MW"), "首页测试仓");
        supplierId = createSupplier(admin, uniq("MS"), "首页测试供应商" + kw);
        customerId = createCustomer(admin, uniq("MC"), "首页测试客户" + kw);
        String barcode = uniq("BC");
        long pid = createProductWithBarcode(admin, uniq("MSKU"), kw + "库存商品", barcode);
        productIds.add(pid);
        String boss = loginMini("boss", "123456");
        String wh = loginMini("warehouse", "123456");

        // 首页字段（基线）
        JsonNode homeBefore = getOk(boss, "/api/mini/home");
        for (String f : List.of("todaySales", "todayPurchase", "todaySalesCount", "todayPurchaseCount",
                "warningCount", "stockValue")) {
            assertThat(homeBefore.has(f)).as("首页字段 " + f).isTrue();
            assertThat(homeBefore.path(f).isNumber()).as("首页字段 " + f + " 为数字").isTrue();
        }
        assertThat(homeBefore.path("weekTrend").size()).isEqualTo(7);
        assertThat(homeBefore.path("weekTrend").get(6).path("date").asText()).isEqualTo(LocalDate.now().toString());

        // 扫码入库 10 件 @ 10
        JsonNode scanIn = postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(pid, "10", "10")));
        long purId = scanIn.path("id").asLong();
        String orderNo = scanIn.path("orderNo").asText();
        assertThat(purId).isPositive();
        assertThat(orderNo).startsWith("CG");
        assertThat(stockQty(warehouseId, pid)).isEqualByComparingTo("10");
        assertThat(stockAvg(warehouseId, pid)).isEqualByComparingTo("10.0000");
        Map<String, Object> purRow = jdbcTemplate.queryForMap(
                "SELECT order_no, status, handler_id, total_amount FROM pur_order WHERE id = ?", purId);
        assertThat(((Number) purRow.get("status")).intValue()).isEqualTo(1);
        assertThat(((Number) purRow.get("handler_id")).longValue()).isEqualTo(4L);
        assertThat(purRow.get("order_no")).isEqualTo(orderNo);
        assertThat((BigDecimal) purRow.get("total_amount")).isEqualByComparingTo("100.00");

        // 首页增量：今日采购额 +100，今日采购笔数 +1
        JsonNode homeAfter = getOk(boss, "/api/mini/home");
        assertThat(homeAfter.path("todayPurchase").decimalValue()
                .subtract(homeBefore.path("todayPurchase").decimalValue())).isEqualByComparingTo("100");
        assertThat(homeAfter.path("todayPurchaseCount").asLong()
                - homeBefore.path("todayPurchaseCount").asLong()).isEqualTo(1);
        assertThat(homeAfter.path("stockValue").decimalValue()
                .subtract(homeBefore.path("stockValue").decimalValue())).isEqualByComparingTo("100");

        // 库存分页按关键字
        JsonNode stocks = getOk(wh, "/api/mini/stocks?keyword=" + kw + "&pageNum=1&pageSize=10");
        assertThat(stocks.path("total").asInt()).isGreaterThanOrEqualTo(1);
        JsonNode stockRow = null;
        for (JsonNode r : stocks.path("list")) {
            if (r.path("productId").asLong() == pid) {
                stockRow = r;
            }
        }
        assertThat(stockRow).isNotNull();
        assertThat(stockRow.path("warehouseId").asLong()).isEqualTo(warehouseId);
        assertThat(stockRow.path("quantity").decimalValue()).isEqualByComparingTo("10");
        assertThat(stockRow.path("avgCost").decimalValue()).isEqualByComparingTo("10");
        // 通配符转义：% 不应匹配全部
        assertThat(getOk(wh, "/api/mini/stocks?keyword=%25").path("total").asInt()).isZero();

        // 商品库存详情：各仓库存 + 最近流水
        JsonNode detail = getOk(wh, "/api/mini/stocks/" + pid);
        assertThat(detail.path("productId").asLong()).isEqualTo(pid);
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(detail.path("stocks").size()).isEqualTo(1);
        assertThat(detail.path("stocks").get(0).path("warehouseId").asLong()).isEqualTo(warehouseId);
        assertThat(detail.path("flows").size()).isEqualTo(1);
        assertThat(detail.path("flows").get(0).path("bizNo").asText()).isEqualTo(orderNo);
        assertThat(detail.path("flows").get(0).path("direction").asInt()).isEqualTo(1);

        // 条码查商品
        JsonNode byBarcode = getOk(wh, "/api/mini/stocks/barcode/" + barcode);
        assertThat(byBarcode.path("id").asLong()).isEqualTo(pid);
        assertThat(byBarcode.path("name").asText()).isEqualTo(kw + "库存商品");
        // 条码不存在 → 404
        mockMvc.perform(authGet("/api/mini/stocks/barcode/NO-SUCH-" + uniq("X"), wh))
                .andExpect(status().isNotFound());
        // 商品不存在 → 404
        mockMvc.perform(authGet("/api/mini/stocks/99999999", wh))
                .andExpect(status().isNotFound());
    }

    @Test
    void saleOrderAndScanOutCreateEffectiveOrders() throws Exception {
        seed();
        String wh = loginMini("warehouse", "123456");
        String sales = loginMini("sales", "123456");
        postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(firstProduct, "10", "10")));
        JsonNode before = getOk(sales, "/api/mini/home");

        // 移动开单（SALES）：卖 2 件 @15 → 30
        JsonNode sale = postOk(sales, "/api/mini/sale-orders",
                saleBody(customerId, warehouseId, item(firstProduct, "2", "15")));
        long salId = sale.path("id").asLong();
        assertThat(salId).isPositive();
        assertThat(sale.path("orderNo").asText()).startsWith("XS");
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("8");
        Map<String, Object> salRow = jdbcTemplate.queryForMap(
                "SELECT order_no, status, salesperson_id, total_amount FROM sal_order WHERE id = ?", salId);
        assertThat(((Number) salRow.get("status")).intValue()).isEqualTo(1);
        assertThat(((Number) salRow.get("salesperson_id")).longValue()).isEqualTo(3L);
        assertThat((BigDecimal) salRow.get("total_amount")).isEqualByComparingTo("30.00");

        JsonNode after = getOk(sales, "/api/mini/home");
        assertThat(after.path("todaySales").decimalValue()
                .subtract(before.path("todaySales").decimalValue())).isEqualByComparingTo("30");
        assertThat(after.path("todaySalesCount").asLong() - before.path("todaySalesCount").asLong()).isEqualTo(1);

        // 扫码出库（WAREHOUSE）：再卖 1 件 @15
        JsonNode out = postOk(wh, "/api/mini/scan/out",
                saleBody(customerId, warehouseId, item(firstProduct, "1", "15")));
        assertThat(out.path("orderNo").asText()).startsWith("XS");
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("7");
    }

    @Test
    void insufficientStockRejectsWithoutCreatingOrder() throws Exception {
        seed();
        String wh = loginMini("warehouse", "123456");
        String sales = loginMini("sales", "123456");
        postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(firstProduct, "3", "10")));
        int flowsBefore = flowCount(warehouseId, firstProduct);

        // scan/out 库存不足 → 400 含商品名，不生成单据、不写流水、库存不变
        MvcResult r1 = postRaw(wh, "/api/mini/scan/out",
                saleBody(customerId, warehouseId, item(firstProduct, "5", "15")));
        assertThat(r1.getResponse().getStatus()).isEqualTo(400);
        String msg1 = json(r1).path("msg").asText();
        assertThat(msg1).contains(kw + "商品A").contains("库存不足");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sal_order WHERE customer_id = ?", Integer.class, customerId)).isZero();
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("3");
        assertThat(flowCount(warehouseId, firstProduct)).isEqualTo(flowsBefore);

        // sale-orders 同样库存不足 → 400 含商品名，无单据生成
        MvcResult r2 = postRaw(sales, "/api/mini/sale-orders",
                saleBody(customerId, warehouseId, item(firstProduct, "5", "15")));
        assertThat(r2.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(r2).path("msg").asText()).contains(kw + "商品A").contains("库存不足");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sal_order WHERE customer_id = ?", Integer.class, customerId)).isZero();
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("3");
    }

    @Test
    void duplicateSubmitWithinTwoSecondsReturns409() throws Exception {
        seed();
        String wh = loginMini("warehouse", "123456");
        String body = jsonOf(scanBody(supplierId, warehouseId, item(firstProduct, "4", "10")));
        clearRepeat();
        MvcResult first = mockMvc.perform(post("/api/mini/scan/in").header("Authorization", bearer(wh))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        MvcResult second = mockMvc.perform(post("/api/mini/scan/in").header("Authorization", bearer(wh))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        assertThat(second.getResponse().getStatus()).isEqualTo(409);
        assertThat(json(second).path("msg").asText()).isEqualTo("请勿重复提交");
        // 只有第一次生效
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("4");
    }

    @Test
    void ordersPageDetailAndVoidPurchaseOrder() throws Exception {
        seed();
        String admin = admin();
        String wh = loginMini("warehouse", "123456");
        String sales = loginMini("sales", "123456");
        long pA = firstProduct;
        long pB = createProduct(admin, uniq("MSKU-B"), kw + "商品B", "20", "30", "0", "0");
        productIds.add(pB);

        JsonNode inA = postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(pA, "10", "10")));
        long purId = inA.path("id").asLong();
        String purNo = inA.path("orderNo").asText();
        postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(pB, "5", "20")));
        JsonNode so = postOk(sales, "/api/mini/sale-orders", saleBody(customerId, warehouseId, item(pB, "2", "30")));
        long salId = so.path("id").asLong();
        String salNo = so.path("orderNo").asText();

        // 采购分组列表
        JsonNode purPage = getOk(wh, "/api/mini/orders?bizGroup=purchase&pageNum=1&pageSize=50");
        assertThat(purPage.path("pageNum").asInt()).isEqualTo(1);
        assertThat(purPage.path("total").asLong()).isGreaterThanOrEqualTo(1);
        JsonNode rowPur = findByNo(purPage.path("list"), purNo);
        assertThat(rowPur).isNotNull();
        assertThat(rowPur.path("id").asLong()).isEqualTo(purId);
        assertThat(rowPur.path("group").asText()).isEqualTo("purchase");
        assertThat(rowPur.path("bizGroup").asText()).isEqualTo("purchase");
        assertThat(rowPur.path("typeName").asText()).isEqualTo("采购入库");
        assertThat(rowPur.path("partnerName").asText()).isEqualTo(supplierName);
        assertThat(rowPur.path("amount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(rowPur.path("status").asInt()).isEqualTo(1);
        assertThat(rowPur.path("statusName").asText()).isEqualTo("已入库");

        // 销售分组列表（状态筛选 1=已生效）
        JsonNode salesPage = getOk(wh, "/api/mini/orders?bizGroup=sales&status=1&pageNum=1&pageSize=50");
        JsonNode rowSal = findByNo(salesPage.path("list"), salNo);
        assertThat(rowSal).isNotNull();
        assertThat(rowSal.path("group").asText()).isEqualTo("sales");
        assertThat(rowSal.path("typeName").asText()).isEqualTo("销售出库");
        assertThat(rowSal.path("partnerName").asText()).isEqualTo(customerName);
        assertThat(rowSal.path("amount").decimalValue()).isEqualByComparingTo("60.00");
        assertThat(rowSal.path("statusName").asText()).isEqualTo("已出库");
        // 状态过滤：status=0 不含已生效单
        JsonNode draftPage = getOk(wh, "/api/mini/orders?bizGroup=sales&status=0&pageNum=1&pageSize=50");
        assertThat(findByNo(draftPage.path("list"), salNo)).isNull();

        // 详情：sales / purchase
        JsonNode dSal = getOk(wh, "/api/mini/orders/sales/" + salId);
        assertThat(dSal.path("orderNo").asText()).isEqualTo(salNo);
        assertThat(dSal.path("customerName").asText()).isEqualTo(customerName);
        assertThat(dSal.path("statusName").asText()).isEqualTo("已出库");
        assertThat(dSal.path("items").size()).isEqualTo(1);
        assertThat(dSal.path("items").get(0).path("productName").asText()).isEqualTo(kw + "商品B");
        JsonNode dPur = getOk(wh, "/api/mini/orders/purchase/" + purId);
        assertThat(dPur.path("orderNo").asText()).isEqualTo(purNo);
        assertThat(dPur.path("supplierName").asText()).isEqualTo(supplierName);
        assertThat(dPur.path("items").size()).isEqualTo(1);
        assertThat(dPur.path("items").get(0).path("productName").asText()).isEqualTo(kw + "商品A");
        // 未知分组 → 400
        mockMvc.perform(authGet("/api/mini/orders/nope/" + purId, wh)).andExpect(status().isBadRequest());

        // 作废采购单 → 200 且库存回冲、状态已作废
        clearRepeat();
        mockMvc.perform(post("/api/mini/orders/purchase/" + purId + "/void").header("Authorization", bearer(wh)))
                .andExpect(status().isOk());
        assertThat(stockQty(warehouseId, pA)).isEqualByComparingTo("0");
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM pur_order WHERE id = ?", Integer.class, purId);
        assertThat(status).isEqualTo(2);
        JsonNode voided = findByNo(getOk(wh, "/api/mini/orders?bizGroup=purchase&status=2&pageNum=1&pageSize=50")
                .path("list"), purNo);
        assertThat(voided).isNotNull();
        assertThat(voided.path("statusName").asText()).isEqualTo("已作废");
    }

    @Test
    void checkCreateListDetailSaveItemsAudit() throws Exception {
        seed();
        String wh = loginMini("warehouse", "123456");
        postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(firstProduct, "10", "10")));

        // 创建盘点单
        JsonNode created = postOk(wh, "/api/mini/checks", Map.of("warehouseId", warehouseId));
        long checkId = created.asLong();
        assertThat(checkId).isPositive();
        // 同仓库已有草稿 → 400
        MvcResult dup = postRaw(wh, "/api/mini/checks", Map.of("warehouseId", warehouseId));
        assertThat(dup.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(dup).path("msg").asText()).contains("未完成的盘点单");
        // 列表
        JsonNode page = getOk(wh, "/api/mini/checks?warehouseId=" + warehouseId + "&pageNum=1&pageSize=10");
        assertThat(page.path("total").asInt()).isEqualTo(1);
        JsonNode row = page.path("list").get(0);
        assertThat(row.path("id").asLong()).isEqualTo(checkId);
        assertThat(row.path("checkNo").asText()).startsWith("PD");
        assertThat(row.path("status").asInt()).isZero();
        assertThat(row.path("itemCount").asInt()).isEqualTo(1);
        assertThat(row.path("warehouseName").asText()).isEqualTo("小程序测试仓");
        // 详情
        JsonNode detail = getOk(wh, "/api/mini/checks/" + checkId);
        assertThat(detail.path("items").size()).isEqualTo(1);
        JsonNode it = detail.path("items").get(0);
        long itemId = it.path("id").asLong();
        assertThat(it.path("productId").asLong()).isEqualTo(firstProduct);
        assertThat(it.path("productName").asText()).isEqualTo(kw + "商品A");
        assertThat(it.path("bookQty").decimalValue()).isEqualByComparingTo("10");
        // 保存实盘 7
        Map<String, Object> saveRow = new LinkedHashMap<>();
        saveRow.put("id", itemId);
        saveRow.put("actualQty", new BigDecimal("7"));
        putOk(wh, "/api/mini/checks/" + checkId + "/items", Map.of("items", List.of(saveRow)));
        JsonNode afterSave = getOk(wh, "/api/mini/checks/" + checkId);
        assertThat(afterSave.path("items").get(0).path("actualQty").decimalValue()).isEqualByComparingTo("7");
        // 审核 → 盘亏 3，库存 7
        clearRepeat();
        mockMvc.perform(post("/api/mini/checks/" + checkId + "/audit").header("Authorization", bearer(wh)))
                .andExpect(status().isOk());
        JsonNode audited = getOk(wh, "/api/mini/checks/" + checkId);
        assertThat(audited.path("status").asInt()).isEqualTo(1);
        assertThat(audited.path("statusName").asText()).isEqualTo("已审核");
        assertThat(audited.path("items").get(0).path("diffQty").decimalValue()).isEqualByComparingTo("-3");
        assertThat(stockQty(warehouseId, firstProduct)).isEqualByComparingTo("7");
    }

    @Test
    void reportBriefReturnsNumericFieldsAndReflectsNewOrders() throws Exception {
        seed();
        String wh = loginMini("warehouse", "123456");
        String sales = loginMini("sales", "123456");
        String boss = loginMini("boss", "123456");
        redisService.deleteQuietly(CacheKeys.brief());
        JsonNode before = getOk(boss, "/api/mini/report/brief");

        postOk(wh, "/api/mini/scan/in", scanBody(supplierId, warehouseId, item(firstProduct, "10", "10")));
        postOk(sales, "/api/mini/sale-orders", saleBody(customerId, warehouseId, item(firstProduct, "2", "15")));

        redisService.deleteQuietly(CacheKeys.brief());
        JsonNode after = getOk(boss, "/api/mini/report/brief");
        for (String f : List.of("todaySales", "todayPurchase", "monthSales", "monthPurchase", "monthProfit",
                "stockValue", "warningCount", "receivableTotal", "payableTotal")) {
            assertThat(after.has(f)).as("简报字段 " + f).isTrue();
            assertThat(after.path(f).isNumber()).as("简报字段 " + f + " 为数字").isTrue();
        }
        assertThat(after.path("weekTrend").isArray()).isTrue();
        assertThat(after.path("weekTrend").size()).isEqualTo(7);
        assertThat(after.path("topProducts").isArray()).isTrue();

        // 增量断言：销售 +30、采购 +100、毛利 +10、应收 +30、应付 +100、库存总值 +80（入库 100 − 出库成本 20）
        assertThat(after.path("todaySales").decimalValue()
                .subtract(before.path("todaySales").decimalValue())).isEqualByComparingTo("30");
        assertThat(after.path("todayPurchase").decimalValue()
                .subtract(before.path("todayPurchase").decimalValue())).isEqualByComparingTo("100");
        assertThat(after.path("monthProfit").decimalValue()
                .subtract(before.path("monthProfit").decimalValue())).isEqualByComparingTo("10");
        assertThat(after.path("receivableTotal").decimalValue()
                .subtract(before.path("receivableTotal").decimalValue())).isEqualByComparingTo("30");
        assertThat(after.path("payableTotal").decimalValue()
                .subtract(before.path("payableTotal").decimalValue())).isEqualByComparingTo("100");
        assertThat(after.path("stockValue").decimalValue()
                .subtract(before.path("stockValue").decimalValue())).isEqualByComparingTo("80");
        assertThat(after.path("weekTrend").get(6).path("salesAmount").decimalValue())
                .isGreaterThanOrEqualTo(new BigDecimal("30"));
    }

    @Test
    void optionsOnlyReturnEnabledItems() throws Exception {
        String admin = admin();
        String kwOpt = uniq("OPT");
        String wh = loginMini("warehouse", "123456");

        long pOn = createProduct(admin, kwOpt + "-ON", kwOpt + "启用商品", "10", "20", "0", "0");
        productIds.add(pOn);
        long pOff = createProduct(admin, kwOpt + "-OFF", kwOpt + "停用商品", "10", "20", "0", "0");
        productIds.add(pOff);
        putOk(admin, "/api/basic/products/" + pOff + "/status", Map.of("status", 0));

        long sOn = createSupplier(admin, kwOpt + "-SON", kwOpt + "启用供应商");
        extraSupplierIds.add(sOn);
        long sOff = createSupplier(admin, kwOpt + "-SOFF", kwOpt + "停用供应商");
        extraSupplierIds.add(sOff);
        putOk(admin, "/api/basic/suppliers/" + sOff + "/status", Map.of("status", 0));

        long cOn = createCustomer(admin, kwOpt + "-CON", kwOpt + "启用客户");
        extraCustomerIds.add(cOn);
        long cOff = createCustomer(admin, kwOpt + "-COFF", kwOpt + "停用客户");
        extraCustomerIds.add(cOff);
        putOk(admin, "/api/basic/customers/" + cOff + "/status", Map.of("status", 0));

        long wOn = createWarehouse(admin, kwOpt + "-WON", kwOpt + "启用仓库");
        extraWarehouseIds.add(wOn);
        Map<String, Object> wm = new LinkedHashMap<>();
        wm.put("code", kwOpt + "-WOFF");
        wm.put("name", kwOpt + "停用仓库");
        wm.put("status", 0);
        wm.put("isDefault", 0);
        long wOff = postOk(admin, "/api/basic/warehouses", wm).asLong();
        extraWarehouseIds.add(wOff);

        JsonNode prods = getOk(wh, "/api/mini/options/products?keyword=" + kwOpt);
        assertThat(containsId(prods, pOn)).isTrue();
        assertThat(containsId(prods, pOff)).isFalse();
        JsonNode sups = getOk(wh, "/api/mini/options/suppliers?keyword=" + kwOpt);
        assertThat(containsId(sups, sOn)).isTrue();
        assertThat(containsId(sups, sOff)).isFalse();
        JsonNode cus = getOk(wh, "/api/mini/options/customers?keyword=" + kwOpt);
        assertThat(containsId(cus, cOn)).isTrue();
        assertThat(containsId(cus, cOff)).isFalse();
        JsonNode whs = getOk(wh, "/api/mini/options/warehouses");
        assertThat(containsId(whs, wOn)).isTrue();
        assertThat(containsId(whs, wOff)).isFalse();
        // 通配符转义：% 不匹配
        assertThat(getOk(wh, "/api/mini/options/products?keyword=%25").size()).isZero();
    }

    /** 创建带条码的商品（ErpBaseIT.createProduct 不带条码） */
    private long createProductWithBarcode(String token, String sku, String name, String barcode) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("skuNo", sku);
        m.put("name", name);
        m.put("spec", "规格");
        m.put("unit", "件");
        m.put("barcode", barcode);
        m.put("purchasePrice", new BigDecimal("10"));
        m.put("salePrice", new BigDecimal("15"));
        m.put("minStock", BigDecimal.ZERO);
        m.put("maxStock", BigDecimal.ZERO);
        m.put("status", 1);
        return postOk(token, "/api/basic/products", m).asLong();
    }
}
