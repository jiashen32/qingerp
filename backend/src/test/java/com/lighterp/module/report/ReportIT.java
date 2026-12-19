package com.lighterp.module.report;

import com.alibaba.excel.EasyExcel;
import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.ErpBaseIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 报表与看板集成测试：直接插入已生效单据/退货/收付款/流水构造已知数值场景，
 * 按设计 §6.6 公式逐项核对销售报表、采购报表、毛利、进销存汇总、应收应付、看板、简报、导出与权限。
 */
@Transactional
class ReportIT extends ErpBaseIT {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @AfterEach
    void clearReportCache() {
        redisService.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }

    // ---------------- 造数助手 ----------------

    private long insert(String sql, Object... args) {
        jdbcTemplate.update(sql, args);
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private long insertCustomer(String code, String name, String initReceivable) {
        return insert("INSERT INTO bas_customer (code, name, init_receivable, status, deleted) VALUES (?, ?, ?, 1, 0)",
                code, name, new BigDecimal(initReceivable));
    }

    private long insertSupplier(String code, String name, String initPayable) {
        return insert("INSERT INTO bas_supplier (code, name, init_payable, status, deleted) VALUES (?, ?, ?, 1, 0)",
                code, name, new BigDecimal(initPayable));
    }

    private long insertWarehouse(String code, String name) {
        return insert("INSERT INTO bas_warehouse (code, name, is_default, status, deleted) VALUES (?, ?, 0, 1, 0)", code, name);
    }

    private long insertProduct(String sku, String name, String minStock) {
        return insert("INSERT INTO bas_product (sku_no, name, spec, unit, purchase_price, sale_price, min_stock, max_stock, status, deleted) "
                + "VALUES (?, ?, '规格', '件', 10, 15, ?, 0, 1, 0)", sku, name, new BigDecimal(minStock));
    }

    private long insertSaleOrder(String no, long customerId, long whId, LocalDate date, long salespersonId,
                                 String totalQty, String totalAmount, String received, int status, LocalDateTime createTime) {
        return insert("INSERT INTO sal_order (order_no, customer_id, warehouse_id, order_date, salesperson_id, total_qty, "
                        + "total_amount, received_amount, status, deleted, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)",
                no, customerId, whId, date, salespersonId, new BigDecimal(totalQty), new BigDecimal(totalAmount),
                new BigDecimal(received), status, createTime);
    }

    private long insertSaleOrderItem(long orderId, long productId, String qty, String price, String amount,
                                     String costPrice, String costAmount) {
        return insert("INSERT INTO sal_order_item (order_id, product_id, qty, price, amount, cost_price, cost_amount) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)", orderId, productId, new BigDecimal(qty), new BigDecimal(price),
                new BigDecimal(amount), costPrice == null ? null : new BigDecimal(costPrice),
                costAmount == null ? null : new BigDecimal(costAmount));
    }

    private long insertSaleReturn(String no, long sourceOrderId, long customerId, long whId, LocalDate date,
                                  long salespersonId, String totalQty, String totalAmount, int status, LocalDateTime createTime) {
        return insert("INSERT INTO sal_return (return_no, source_order_id, customer_id, warehouse_id, return_date, salesperson_id, "
                        + "total_qty, total_amount, status, deleted, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)",
                no, sourceOrderId, customerId, whId, date, salespersonId, new BigDecimal(totalQty), new BigDecimal(totalAmount),
                status, createTime);
    }

    private long insertSaleReturnItem(long returnId, long sourceItemId, long productId, String qty, String price,
                                      String amount, String costPrice, String costAmount) {
        return insert("INSERT INTO sal_return_item (return_id, source_item_id, product_id, qty, price, amount, cost_price, cost_amount) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", returnId, sourceItemId, productId, new BigDecimal(qty),
                new BigDecimal(price), new BigDecimal(amount), costPrice == null ? null : new BigDecimal(costPrice),
                costAmount == null ? null : new BigDecimal(costAmount));
    }

    private long insertPurOrder(String no, long supplierId, long whId, LocalDate date, long handlerId,
                                String totalQty, String totalAmount, String paid, int status, LocalDateTime createTime) {
        return insert("INSERT INTO pur_order (order_no, supplier_id, warehouse_id, order_date, handler_id, total_qty, "
                        + "total_amount, paid_amount, status, deleted, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)",
                no, supplierId, whId, date, handlerId, new BigDecimal(totalQty), new BigDecimal(totalAmount),
                new BigDecimal(paid), status, createTime);
    }

    private long insertPurOrderItem(long orderId, long productId, String qty, String price, String amount) {
        return insert("INSERT INTO pur_order_item (order_id, product_id, qty, price, amount) VALUES (?, ?, ?, ?, ?)",
                orderId, productId, new BigDecimal(qty), new BigDecimal(price), new BigDecimal(amount));
    }

    private long insertPurReturn(String no, long sourceOrderId, long supplierId, long whId, LocalDate date,
                                 long handlerId, String totalQty, String totalAmount, int status, LocalDateTime createTime) {
        return insert("INSERT INTO pur_return (return_no, source_order_id, supplier_id, warehouse_id, return_date, handler_id, "
                        + "total_qty, total_amount, status, deleted, create_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)",
                no, sourceOrderId, supplierId, whId, date, handlerId, new BigDecimal(totalQty), new BigDecimal(totalAmount),
                status, createTime);
    }

    private long insertPurReturnItem(long returnId, long sourceItemId, long productId, String qty, String price,
                                     String amount, String costPrice, String costAmount) {
        return insert("INSERT INTO pur_return_item (return_id, source_item_id, product_id, qty, price, amount, cost_price, cost_amount) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", returnId, sourceItemId, productId, new BigDecimal(qty),
                new BigDecimal(price), new BigDecimal(amount), costPrice == null ? null : new BigDecimal(costPrice),
                costAmount == null ? null : new BigDecimal(costAmount));
    }

    private long insertPayment(String no, int type, long sourceOrderId, String sourceOrderNo, long partnerId,
                               String partnerName, String amount, LocalDate payDate, int method) {
        return insert("INSERT INTO fin_payment (payment_no, type, source_order_id, source_order_no, partner_id, partner_name, "
                        + "amount, pay_date, method, create_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1)",
                no, type, sourceOrderId, sourceOrderNo, partnerId, partnerName, new BigDecimal(amount), payDate, method);
    }

    private long insertFlow(long whId, long productId, int bizType, LocalDate bizDate, int direction, String qty,
                            String price, String amount, String before, String after, String remark) {
        return insert("INSERT INTO inv_flow (warehouse_id, product_id, biz_type, biz_id, biz_no, biz_date, direction, quantity, "
                        + "price, amount, before_qty, after_qty, oper_id, oper_name, oper_time, remark) "
                        + "VALUES (?, ?, ?, 0, 'IT', ?, ?, ?, ?, ?, ?, ?, 1, '系统管理员', NOW(), ?)",
                whId, productId, bizType, bizDate, direction, new BigDecimal(qty), new BigDecimal(price),
                new BigDecimal(amount), new BigDecimal(before), new BigDecimal(after), remark);
    }

    private void insertStock(long whId, long productId, String qty, String avgCost) {
        insert("INSERT INTO inv_stock (warehouse_id, product_id, quantity, avg_cost) VALUES (?, ?, ?, ?)",
                whId, productId, new BigDecimal(qty), new BigDecimal(avgCost));
    }

    /**
     * 直查 SQL 统计缺货预警数（与 InvStockQueryMapper.countLowWarnings 同口径）。
     * 不经 Mapper 查询是为了避开同一测试事务内 MyBatis 一级缓存对 JdbcTemplate 直插数据不失效的问题。
     */
    private long lowWarningCountBySql() {
        Long c = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bas_warehouse w CROSS JOIN bas_product p "
                + "LEFT JOIN inv_stock s ON s.warehouse_id = w.id AND s.product_id = p.id "
                + "WHERE w.status = 1 AND w.deleted = 0 AND p.status = 1 AND p.deleted = 0 "
                + "AND p.min_stock > 0 AND IFNULL(s.quantity, 0) < p.min_stock", Long.class);
        return c == null ? 0L : c;
    }

    private JsonNode findByName(JsonNode arr, String name) {
        for (JsonNode n : arr) {
            if (name.equals(n.path("name").asText())) {
                return n;
            }
        }
        return null;
    }

    /** 测试场景数据（客户 C1 期初 100；供应商 S1 期初 0；销售员使用种子用户 id=3「销售员小销」） */
    private static class Scene {
        LocalDate today;
        long c1;
        long s1;
        long w1;
        long w2;
        long p1;
        long p2;
        String c1Name;
        String s1Name;
        String p1Name;
        String p2Name;
        String p1Sku;
        String noA;
        String noB;
        String noC;
        String noD;
        String noE;
        String noF;
        String noG;
        String noH;
        long idA;
        long idB;
        long idC;
        long idD;
        long idE;
        long idF;
        long idG;
    }

    private Scene seedScene() throws Exception {
        String kw = uniq("REP");
        Scene s = new Scene();
        s.today = LocalDate.now();
        s.c1Name = uniq("报表客户");
        s.s1Name = uniq("报表供应商");
        s.p1Name = uniq("报表商品A");
        s.p2Name = uniq("报表商品B");
        s.p1Sku = kw + "-P1";
        s.c1 = insertCustomer(uniq("RCUS"), s.c1Name, "100");
        s.s1 = insertSupplier(uniq("RSUP"), s.s1Name, "0");
        s.w1 = insertWarehouse(uniq("RWH1"), uniq("报表仓1"));
        s.w2 = insertWarehouse(uniq("RWH2"), uniq("报表仓2"));
        s.p1 = insertProduct(s.p1Sku, s.p1Name, "5");
        s.p2 = insertProduct(kw + "-P2", s.p2Name, "0");
        insertStock(s.w1, s.p1, "18", "11.0000");
        insertStock(s.w2, s.p1, "3", "11.0000");

        LocalDate yesterday = s.today.minusDays(1);
        LocalDate threeDaysAgo = s.today.minusDays(3);

        // 销售单 A（昨天，2 商品，总 300 已收 50）
        s.noA = uniq("ITXS-A");
        s.idA = insertSaleOrder(s.noA, s.c1, s.w1, yesterday, 3L, "20", "300", "50", 1, yesterday.atTime(10, 0));
        long aItemP1 = insertSaleOrderItem(s.idA, s.p1, "10", "10", "100", "6", "60");
        insertSaleOrderItem(s.idA, s.p2, "10", "20", "200", "12", "120");

        // 销售退货 B（昨天，退 A 的 P1 8 件，金额 80，成本 48）
        s.noB = uniq("ITXT-B");
        s.idB = insertSaleReturn(s.noB, s.idA, s.c1, s.w1, yesterday, 3L, "8", "80", 1, yesterday.atTime(10, 30));
        insertSaleReturnItem(s.idB, aItemP1, s.p1, "8", "10", "80", "6", "48");

        // 销售单 C（今天，100）
        s.noC = uniq("ITXS-C");
        s.idC = insertSaleOrder(s.noC, s.c1, s.w1, s.today, 3L, "5", "100", "0", 1, s.today.atTime(11, 0));
        insertSaleOrderItem(s.idC, s.p2, "5", "20", "100", "12", "60");

        // 已作废销售单 F（今天，500，不应计入）
        s.noF = uniq("ITXS-F");
        s.idF = insertSaleOrder(s.noF, s.c1, s.w1, s.today, 3L, "50", "500", "0", 2, s.today.atTime(8, 0));
        insertSaleOrderItem(s.idF, s.p1, "50", "10", "500", "6", "300");

        // 草稿销售单 G（今天，700，不应计入）
        s.noG = uniq("ITXS-G");
        s.idG = insertSaleOrder(s.noG, s.c1, s.w1, s.today, 3L, "35", "700", "0", 0, s.today.atTime(12, 0));
        insertSaleOrderItem(s.idG, s.p2, "35", "20", "700", "12", "420");

        // 收款 R（50，昨天，对应销售单 A）
        insertPayment(uniq("ITSK-R"), 1, s.idA, s.noA, s.c1, s.c1Name, "50", yesterday, 2);

        // 采购单 D（3 天前，200 已付 20）
        s.noD = uniq("ITCG-D");
        s.idD = insertPurOrder(s.noD, s.s1, s.w1, threeDaysAgo, 2L, "20", "200", "20", 1, threeDaysAgo.atTime(10, 0));
        long dItemP1 = insertPurOrderItem(s.idD, s.p1, "20", "10", "200");

        // 采购退货 E（3 天前，30）
        s.noE = uniq("ITCT-E");
        s.idE = insertPurReturn(s.noE, s.idD, s.s1, s.w1, threeDaysAgo, 2L, "3", "30", 1, threeDaysAgo.atTime(10, 30));
        insertPurReturnItem(s.idE, dItemP1, s.p1, "3", "10", "30", "10", "30");

        // 付款 P（20，3 天前，对应采购单 D）
        insertPayment(uniq("ITFK-P"), 2, s.idD, s.noD, s.s1, s.s1Name, "20", threeDaysAgo, 2);

        // 草稿采购单 H（5 天前，50，不应计入任何统计；用于验证最近单据只取 6 条）
        s.noH = uniq("ITCG-H");
        insertPurOrder(s.noH, s.s1, s.w1, s.today.minusDays(5), 2L, "5", "50", "0", 0, s.today.minusDays(5).atTime(9, 0));
        return s;
    }

    // ---------------- 销售 / 采购报表 ----------------

    @Test
    void salesReportGroupByProductCustomerSalespersonDay() throws Exception {
        String token = admin();
        Scene s = seedScene();
        String y = s.today.minusDays(1).toString();
        String t = s.today.toString();
        String range = "beginDate=" + y + "&endDate=" + t;

        // 按商品：P1 10−8=2 件 100−80=20 元（订单数 1）；P2 10+5=15 件 200+100=300 元（订单数 2）
        JsonNode byProduct = getOk(token, "/api/reports/sales?groupBy=product&" + range);
        assertThat(byProduct.size()).isEqualTo(2);
        JsonNode p2Row = findByName(byProduct, s.p2Name);
        JsonNode p1Row = findByName(byProduct, s.p1Name);
        assertThat(p2Row).isNotNull();
        assertThat(p1Row).isNotNull();
        // 金额降序：P2(300) 在前，P1(20) 在后
        assertThat(byProduct.get(0).path("name").asText()).isEqualTo(s.p2Name);
        assertThat(p2Row.path("qty").decimalValue()).isEqualByComparingTo("15");
        assertThat(p2Row.path("amount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(p2Row.path("orderCount").asInt()).isEqualTo(2);
        assertThat(p1Row.path("qty").decimalValue()).isEqualByComparingTo("2");
        assertThat(p1Row.path("amount").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(p1Row.path("orderCount").asInt()).isEqualTo(1);

        // 按客户：320 元、17 件、订单数 2（退货不计订单数）
        JsonNode byCustomer = getOk(token, "/api/reports/sales?groupBy=customer&" + range);
        assertThat(byCustomer.size()).isEqualTo(1);
        assertThat(byCustomer.get(0).path("name").asText()).isEqualTo(s.c1Name);
        assertThat(byCustomer.get(0).path("qty").decimalValue()).isEqualByComparingTo("17");
        assertThat(byCustomer.get(0).path("amount").decimalValue()).isEqualByComparingTo("320.00");
        assertThat(byCustomer.get(0).path("orderCount").asInt()).isEqualTo(2);

        // 按业务员：显示昵称「销售员小销」
        JsonNode bySales = getOk(token, "/api/reports/sales?groupBy=salesperson&" + range);
        assertThat(bySales.size()).isEqualTo(1);
        assertThat(bySales.get(0).path("name").asText()).isEqualTo("销售员小销");
        assertThat(bySales.get(0).path("amount").decimalValue()).isEqualByComparingTo("320.00");
        assertThat(bySales.get(0).path("qty").decimalValue()).isEqualByComparingTo("17");
        assertThat(bySales.get(0).path("orderCount").asInt()).isEqualTo(2);

        // 按日：昨天 300−80=220（单数 1）；今天 100（单数 1）；作废单 F、草稿单 G 不计入
        JsonNode byDay = getOk(token, "/api/reports/sales?groupBy=day&" + range);
        assertThat(byDay.size()).isEqualTo(2);
        assertThat(byDay.get(0).path("name").asText()).isEqualTo(y);
        assertThat(byDay.get(0).path("amount").decimalValue()).isEqualByComparingTo("220.00");
        assertThat(byDay.get(0).path("qty").decimalValue()).isEqualByComparingTo("12");
        assertThat(byDay.get(0).path("orderCount").asInt()).isEqualTo(1);
        assertThat(byDay.get(1).path("name").asText()).isEqualTo(t);
        assertThat(byDay.get(1).path("amount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(byDay.get(1).path("qty").decimalValue()).isEqualByComparingTo("5");

        // 日期范围排除：只看今天 → 100
        JsonNode onlyToday = getOk(token, "/api/reports/sales?groupBy=day&beginDate=" + t + "&endDate=" + t);
        assertThat(onlyToday.size()).isEqualTo(1);
        assertThat(onlyToday.get(0).path("amount").decimalValue()).isEqualByComparingTo("100.00");

        // 非法 groupBy → 400
        MvcResult bad = mockMvc.perform(authGet("/api/reports/sales?groupBy=foo&" + range, token)).andReturn();
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void defaultDateRangeIsCurrentMonth() throws Exception {
        String token = admin();
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        String explicit = "?groupBy=day&beginDate=" + monthStart + "&endDate=" + today;
        JsonNode expected = getOk(token, "/api/reports/sales" + explicit);
        JsonNode actual = getOk(token, "/api/reports/sales?groupBy=day");
        assertThat(actual).isEqualTo(expected);
        JsonNode purchaseExpected = getOk(token, "/api/reports/purchase" + explicit);
        JsonNode purchaseActual = getOk(token, "/api/reports/purchase?groupBy=day");
        assertThat(purchaseActual).isEqualTo(purchaseExpected);
        // 非法日期格式 → 400；开始晚于结束 → 400
        MvcResult badDate = mockMvc.perform(authGet("/api/reports/sales?beginDate=not-a-date", token)).andReturn();
        assertThat(badDate.getResponse().getStatus()).isEqualTo(400);
        MvcResult reversed = mockMvc.perform(authGet("/api/reports/sales?beginDate=" + today + "&endDate="
                + today.minusDays(1), token)).andReturn();
        assertThat(reversed.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void purchaseReportGroupByProductSupplierDay() throws Exception {
        String token = admin();
        Scene s = seedScene();
        String three = s.today.minusDays(3).toString();
        String range = "beginDate=" + three + "&endDate=" + s.today;

        JsonNode byProduct = getOk(token, "/api/reports/purchase?groupBy=product&" + range);
        assertThat(byProduct.size()).isEqualTo(1);
        assertThat(byProduct.get(0).path("name").asText()).isEqualTo(s.p1Name);
        assertThat(byProduct.get(0).path("qty").decimalValue()).isEqualByComparingTo("17");
        assertThat(byProduct.get(0).path("amount").decimalValue()).isEqualByComparingTo("170.00");
        assertThat(byProduct.get(0).path("orderCount").asInt()).isEqualTo(1);

        JsonNode bySupplier = getOk(token, "/api/reports/purchase?groupBy=supplier&" + range);
        assertThat(bySupplier.size()).isEqualTo(1);
        assertThat(bySupplier.get(0).path("name").asText()).isEqualTo(s.s1Name);
        assertThat(bySupplier.get(0).path("amount").decimalValue()).isEqualByComparingTo("170.00");
        assertThat(bySupplier.get(0).path("qty").decimalValue()).isEqualByComparingTo("17");
        assertThat(bySupplier.get(0).path("orderCount").asInt()).isEqualTo(1);

        JsonNode byDay = getOk(token, "/api/reports/purchase?groupBy=day&" + range);
        assertThat(byDay.size()).isEqualTo(1);
        assertThat(byDay.get(0).path("name").asText()).isEqualTo(three);
        assertThat(byDay.get(0).path("amount").decimalValue()).isEqualByComparingTo("170.00");
        assertThat(byDay.get(0).path("orderCount").asInt()).isEqualTo(1);

        // 不支持的维度 → 400（purchase 不支持 customer）
        MvcResult bad = mockMvc.perform(authGet("/api/reports/purchase?groupBy=customer&" + range, token)).andReturn();
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
    }

    // ---------------- 毛利报表 ----------------

    @Test
    void profitReportDeductsReturnCostAndComputesRate() throws Exception {
        String token = admin();
        Scene s = seedScene();
        String range = "beginDate=" + s.today.minusDays(1) + "&endDate=" + s.today;

        // 按商品：P1 净销 20、净成本 12、毛利 8、毛利率 40.0%；P2 净销 300、成本 180、毛利 120、40.0%
        JsonNode byProduct = getOk(token, "/api/reports/profit?groupBy=product&" + range);
        assertThat(byProduct.size()).isEqualTo(2);
        JsonNode p1 = findByName(byProduct, s.p1Name);
        JsonNode p2 = findByName(byProduct, s.p2Name);
        assertThat(p1).isNotNull();
        assertThat(p2).isNotNull();
        assertThat(p1.path("qty").decimalValue()).isEqualByComparingTo("2");
        assertThat(p1.path("salesAmount").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(p1.path("costAmount").decimalValue()).isEqualByComparingTo("12.00");
        assertThat(p1.path("profit").decimalValue()).isEqualByComparingTo("8.00");
        assertThat(p1.path("profitRate").decimalValue()).isEqualByComparingTo("40.0");
        assertThat(p2.path("qty").decimalValue()).isEqualByComparingTo("15");
        assertThat(p2.path("salesAmount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(p2.path("costAmount").decimalValue()).isEqualByComparingTo("180.00");
        assertThat(p2.path("profit").decimalValue()).isEqualByComparingTo("120.00");
        assertThat(p2.path("profitRate").decimalValue()).isEqualByComparingTo("40.0");

        // 按客户：净销 320、净成本 180−48+60=192、毛利 128、40.0%
        JsonNode byCustomer = getOk(token, "/api/reports/profit?groupBy=customer&" + range);
        assertThat(byCustomer.size()).isEqualTo(1);
        assertThat(byCustomer.get(0).path("name").asText()).isEqualTo(s.c1Name);
        assertThat(byCustomer.get(0).path("salesAmount").decimalValue()).isEqualByComparingTo("320.00");
        assertThat(byCustomer.get(0).path("costAmount").decimalValue()).isEqualByComparingTo("192.00");
        assertThat(byCustomer.get(0).path("profit").decimalValue()).isEqualByComparingTo("128.00");
        assertThat(byCustomer.get(0).path("profitRate").decimalValue()).isEqualByComparingTo("40.0");

        // 按日：昨天 220/132/88/40.0%；今天 100/60/40/40.0%
        JsonNode byDay = getOk(token, "/api/reports/profit?groupBy=day&" + range);
        assertThat(byDay.size()).isEqualTo(2);
        assertThat(byDay.get(0).path("name").asText()).isEqualTo(s.today.minusDays(1).toString());
        assertThat(byDay.get(0).path("salesAmount").decimalValue()).isEqualByComparingTo("220.00");
        assertThat(byDay.get(0).path("costAmount").decimalValue()).isEqualByComparingTo("132.00");
        assertThat(byDay.get(0).path("profit").decimalValue()).isEqualByComparingTo("88.00");
        assertThat(byDay.get(0).path("profitRate").decimalValue()).isEqualByComparingTo("40.0");
        assertThat(byDay.get(1).path("name").asText()).isEqualTo(s.today.toString());
        assertThat(byDay.get(1).path("profit").decimalValue()).isEqualByComparingTo("40.00");

        // 非法维度 → 400
        MvcResult bad = mockMvc.perform(authGet("/api/reports/profit?groupBy=salesperson&" + range, token)).andReturn();
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void profitRateNullWhenSalesAmountIsZero() throws Exception {
        String token = admin();
        LocalDate today = LocalDate.now();
        String kw = uniq("PROF0");
        long cus = insertCustomer(uniq("PCUS"), kw + "零额客户", "0");
        long wh = insertWarehouse(uniq("PWH"), kw + "仓");
        long prod = insertProduct(kw + "-SKU", kw + "零额商品", "0");
        long orderId = insertSaleOrder(uniq("PXS"), cus, wh, today, 3L, "1", "0", "0", 1, today.atTime(9, 0));
        insertSaleOrderItem(orderId, prod, "1", "0", "0", "5", "5");

        JsonNode rows = getOk(token, "/api/reports/profit?groupBy=customer&beginDate=" + today + "&endDate=" + today);
        JsonNode row = findByName(rows, kw + "零额客户");
        assertThat(row).isNotNull();
        assertThat(row.path("salesAmount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(row.path("costAmount").decimalValue()).isEqualByComparingTo("5.00");
        assertThat(row.path("profit").decimalValue()).isEqualByComparingTo("-5.00");
        assertThat(row.path("profitRate").isNull()).isTrue();
    }

    // ---------------- 进销存汇总 ----------------

    private void seedFlows(Scene s) {
        LocalDate d5 = s.today.minusDays(5);
        LocalDate d2 = s.today.minusDays(2);
        LocalDate d1 = s.today.minusDays(1);
        // W1/P1：期初前入库 10@10、入库 10@12、昨天出库 4@11、今天入库 5@11、调拨出库 3@11、
        // 作废成对流水（出库 2@11 与冲销入库 2@11 同日抵消）
        insertFlow(s.w1, s.p1, 1, d5, 1, "10", "10", "100", "0", "10", "采购入库");
        insertFlow(s.w1, s.p1, 1, d2, 1, "10", "12", "120", "10", "20", "采购入库");
        insertFlow(s.w1, s.p1, 3, d1, -1, "4", "11", "44", "20", "16", "销售出库");
        insertFlow(s.w1, s.p1, 1, s.today, 1, "5", "11", "55", "16", "21", "采购入库");
        insertFlow(s.w1, s.p1, 5, s.today, -1, "3", "11", "33", "21", "18", "调拨出库");
        insertFlow(s.w1, s.p1, 3, s.today, -1, "2", "11", "22", "18", "16", "销售出库");
        insertFlow(s.w1, s.p1, 3, s.today, 1, "2", "11", "22", "16", "18", "销售出库单作废冲销");
        // W2/P1：调拨入库 3@11
        insertFlow(s.w2, s.p1, 6, s.today, 1, "3", "11", "33", "0", "3", "调拨入库");
    }

    @Test
    void stockSummaryBeginInOutEndAcrossRangesPaginationAndTotals() throws Exception {
        String token = admin();
        Scene s = seedScene();
        seedFlows(s);
        String kw = s.p1Sku;
        String d1 = s.today.minusDays(1).toString();
        String t = s.today.toString();

        // 跨区间（昨天 ~ 今天）：W1 期初 20/220，入 7/77（含冲销入库 2/22），出 9/99，期末 18/198
        JsonNode cross = getOk(token, "/api/reports/stock-summary?beginDate=" + d1 + "&endDate=" + t + "&keyword=" + kw);
        assertThat(cross.path("total").asInt()).isEqualTo(2);
        JsonNode rows = cross.path("list");
        assertThat(rows.get(0).path("warehouseId").asLong()).isEqualTo(s.w1);
        assertThat(rows.get(0).path("warehouseName").asText()).isNotBlank();
        assertThat(rows.get(0).path("productId").asLong()).isEqualTo(s.p1);
        assertThat(rows.get(0).path("productName").asText()).isEqualTo(s.p1Name);
        assertThat(rows.get(0).path("beginQty").decimalValue()).isEqualByComparingTo("20");
        assertThat(rows.get(0).path("beginAmount").decimalValue()).isEqualByComparingTo("220.00");
        assertThat(rows.get(0).path("inQty").decimalValue()).isEqualByComparingTo("7");
        assertThat(rows.get(0).path("inAmount").decimalValue()).isEqualByComparingTo("77.00");
        assertThat(rows.get(0).path("outQty").decimalValue()).isEqualByComparingTo("9");
        assertThat(rows.get(0).path("outAmount").decimalValue()).isEqualByComparingTo("99.00");
        assertThat(rows.get(0).path("endQty").decimalValue()).isEqualByComparingTo("18");
        assertThat(rows.get(0).path("endAmount").decimalValue()).isEqualByComparingTo("198.00");
        // W2：调拨入库 3/33
        assertThat(rows.get(1).path("warehouseId").asLong()).isEqualTo(s.w2);
        assertThat(rows.get(1).path("beginQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(rows.get(1).path("inQty").decimalValue()).isEqualByComparingTo("3");
        assertThat(rows.get(1).path("inAmount").decimalValue()).isEqualByComparingTo("33.00");
        assertThat(rows.get(1).path("outQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(rows.get(1).path("endQty").decimalValue()).isEqualByComparingTo("3");
        assertThat(rows.get(1).path("endAmount").decimalValue()).isEqualByComparingTo("33.00");
        // 合计行：期初 20/220，入 10/110，出 9/99，期末 21/231
        JsonNode sum = cross.path("summary");
        assertThat(sum.path("beginQty").decimalValue()).isEqualByComparingTo("20");
        assertThat(sum.path("beginAmount").decimalValue()).isEqualByComparingTo("220.00");
        assertThat(sum.path("inQty").decimalValue()).isEqualByComparingTo("10");
        assertThat(sum.path("inAmount").decimalValue()).isEqualByComparingTo("110.00");
        assertThat(sum.path("outQty").decimalValue()).isEqualByComparingTo("9");
        assertThat(sum.path("outAmount").decimalValue()).isEqualByComparingTo("99.00");
        assertThat(sum.path("endQty").decimalValue()).isEqualByComparingTo("21");
        assertThat(sum.path("endAmount").decimalValue()).isEqualByComparingTo("231.00");

        // 全集区间（今天-10 ~ 今天）：期初 0；W1 入 27/297（含 5@11 与冲销入库 2@22 及两笔采购），出 9/99，期末 18/198
        JsonNode full = getOk(token, "/api/reports/stock-summary?beginDate=" + s.today.minusDays(10) + "&endDate=" + t
                + "&keyword=" + kw);
        JsonNode w1 = full.path("list").get(0);
        assertThat(w1.path("beginQty").decimalValue()).isEqualByComparingTo("0");
        assertThat(w1.path("inQty").decimalValue()).isEqualByComparingTo("27");
        assertThat(w1.path("inAmount").decimalValue()).isEqualByComparingTo("297.00");
        assertThat(w1.path("outQty").decimalValue()).isEqualByComparingTo("9");
        assertThat(w1.path("outAmount").decimalValue()).isEqualByComparingTo("99.00");
        assertThat(w1.path("endQty").decimalValue()).isEqualByComparingTo("18");
        assertThat(w1.path("endAmount").decimalValue()).isEqualByComparingTo("198.00");
        JsonNode fullSum = full.path("summary");
        assertThat(fullSum.path("inQty").decimalValue()).isEqualByComparingTo("30");
        assertThat(fullSum.path("inAmount").decimalValue()).isEqualByComparingTo("330.00");
        assertThat(fullSum.path("endQty").decimalValue()).isEqualByComparingTo("21");
        assertThat(fullSum.path("endAmount").decimalValue()).isEqualByComparingTo("231.00");

        // 分页：pageSize=1 → 只返回 1 行，total 与合计行仍为全量
        JsonNode paged = getOk(token, "/api/reports/stock-summary?beginDate=" + d1 + "&endDate=" + t
                + "&keyword=" + kw + "&pageNum=1&pageSize=1");
        assertThat(paged.path("list").size()).isEqualTo(1);
        assertThat(paged.path("total").asInt()).isEqualTo(2);
        assertThat(paged.path("pageSize").asInt()).isEqualTo(1);
        assertThat(paged.path("summary").path("endQty").decimalValue()).isEqualByComparingTo("21");

        // 仓库筛选：仅 W2
        JsonNode w2Only = getOk(token, "/api/reports/stock-summary?beginDate=" + d1 + "&endDate=" + t
                + "&keyword=" + kw + "&warehouseId=" + s.w2);
        assertThat(w2Only.path("total").asInt()).isEqualTo(1);
        assertThat(w2Only.path("list").get(0).path("warehouseId").asLong()).isEqualTo(s.w2);
        assertThat(w2Only.path("summary").path("endQty").decimalValue()).isEqualByComparingTo("3");

        // 关键字通配符转义
        JsonNode wildcard = getOk(token, "/api/reports/stock-summary?beginDate=" + d1 + "&endDate=" + t + "&keyword=%25");
        assertThat(wildcard.path("total").asInt()).isZero();
    }

    // ---------------- 应收应付 ----------------

    @Test
    void receivableCustomerAndSupplierBalancesAndDetails() throws Exception {
        String token = admin();
        Scene s = seedScene();

        // 客户：期初 100 + 300 − 80 + 100 − 50 = 370
        JsonNode recv = getOk(token, "/api/reports/receivable?type=customer&keyword=" + s.c1Name);
        assertThat(recv.path("list").size()).isEqualTo(1);
        JsonNode cRow = recv.path("list").get(0);
        assertThat(cRow.path("partnerId").asLong()).isEqualTo(s.c1);
        assertThat(cRow.path("code").asText()).isNotBlank();
        assertThat(cRow.path("name").asText()).isEqualTo(s.c1Name);
        assertThat(cRow.path("initAmount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(cRow.path("orderAmount").decimalValue()).isEqualByComparingTo("400.00");
        assertThat(cRow.path("returnAmount").decimalValue()).isEqualByComparingTo("80.00");
        assertThat(cRow.path("settledAmount").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(cRow.path("balance").decimalValue()).isEqualByComparingTo("370.00");
        assertThat(recv.path("totalBalance").decimalValue()).isEqualByComparingTo("370.00");

        // 供应商：期初 0 + 200 − 30 − 20 = 150
        JsonNode pay = getOk(token, "/api/reports/receivable?type=supplier&keyword=" + s.s1Name);
        assertThat(pay.path("list").size()).isEqualTo(1);
        JsonNode sRow = pay.path("list").get(0);
        assertThat(sRow.path("partnerId").asLong()).isEqualTo(s.s1);
        assertThat(sRow.path("name").asText()).isEqualTo(s.s1Name);
        assertThat(sRow.path("initAmount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(sRow.path("orderAmount").decimalValue()).isEqualByComparingTo("200.00");
        assertThat(sRow.path("returnAmount").decimalValue()).isEqualByComparingTo("30.00");
        assertThat(sRow.path("settledAmount").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(sRow.path("balance").decimalValue()).isEqualByComparingTo("150.00");
        assertThat(pay.path("totalBalance").decimalValue()).isEqualByComparingTo("150.00");

        // 客户明细：期初 → 销售出库 A → 销售退货 B → 收款 −50 → 销售出库 C；累计余额 100 → 400 → 320 → 270 → 370
        JsonNode cDetail = getOk(token, "/api/reports/receivable/customer/" + s.c1 + "/details");
        assertThat(cDetail.size()).isEqualTo(5);
        assertThat(cDetail.get(0).path("type").asText()).isEqualTo("期初");
        assertThat(cDetail.get(0).path("amount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(cDetail.get(0).path("balance").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(cDetail.get(1).path("type").asText()).isEqualTo("销售出库");
        assertThat(cDetail.get(1).path("no").asText()).isEqualTo(s.noA);
        assertThat(cDetail.get(1).path("date").asText()).isEqualTo(s.today.minusDays(1).toString());
        assertThat(cDetail.get(1).path("amount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(cDetail.get(1).path("settled").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(cDetail.get(1).path("balance").decimalValue()).isEqualByComparingTo("400.00");
        assertThat(cDetail.get(2).path("type").asText()).isEqualTo("销售退货");
        assertThat(cDetail.get(2).path("no").asText()).isEqualTo(s.noB);
        assertThat(cDetail.get(2).path("amount").decimalValue()).isEqualByComparingTo("-80.00");
        assertThat(cDetail.get(2).path("balance").decimalValue()).isEqualByComparingTo("320.00");
        assertThat(cDetail.get(3).path("type").asText()).isEqualTo("收款");
        assertThat(cDetail.get(3).path("amount").decimalValue()).isEqualByComparingTo("-50.00");
        assertThat(cDetail.get(3).path("settled").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(cDetail.get(3).path("balance").decimalValue()).isEqualByComparingTo("270.00");
        assertThat(cDetail.get(4).path("type").asText()).isEqualTo("销售出库");
        assertThat(cDetail.get(4).path("no").asText()).isEqualTo(s.noC);
        assertThat(cDetail.get(4).path("amount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(cDetail.get(4).path("balance").decimalValue()).isEqualByComparingTo("370.00");
        // 已作废单 F、草稿单 G 不出现在明细中
        for (JsonNode r : cDetail) {
            assertThat(r.path("no").asText()).isNotEqualTo(s.noF).isNotEqualTo(s.noG);
        }

        // 供应商明细：期初 → 采购入库 D（+200，已付 20）→ 采购退货 E（−30）→ 付款（−20）；累计 0 → 200 → 170 → 150
        JsonNode sDetail = getOk(token, "/api/reports/receivable/supplier/" + s.s1 + "/details");
        assertThat(sDetail.size()).isEqualTo(4);
        assertThat(sDetail.get(0).path("type").asText()).isEqualTo("期初");
        assertThat(sDetail.get(0).path("amount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(sDetail.get(1).path("type").asText()).isEqualTo("采购入库");
        assertThat(sDetail.get(1).path("no").asText()).isEqualTo(s.noD);
        assertThat(sDetail.get(1).path("amount").decimalValue()).isEqualByComparingTo("200.00");
        assertThat(sDetail.get(1).path("settled").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(sDetail.get(1).path("balance").decimalValue()).isEqualByComparingTo("200.00");
        assertThat(sDetail.get(2).path("type").asText()).isEqualTo("采购退货");
        assertThat(sDetail.get(2).path("no").asText()).isEqualTo(s.noE);
        assertThat(sDetail.get(2).path("amount").decimalValue()).isEqualByComparingTo("-30.00");
        assertThat(sDetail.get(2).path("balance").decimalValue()).isEqualByComparingTo("170.00");
        assertThat(sDetail.get(3).path("type").asText()).isEqualTo("付款");
        assertThat(sDetail.get(3).path("amount").decimalValue()).isEqualByComparingTo("-20.00");
        assertThat(sDetail.get(3).path("balance").decimalValue()).isEqualByComparingTo("150.00");

        // 非法 type → 400；不存在的往来单位 → 404
        MvcResult badType = mockMvc.perform(authGet("/api/reports/receivable?type=foo", token)).andReturn();
        assertThat(badType.getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(authGet("/api/reports/receivable/customer/999999999/details", token))
                .andExpect(status().isNotFound());
        mockMvc.perform(authGet("/api/reports/receivable/supplier/999999999/details", token))
                .andExpect(status().isNotFound());
    }

    // ---------------- 看板 ----------------

    @Test
    void dashboardMetricsTrendTopRecentAndCache() throws Exception {
        String token = admin();
        // 基线缺货预警数用直查 SQL 统计：本用例直接用 JdbcTemplate 造数，若先经 Mapper 查询会把旧值留在 MyBatis 一级缓存中
        long baselineWarnings = lowWarningCountBySql();
        Scene s = seedScene();
        seedFlows(s);
        redisService.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
        LocalDate today = s.today;
        LocalDate monthStart = today.withDayOfMonth(1);
        // 本月口径动态计算：昨天在不在本月取决于今天日期
        BigDecimal monthSales = new BigDecimal("100"); // 今天 C
        BigDecimal monthCost = new BigDecimal("60");   // 今天 C
        if (!today.minusDays(1).isBefore(monthStart)) {
            monthSales = monthSales.add(new BigDecimal("300")).subtract(new BigDecimal("80"));
            monthCost = monthCost.add(new BigDecimal("180")).subtract(new BigDecimal("48"));
        }
        BigDecimal monthPurchase = today.minusDays(3).isBefore(monthStart) ? new BigDecimal("0") : new BigDecimal("170");

        JsonNode d = getOk(token, "/api/reports/dashboard");
        assertThat(d.path("todaySales").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(d.path("todayPurchase").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(d.path("monthSales").decimalValue()).isEqualByComparingTo(monthSales);
        assertThat(d.path("monthPurchase").decimalValue()).isEqualByComparingTo(monthPurchase);
        assertThat(d.path("monthProfit").decimalValue()).isEqualByComparingTo(monthSales.subtract(monthCost));
        // 库存总值 = 18×11 + 3×11 = 231.00
        assertThat(d.path("stockValue").decimalValue()).isEqualByComparingTo("231.00");
        // 预警数：P1 min=5 → 仓库1(0)、W2(3) 两条缺货；基线 + 2
        assertThat(d.path("warningCount").asLong()).isEqualTo(baselineWarnings + 2);
        assertThat(d.path("receivableTotal").decimalValue()).isEqualByComparingTo("370.00");
        assertThat(d.path("payableTotal").decimalValue()).isEqualByComparingTo("150.00");

        // 30 日趋势：含今天，日期升序，补 0
        JsonNode trend = d.path("trend");
        assertThat(trend.size()).isEqualTo(30);
        assertThat(trend.get(0).path("date").asText()).isEqualTo(today.minusDays(29).toString());
        assertThat(trend.get(29).path("date").asText()).isEqualTo(today.toString());
        Map<String, JsonNode> trendByDate = new LinkedHashMap<>();
        for (JsonNode t : trend) {
            trendByDate.put(t.path("date").asText(), t);
        }
        assertThat(trendByDate.get(today.toString()).path("salesAmount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(trendByDate.get(today.minusDays(1).toString()).path("salesAmount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(trendByDate.get(today.minusDays(1).toString()).path("purchaseAmount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(trendByDate.get(today.minusDays(3).toString()).path("purchaseAmount").decimalValue()).isEqualByComparingTo("200.00");
        assertThat(trendByDate.get(today.minusDays(3).toString()).path("salesAmount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(trendByDate.get(today.minusDays(29).toString()).path("salesAmount").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(trendByDate.get(today.minusDays(29).toString()).path("purchaseAmount").decimalValue()).isEqualByComparingTo("0.00");

        // Top5：近 30 天已生效销售出库明细按商品汇总金额降序（P2 300/15 件，P1 100/10 件）
        JsonNode top = d.path("topProducts");
        assertThat(top.size()).isLessThanOrEqualTo(5).isEqualTo(2);
        assertThat(top.get(0).path("productName").asText()).isEqualTo(s.p2Name);
        assertThat(top.get(0).path("qty").decimalValue()).isEqualByComparingTo("15");
        assertThat(top.get(0).path("amount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(top.get(1).path("productName").asText()).isEqualTo(s.p1Name);
        assertThat(top.get(1).path("qty").decimalValue()).isEqualByComparingTo("10");
        assertThat(top.get(1).path("amount").decimalValue()).isEqualByComparingTo("100.00");

        // 最近单据：合并采购/销售（含草稿），按 create_time 降序取 6 条
        JsonNode recent = d.path("recentOrders");
        assertThat(recent.size()).isEqualTo(6);
        assertThat(recent.get(0).path("no").asText()).isEqualTo(s.noG);
        assertThat(recent.get(0).path("type").asText()).isEqualTo("sales");
        assertThat(recent.get(0).path("status").asInt()).isZero();
        assertThat(recent.get(0).path("partnerName").asText()).isEqualTo(s.c1Name);
        assertThat(recent.get(0).path("amount").decimalValue()).isEqualByComparingTo("700.00");
        assertThat(recent.get(0).path("createTime").asText()).isNotBlank();
        boolean hasPurchase = false;
        for (JsonNode r : recent) {
            if ("purchase".equals(r.path("type").asText())) {
                hasPurchase = true;
            }
        }
        assertThat(hasPurchase).isTrue();

        // 缓存：key 存在且有 TTL；删除后重新计算并重新写入缓存
        assertThat(redisService.hasKey(CacheKeys.dashboard())).isTrue();
        Long ttl = redisService.template().getExpire(CacheKeys.dashboard());
        assertThat(ttl).isGreaterThan(0L).isLessThanOrEqualTo(60L);
        redisService.delete(CacheKeys.dashboard());
        assertThat(redisService.hasKey(CacheKeys.dashboard())).isFalse();
        JsonNode again = getOk(token, "/api/reports/dashboard");
        assertThat(again.path("todaySales").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(redisService.hasKey(CacheKeys.dashboard())).isTrue();
    }

    // ---------------- 简报与权限 ----------------

    @Test
    void briefFieldsWeekTrendAndRolePermissions() throws Exception {
        String token = admin();
        Scene s = seedScene();
        redisService.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
        JsonNode brief = getOk(token, "/api/reports/brief");
        assertThat(brief.path("todaySales").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(brief.path("todayPurchase").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(brief.path("monthSales").isNumber()).isTrue();
        assertThat(brief.path("monthPurchase").isNumber()).isTrue();
        assertThat(brief.path("monthProfit").isNumber()).isTrue();
        assertThat(brief.path("stockValue").decimalValue()).isEqualByComparingTo("231.00");
        assertThat(brief.path("warningCount").isNumber()).isTrue();
        assertThat(brief.path("receivableTotal").decimalValue()).isEqualByComparingTo("370.00");
        assertThat(brief.path("payableTotal").decimalValue()).isEqualByComparingTo("150.00");
        // 7 日销售趋势（含今天，升序，补 0）
        JsonNode week = brief.path("weekTrend");
        assertThat(week.size()).isEqualTo(7);
        assertThat(week.get(0).path("date").asText()).isEqualTo(s.today.minusDays(6).toString());
        assertThat(week.get(6).path("date").asText()).isEqualTo(s.today.toString());
        assertThat(week.get(6).path("salesAmount").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(week.get(5).path("salesAmount").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(week.get(0).path("salesAmount").decimalValue()).isEqualByComparingTo("0.00");
        // Top3：P2 300、P1 100
        assertThat(brief.path("topProducts").size()).isEqualTo(2);
        assertThat(brief.path("topProducts").get(0).path("productName").asText()).isEqualTo(s.p2Name);
        assertThat(redisService.hasKey(CacheKeys.brief())).isTrue();

        // 角色权限：SALES 调 dashboard/brief → 403；BOSS 调 dashboard/brief → 200；
        // WAREHOUSE、PURCHASER 调 sales → 403；BOSS 调 sales/profit/receivable → 200
        String sales = login("sales", "123456");
        String boss = login("boss", "123456");
        String warehouseTok = login("warehouse", "123456");
        String purchaser = login("purchaser", "123456");
        mockMvc.perform(authGet("/api/reports/dashboard", sales)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/brief", sales)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/dashboard", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/brief", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/sales", warehouseTok)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/sales", purchaser)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/purchase", sales)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/purchase", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/sales", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/profit", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/receivable?type=customer", boss)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/stock-summary", warehouseTok)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/stock-summary", purchaser)).andExpect(status().isOk());
        // 未登录 → 401
        mockMvc.perform(get("/api/reports/dashboard")).andExpect(status().isUnauthorized());
    }

    // ---------------- 导出 ----------------

    private List<Map<Integer, String>> readXlsx(byte[] bytes) {
        List<Map<Integer, String>> back = new ArrayList<>();
        EasyExcel.read(new ByteArrayInputStream(bytes), new com.alibaba.excel.event.AnalysisEventListener<Map<Integer, String>>() {
            @Override
            public void invoke(Map<Integer, String> data, com.alibaba.excel.context.AnalysisContext ctx) {
                back.add(data);
            }

            @Override
            public void doAfterAllAnalysed(com.alibaba.excel.context.AnalysisContext ctx) {
            }
        }).sheet().doRead();
        return back;
    }

    @Test
    void exportReportsXlsxAndPermissions() throws Exception {
        String token = admin();
        Scene s = seedScene();
        seedFlows(s);
        String range = "beginDate=" + s.today.minusDays(1) + "&endDate=" + s.today;

        // 销售报表导出：xlsx 可读回 2 行（P2、P1 按金额降序）
        MvcResult r = mockMvc.perform(authGet("/api/reports/export?report=sales&groupBy=product&" + range, token))
                .andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getContentType()).contains("spreadsheetml");
        assertThat(r.getResponse().getHeader("Content-Disposition")).contains("attachment");
        List<Map<Integer, String>> salesRows = readXlsx(r.getResponse().getContentAsByteArray());
        assertThat(salesRows).hasSize(2);
        assertThat(salesRows.get(0).get(0)).isEqualTo(s.p2Name);
        assertThat(salesRows.get(1).get(0)).isEqualTo(s.p1Name);

        // 采购报表导出 1 行（采购单在 3 天前，需用覆盖 3 天前的区间）
        String purchaseRange = "beginDate=" + s.today.minusDays(3) + "&endDate=" + s.today;
        MvcResult rp = mockMvc.perform(authGet("/api/reports/export?report=purchase&groupBy=product&" + purchaseRange, token))
                .andExpect(status().isOk()).andReturn();
        assertThat(readXlsx(rp.getResponse().getContentAsByteArray())).hasSize(1);

        // 毛利报表导出 2 行
        MvcResult rf = mockMvc.perform(authGet("/api/reports/export?report=profit&groupBy=product&" + range, token))
                .andExpect(status().isOk()).andReturn();
        assertThat(readXlsx(rf.getResponse().getContentAsByteArray())).hasSize(2);

        // 进销存汇总导出 2 行（不分页）
        MvcResult rs = mockMvc.perform(authGet("/api/reports/export?report=stock-summary&keyword=" + s.p1Sku + "&" + range, token))
                .andExpect(status().isOk()).andReturn();
        assertThat(readXlsx(rs.getResponse().getContentAsByteArray())).hasSize(2);

        // 应收应付导出 1 行
        MvcResult rc = mockMvc.perform(authGet("/api/reports/export?report=receivable&type=customer&keyword=" + s.c1Name, token))
                .andExpect(status().isOk()).andReturn();
        assertThat(readXlsx(rc.getResponse().getContentAsByteArray())).hasSize(1);

        // 非法 report → 400；非法 type → 400
        MvcResult bad = mockMvc.perform(authGet("/api/reports/export?report=foo", token)).andReturn();
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
        MvcResult badType = mockMvc.perform(authGet("/api/reports/export?report=receivable&type=foo", token)).andReturn();
        assertThat(badType.getResponse().getStatus()).isEqualTo(400);

        // 导出记录操作日志（title=报表导出）
        Integer logs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_oper_log WHERE title = '报表导出' AND oper_url = '/api/reports/export'",
                Integer.class);
        assertThat(logs).isGreaterThanOrEqualTo(5);

        // 权限：导出须同时具备 report:export 与对应报表的查看权限（防仅凭导出权限越权导出其他报表）
        String purchaser = login("purchaser", "123456");
        mockMvc.perform(authGet("/api/reports/export?report=sales&" + range, purchaser)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/export?report=profit&" + range, purchaser)).andExpect(status().isForbidden());
        mockMvc.perform(authGet("/api/reports/export?report=purchase&" + range, purchaser)).andExpect(status().isOk());
        mockMvc.perform(authGet("/api/reports/export?report=stock-summary&" + range, purchaser)).andExpect(status().isOk());
        // 无 report:export 权限的自定义角色 → 403
        jdbcTemplate.update("INSERT INTO sys_role (role_name, role_code, sort, status) VALUES ('无报表角色', ?, 97, 1)",
                uniq("NORPT"));
        Long roleId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        String username = uniq("norpt");
        jdbcTemplate.update("INSERT INTO sys_user (username, password, nickname, status, deleted) "
                + "SELECT ?, password, '无报表权限', 1, 0 FROM sys_user WHERE id = 2", username);
        Long userId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", userId, roleId);
        String noPerm = login(username, "123456");
        mockMvc.perform(authGet("/api/reports/export?report=sales&" + range, noPerm)).andExpect(status().isForbidden());
        // 未登录 → 401
        mockMvc.perform(get("/api/reports/export?report=sales")).andExpect(status().isUnauthorized());
    }
}
