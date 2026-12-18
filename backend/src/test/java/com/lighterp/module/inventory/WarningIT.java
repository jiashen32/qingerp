package com.lighterp.module.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.module.inventory.service.WarningService;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 库存预警集成测试：缺货（min_stock）与积压（max_stock）、suggestQty、按类型/仓库/关键字筛选、countWarnings、权限。
 */
@Transactional
class WarningIT extends ErpBaseIT {

    @Autowired
    private WarningService warningService;

    @Test
    void lowAndHighWarningsWithFilters() throws Exception {
        String token = admin();
        String kw = uniq("WARN");
        long wh = createWarehouse(token, uniq("WWH"), "预警测试仓");
        // P1：缺货（min 5，无库存 → suggestQty 5）
        long pLow = createProduct(token, kw + "-LOW", kw + "缺货商品", "10", "15", "5", "0");
        // P2：积压（max 10，库存 15 → suggestQty 5）
        long pHigh = createProduct(token, kw + "-HIGH", kw + "积压商品", "10", "15", "0", "10");
        // P3：正常（不设下限，max 20，库存 5 不触发任何预警）
        long pNormal = createProduct(token, kw + "-NORM", kw + "正常商品", "10", "15", "0", "20");
        stockIn(wh, pHigh, "15", "10");
        stockIn(wh, pNormal, "5", "10");
        // 记录初始缺货数（其他仓库 × 新商品也会触发缺货，按增量断言）
        long beforeCount = warningService.countWarnings();
        assertThat(beforeCount).isGreaterThanOrEqualTo(2); // 至少 仓库1、测试仓 × P1

        // type=low：仅缺货商品（P2 积压、P3 正常不在内）
        mockMvc.perform(authGet("/api/inventory/warnings?type=low&warehouseId=" + wh + "&keyword=" + kw, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].productId").value(pLow))
                .andExpect(jsonPath("$.data.list[0].productName").value(kw + "缺货商品"))
                .andExpect(jsonPath("$.data.list[0].warehouseId").value(wh))
                .andExpect(jsonPath("$.data.list[0].warehouseName").value("预警测试仓"))
                .andExpect(jsonPath("$.data.list[0].type").value("low"))
                .andExpect(jsonPath("$.data.list[0].quantity").value(0))
                .andExpect(jsonPath("$.data.list[0].minStock").value(5))
                .andExpect(jsonPath("$.data.list[0].suggestQty").value(5));
        // type=high：仅积压商品
        mockMvc.perform(authGet("/api/inventory/warnings?type=high&warehouseId=" + wh + "&keyword=" + kw, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].productId").value(pHigh))
                .andExpect(jsonPath("$.data.list[0].type").value("high"))
                .andExpect(jsonPath("$.data.list[0].suggestQty").value(5));
        // type=all（默认）：缺货 + 积压 2 条
        mockMvc.perform(authGet("/api/inventory/warnings?warehouseId=" + wh + "&keyword=" + kw, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
        // 关键字按商品名筛选
        mockMvc.perform(authGet("/api/inventory/warnings?type=all&warehouseId=" + wh + "&keyword=" + kw + "积压", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].type").value("high"));
        // 仓库无预警时不返回
        long otherWh = createWarehouse(token, uniq("WWH2"), "无预警仓");
        stockIn(otherWh, pLow, "5", "10");
        stockIn(otherWh, pNormal, "5", "10");
        stockIn(otherWh, pHigh, "5", "10");
        mockMvc.perform(authGet("/api/inventory/warnings?type=all&warehouseId=" + otherWh + "&keyword=" + kw, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        // 补货后 P1 缺货预警消失；countWarnings 相应减少
        stockIn(wh, pLow, "5", "10");
        long afterFixLow = warningService.countWarnings();
        assertThat(afterFixLow).isEqualTo(beforeCount - 1); // 测试仓 × P1 缺货消除
        mockMvc.perform(authGet("/api/inventory/warnings?type=low&warehouseId=" + wh + "&keyword=" + kw, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        // P1 在默认仓库 1 仍缺货（仓库 × 商品全组合）
        JsonNode allWh = getOk(token, "/api/inventory/warnings?type=low&keyword=" + kw);
        assertThat(allWh.path("total").asInt()).isEqualTo(1); // 仓库1 × P1
        assertThat(allWh.path("list").get(0).path("warehouseId").asLong()).isEqualTo(1L);
        assertThat(allWh.path("list").get(0).path("quantity").decimalValue()).isEqualByComparingTo("0");

        // 页面参数：pageSize=1 只返回 1 条
        mockMvc.perform(authGet("/api/inventory/warnings?type=all&keyword=" + kw + "&pageNum=1&pageSize=1", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list.length()").value(1))
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void stockPageProductDetailAndFlowFilters() throws Exception {
        String token = admin();
        String kw = uniq("STQ");
        long wh = createWarehouse(token, uniq("STQWH"), "查询测试仓");
        long p1 = createProduct(token, kw + "-A", kw + "库存商品A", "10", "15", "5", "0"); // 库存 3 → 缺货
        long p2 = createProduct(token, kw + "-B", kw + "库存商品B", "20", "30", "0", "100"); // 库存 20 → 正常
        stockIn(wh, p1, "3", "10");
        stockIn(wh, p2, "20", "12");
        // 库存分页：含名称、数量、均价、库存金额、预警标记
        mockMvc.perform(authGet("/api/inventory/stocks?warehouseId=" + wh + "&keyword=" + kw + "&pageNum=1&pageSize=10", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.list[0].productId").value(p1))
                .andExpect(jsonPath("$.data.list[0].productName").value(kw + "库存商品A"))
                .andExpect(jsonPath("$.data.list[0].warehouseName").value("查询测试仓"))
                .andExpect(jsonPath("$.data.list[0].quantity").value(3))
                .andExpect(jsonPath("$.data.list[0].avgCost").value(10.0))
                .andExpect(jsonPath("$.data.list[0].stockValue").value(30.0))
                .andExpect(jsonPath("$.data.list[0].warnType").value("low"))
                .andExpect(jsonPath("$.data.list[1].productId").value(p2))
                .andExpect(jsonPath("$.data.list[1].stockValue").value(240.0))
                .andExpect(jsonPath("$.data.list[1].warnType").value("normal"));
        // warnType=low 筛选
        mockMvc.perform(authGet("/api/inventory/stocks?warehouseId=" + wh + "&keyword=" + kw + "&warnType=low", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].productId").value(p1));
        // 关键字通配符转义：% 不应匹配
        mockMvc.perform(authGet("/api/inventory/stocks?warehouseId=" + wh + "&keyword=%25", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        // 商品库存详情：各仓库存 + 最近 10 条流水（按时间倒序）
        JsonNode detail = getOk(token, "/api/inventory/stocks/product/" + p2);
        assertThat(detail.path("productId").asLong()).isEqualTo(p2);
        assertThat(detail.path("skuNo").asText()).isEqualTo(kw + "-B");
        assertThat(detail.path("productName").asText()).isEqualTo(kw + "库存商品B");
        assertThat(detail.path("totalQty").decimalValue()).isEqualByComparingTo("20");
        assertThat(detail.path("totalValue").decimalValue()).isEqualByComparingTo("240.00");
        assertThat(detail.path("stocks").size()).isEqualTo(1);
        assertThat(detail.path("stocks").get(0).path("warehouseId").asLong()).isEqualTo(wh);
        assertThat(detail.path("stocks").get(0).path("quantity").decimalValue()).isEqualByComparingTo("20");
        assertThat(detail.path("flows").size()).isEqualTo(1);
        assertThat(detail.path("flows").get(0).path("bizTypeName").asText()).isEqualTo("采购入库");
        assertThat(detail.path("flows").get(0).path("direction").asInt()).isEqualTo(1);
        // 不存在的商品 → 空对象（200）
        JsonNode empty = getOk(token, "/api/inventory/stocks/product/999999999");
        assertThat(empty.path("productId").isNull() || empty.path("productId").isMissingNode()).isTrue();

        // 流水筛选：warehouseId / productId / bizType / 日期
        mockMvc.perform(authGet("/api/inventory/flows?warehouseId=" + wh + "&productId=" + p1
                        + "&bizType=1&beginDate=" + java.time.LocalDate.now() + "&endDate=" + java.time.LocalDate.now(), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].productId").value(p1))
                .andExpect(jsonPath("$.data.list[0].productName").value(kw + "库存商品A"))
                .andExpect(jsonPath("$.data.list[0].warehouseId").value(wh))
                .andExpect(jsonPath("$.data.list[0].bizType").value(1))
                .andExpect(jsonPath("$.data.list[0].bizTypeName").value("采购入库"))
                .andExpect(jsonPath("$.data.list[0].quantity").value(3))
                .andExpect(jsonPath("$.data.list[0].afterQty").value(3));
        // bizType 不匹配 → 0 条
        mockMvc.perform(authGet("/api/inventory/flows?warehouseId=" + wh + "&productId=" + p1 + "&bizType=3", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        // 日期范围之外 → 0 条
        mockMvc.perform(authGet("/api/inventory/flows?warehouseId=" + wh
                        + "&endDate=" + java.time.LocalDate.now().minusDays(1), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        // 权限：SALES 可读库存/流水（inventory:stock:list / inventory:flow:list），未登录 401
        String sales = login("sales", "123456");
        mockMvc.perform(authGet("/api/inventory/stocks?keyword=" + kw, sales)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/inventory/flows?warehouseId=" + wh, sales)).andExpect(status().isOk());
        mockMvc.perform(get("/api/inventory/stocks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/inventory/flows")).andExpect(status().isUnauthorized());
    }

    @Test
    void permissions() throws Exception {
        String kw = uniq("WPERM");
        long wh = createWarehouse(admin(), uniq("WPMWH"), "预警权限仓");
        createProduct(admin(), kw, kw + "权限商品", "10", "15", "3", "0");
        String sales = login("sales", "123456");
        String purchaser = login("purchaser", "123456");
        String boss = login("boss", "123456");
        for (String t : new String[]{sales, purchaser, boss}) {
            mockMvc.perform(get("/api/inventory/warnings?warehouseId=" + wh + "&keyword=" + kw)
                            .header("Authorization", bearer(t)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/inventory/warnings?warehouseId=" + wh + "&keyword=" + kw))
                .andExpect(status().isUnauthorized());
    }
}
