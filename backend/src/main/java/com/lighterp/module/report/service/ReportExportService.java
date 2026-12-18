package com.lighterp.module.report.service;

import com.alibaba.excel.annotation.ExcelProperty;
import com.lighterp.common.BizException;
import com.lighterp.module.report.dto.ReportQuery;
import com.lighterp.module.report.vo.NamedAmountVO;
import com.lighterp.module.report.vo.ProfitRowVO;
import com.lighterp.module.report.vo.ReceivableVO;
import com.lighterp.module.report.vo.StockSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 报表导出服务：把各类报表 VO 转换为带中文表头的 EasyExcel 行（表头固定，顺序与页面一致）。
 */
@Service
@RequiredArgsConstructor
public class ReportExportService {

    private final ReportService reportService;

    /**
     * 按报表类型生成导出文件名（不含扩展名）。
     */
    public String filename(String report) {
        return switch (report) {
            case "sales" -> "销售报表";
            case "purchase" -> "采购报表";
            case "profit" -> "毛利报表";
            case "stock-summary" -> "进销存汇总";
            case "receivable" -> "应收应付";
            default -> throw new BizException("不支持的报表类型: " + report);
        };
    }

    /**
     * 按报表类型生成导出数据行；不支持的 report → 400。
     * 通过 {@link ReportService#exportData(String, ReportQuery)} 取全量数据（进销存汇总不分页、应收应付按 type）。
     */
    public List<?> rows(String report, ReportQuery q) {
        // 先校验类型（filename 内会抛 BizException）
        filename(report);
        List<?> raw = reportService.exportData(report, q == null ? new ReportQuery() : q);
        List<Object> out = new ArrayList<>();
        for (Object o : raw) {
            if (o instanceof NamedAmountVO v) {
                out.add(toNamedRow(v));
            } else if (o instanceof ProfitRowVO v) {
                out.add(toProfitRow(v));
            } else if (o instanceof StockSummaryVO v) {
                out.add(toStockRow(v));
            } else if (o instanceof ReceivableVO v) {
                out.add(toReceivableRow(v));
            }
        }
        return out;
    }

    private NamedAmountRow toNamedRow(NamedAmountVO v) {
        NamedAmountRow r = new NamedAmountRow();
        r.setName(v.getName());
        r.setQty(v.getQty());
        r.setAmount(v.getAmount());
        r.setOrderCount(v.getOrderCount());
        return r;
    }

    private ProfitRow toProfitRow(ProfitRowVO v) {
        ProfitRow r = new ProfitRow();
        r.setName(v.getName());
        r.setQty(v.getQty());
        r.setSalesAmount(v.getSalesAmount());
        r.setCostAmount(v.getCostAmount());
        r.setProfit(v.getProfit());
        r.setProfitRate(v.getProfitRate());
        return r;
    }

    private StockSummaryRow toStockRow(StockSummaryVO v) {
        StockSummaryRow r = new StockSummaryRow();
        r.setWarehouseName(v.getWarehouseName());
        r.setProductName(v.getProductName());
        r.setSpec(v.getSpec());
        r.setUnit(v.getUnit());
        r.setBeginQty(v.getBeginQty());
        r.setBeginAmount(v.getBeginAmount());
        r.setInQty(v.getInQty());
        r.setInAmount(v.getInAmount());
        r.setOutQty(v.getOutQty());
        r.setOutAmount(v.getOutAmount());
        r.setEndQty(v.getEndQty());
        r.setEndAmount(v.getEndAmount());
        return r;
    }

    private ReceivableRow toReceivableRow(ReceivableVO v) {
        ReceivableRow r = new ReceivableRow();
        r.setCode(v.getCode());
        r.setName(v.getName());
        r.setInitAmount(v.getInitAmount());
        r.setOrderAmount(v.getOrderAmount());
        r.setReturnAmount(v.getReturnAmount());
        r.setSettledAmount(v.getSettledAmount());
        r.setBalance(v.getBalance());
        return r;
    }

    /** 销售/采购报表导出行 */
    public static class NamedAmountRow {
        @ExcelProperty("名称")
        private String name;
        @ExcelProperty("数量")
        private BigDecimal qty;
        @ExcelProperty("金额")
        private BigDecimal amount;
        @ExcelProperty("单据数")
        private Integer orderCount;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public BigDecimal getQty() {
            return qty;
        }

        public void setQty(BigDecimal qty) {
            this.qty = qty;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }

        public Integer getOrderCount() {
            return orderCount;
        }

        public void setOrderCount(Integer orderCount) {
            this.orderCount = orderCount;
        }
    }

    /** 毛利报表导出行 */
    public static class ProfitRow {
        @ExcelProperty("名称")
        private String name;
        @ExcelProperty("数量")
        private BigDecimal qty;
        @ExcelProperty("净销售额")
        private BigDecimal salesAmount;
        @ExcelProperty("净成本")
        private BigDecimal costAmount;
        @ExcelProperty("毛利")
        private BigDecimal profit;
        @ExcelProperty("毛利率(%)")
        private BigDecimal profitRate;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public BigDecimal getQty() {
            return qty;
        }

        public void setQty(BigDecimal qty) {
            this.qty = qty;
        }

        public BigDecimal getSalesAmount() {
            return salesAmount;
        }

        public void setSalesAmount(BigDecimal salesAmount) {
            this.salesAmount = salesAmount;
        }

        public BigDecimal getCostAmount() {
            return costAmount;
        }

        public void setCostAmount(BigDecimal costAmount) {
            this.costAmount = costAmount;
        }

        public BigDecimal getProfit() {
            return profit;
        }

        public void setProfit(BigDecimal profit) {
            this.profit = profit;
        }

        public BigDecimal getProfitRate() {
            return profitRate;
        }

        public void setProfitRate(BigDecimal profitRate) {
            this.profitRate = profitRate;
        }
    }

    /** 进销存汇总导出行 */
    public static class StockSummaryRow {
        @ExcelProperty("仓库")
        private String warehouseName;
        @ExcelProperty("商品")
        private String productName;
        @ExcelProperty("规格")
        private String spec;
        @ExcelProperty("单位")
        private String unit;
        @ExcelProperty("期初数量")
        private BigDecimal beginQty;
        @ExcelProperty("期初金额")
        private BigDecimal beginAmount;
        @ExcelProperty("本期入库数量")
        private BigDecimal inQty;
        @ExcelProperty("本期入库金额")
        private BigDecimal inAmount;
        @ExcelProperty("本期出库数量")
        private BigDecimal outQty;
        @ExcelProperty("本期出库金额")
        private BigDecimal outAmount;
        @ExcelProperty("期末数量")
        private BigDecimal endQty;
        @ExcelProperty("期末金额")
        private BigDecimal endAmount;

        public String getWarehouseName() {
            return warehouseName;
        }

        public void setWarehouseName(String warehouseName) {
            this.warehouseName = warehouseName;
        }

        public String getProductName() {
            return productName;
        }

        public void setProductName(String productName) {
            this.productName = productName;
        }

        public String getSpec() {
            return spec;
        }

        public void setSpec(String spec) {
            this.spec = spec;
        }

        public String getUnit() {
            return unit;
        }

        public void setUnit(String unit) {
            this.unit = unit;
        }

        public BigDecimal getBeginQty() {
            return beginQty;
        }

        public void setBeginQty(BigDecimal beginQty) {
            this.beginQty = beginQty;
        }

        public BigDecimal getBeginAmount() {
            return beginAmount;
        }

        public void setBeginAmount(BigDecimal beginAmount) {
            this.beginAmount = beginAmount;
        }

        public BigDecimal getInQty() {
            return inQty;
        }

        public void setInQty(BigDecimal inQty) {
            this.inQty = inQty;
        }

        public BigDecimal getInAmount() {
            return inAmount;
        }

        public void setInAmount(BigDecimal inAmount) {
            this.inAmount = inAmount;
        }

        public BigDecimal getOutQty() {
            return outQty;
        }

        public void setOutQty(BigDecimal outQty) {
            this.outQty = outQty;
        }

        public BigDecimal getOutAmount() {
            return outAmount;
        }

        public void setOutAmount(BigDecimal outAmount) {
            this.outAmount = outAmount;
        }

        public BigDecimal getEndQty() {
            return endQty;
        }

        public void setEndQty(BigDecimal endQty) {
            this.endQty = endQty;
        }

        public BigDecimal getEndAmount() {
            return endAmount;
        }

        public void setEndAmount(BigDecimal endAmount) {
            this.endAmount = endAmount;
        }
    }

    /** 应收应付导出行 */
    public static class ReceivableRow {
        @ExcelProperty("编码")
        private String code;
        @ExcelProperty("名称")
        private String name;
        @ExcelProperty("期初")
        private BigDecimal initAmount;
        @ExcelProperty("单据金额")
        private BigDecimal orderAmount;
        @ExcelProperty("退货金额")
        private BigDecimal returnAmount;
        @ExcelProperty("已收/已付")
        private BigDecimal settledAmount;
        @ExcelProperty("余额")
        private BigDecimal balance;

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public BigDecimal getInitAmount() {
            return initAmount;
        }

        public void setInitAmount(BigDecimal initAmount) {
            this.initAmount = initAmount;
        }

        public BigDecimal getOrderAmount() {
            return orderAmount;
        }

        public void setOrderAmount(BigDecimal orderAmount) {
            this.orderAmount = orderAmount;
        }

        public BigDecimal getReturnAmount() {
            return returnAmount;
        }

        public void setReturnAmount(BigDecimal returnAmount) {
            this.returnAmount = returnAmount;
        }

        public BigDecimal getSettledAmount() {
            return settledAmount;
        }

        public void setSettledAmount(BigDecimal settledAmount) {
            this.settledAmount = settledAmount;
        }

        public BigDecimal getBalance() {
            return balance;
        }

        public void setBalance(BigDecimal balance) {
            this.balance = balance;
        }
    }
}
