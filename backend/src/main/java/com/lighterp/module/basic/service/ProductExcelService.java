package com.lighterp.module.basic.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.common.BizException;
import com.lighterp.module.basic.entity.BasCategory;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.mapper.BasCategoryMapper;
import com.lighterp.module.basic.mapper.BasProductMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 商品 Excel 导入导出服务。
 */
@Service
@RequiredArgsConstructor
public class ProductExcelService {

    public static final String[] IMPORT_HEADERS = {
            "商品编码*", "商品名称*", "分类名称", "规格", "单位", "条码", "参考进价", "参考售价", "库存下限", "库存上限", "备注"};

    private final BasProductMapper productMapper;
    private final BasCategoryMapper categoryMapper;

    @Getter
    @Setter
    public static class ImportResult {
        private int successCount;
        private int failCount;
        private List<RowError> errors = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class RowError {
        private int row;
        private String message;

        public RowError() {
        }

        public RowError(int row, String message) {
            this.row = row;
            this.message = message;
        }
    }

    /** 导出表头（供前端模板下载与导出共用） */
    public static class ProductExportRow {
        @com.alibaba.excel.annotation.ExcelProperty("商品编码")
        private String skuNo;
        @com.alibaba.excel.annotation.ExcelProperty("商品名称")
        private String name;
        @com.alibaba.excel.annotation.ExcelProperty("分类名称")
        private String categoryName;
        @com.alibaba.excel.annotation.ExcelProperty("规格")
        private String spec;
        @com.alibaba.excel.annotation.ExcelProperty("单位")
        private String unit;
        @com.alibaba.excel.annotation.ExcelProperty("条码")
        private String barcode;
        @com.alibaba.excel.annotation.ExcelProperty("参考进价")
        private BigDecimal purchasePrice;
        @com.alibaba.excel.annotation.ExcelProperty("参考售价")
        private BigDecimal salePrice;
        @com.alibaba.excel.annotation.ExcelProperty("库存下限")
        private BigDecimal minStock;
        @com.alibaba.excel.annotation.ExcelProperty("库存上限")
        private BigDecimal maxStock;
        @com.alibaba.excel.annotation.ExcelProperty("备注")
        private String remark;

        public String getSkuNo() {
            return skuNo;
        }

        public void setSkuNo(String skuNo) {
            this.skuNo = skuNo;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getCategoryName() {
            return categoryName;
        }

        public void setCategoryName(String categoryName) {
            this.categoryName = categoryName;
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

        public String getBarcode() {
            return barcode;
        }

        public void setBarcode(String barcode) {
            this.barcode = barcode;
        }

        public BigDecimal getPurchasePrice() {
            return purchasePrice;
        }

        public void setPurchasePrice(BigDecimal purchasePrice) {
            this.purchasePrice = purchasePrice;
        }

        public BigDecimal getSalePrice() {
            return salePrice;
        }

        public void setSalePrice(BigDecimal salePrice) {
            this.salePrice = salePrice;
        }

        public BigDecimal getMinStock() {
            return minStock;
        }

        public void setMinStock(BigDecimal minStock) {
            this.minStock = minStock;
        }

        public BigDecimal getMaxStock() {
            return maxStock;
        }

        public void setMaxStock(BigDecimal maxStock) {
            this.maxStock = maxStock;
        }

        public String getRemark() {
            return remark;
        }

        public void setRemark(String remark) {
            this.remark = remark;
        }
    }

    public List<ProductExportRow> exportRows() {
        List<BasProduct> products = productMapper.selectList(new LambdaQueryWrapper<BasProduct>().orderByAsc(BasProduct::getId));
        Map<Long, String> cats = new HashMap<>();
        for (BasCategory c : categoryMapper.selectList(null)) {
            cats.put(c.getId(), c.getName());
        }
        List<ProductExportRow> rows = new ArrayList<>();
        for (BasProduct p : products) {
            ProductExportRow r = new ProductExportRow();
            r.setSkuNo(p.getSkuNo());
            r.setName(p.getName());
            r.setCategoryName(p.getCategoryId() == null ? null : cats.get(p.getCategoryId()));
            r.setSpec(p.getSpec());
            r.setUnit(p.getUnit());
            r.setBarcode(p.getBarcode());
            r.setPurchasePrice(p.getPurchasePrice());
            r.setSalePrice(p.getSalePrice());
            r.setMinStock(p.getMinStock());
            r.setMaxStock(p.getMaxStock());
            r.setRemark(p.getRemark());
            rows.add(r);
        }
        return rows;
    }

    @Transactional(rollbackFor = Exception.class)
    public ImportResult importExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要导入的 Excel 文件");
        }
        String fn = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!fn.endsWith(".xlsx") && !fn.endsWith(".xls")) {
            throw new BizException("仅支持 .xlsx 或 .xls 文件");
        }
        Set<String> existingSkus = new HashSet<>();
        for (BasProduct p : productMapper.selectList(new LambdaQueryWrapper<BasProduct>().select(BasProduct::getSkuNo))) {
            existingSkus.add(p.getSkuNo());
        }
        Set<String> seenInFile = new HashSet<>();
        Map<String, Long> catMap = new HashMap<>();
        for (BasCategory c : categoryMapper.selectList(new LambdaQueryWrapper<BasCategory>().eq(BasCategory::getParentId, 0L))) {
            catMap.put(c.getName(), c.getId());
        }
        ImportResult result = new ImportResult();
        List<RowData> rows = new ArrayList<>();
        try {
            EasyExcel.read(file.getInputStream(), new RowListener(rows)).sheet().headRowNumber(1).doRead();
        } catch (IOException e) {
            throw new BizException("Excel 读取失败");
        } catch (RuntimeException e) {
            throw new BizException("Excel 解析失败，请检查文件格式");
        }
        int rowNo = 1;
        for (RowData rd : rows) {
            rowNo = rd.rowNum;
            List<String> errs = new ArrayList<>();
            String sku = trim(rd.col(0));
            String name = trim(rd.col(1));
            String catName = trim(rd.col(2));
            String spec = trim(rd.col(3));
            String unit = trim(rd.col(4));
            String barcode = trim(rd.col(5));
            String remark = trim(rd.col(10));
            if (sku.isEmpty()) {
                errs.add("商品编码不能为空");
            } else if (existingSkus.contains(sku)) {
                errs.add("商品编码已存在：" + sku);
            } else if (!seenInFile.add(sku)) {
                errs.add("文件内商品编码重复：" + sku);
            }
            if (name.isEmpty()) {
                errs.add("商品名称不能为空");
            }
            BigDecimal purchase = parseDecimal(rd.col(6), "参考进价", errs);
            BigDecimal sale = parseDecimal(rd.col(7), "参考售价", errs);
            BigDecimal min = parseDecimal(rd.col(8), "库存下限", errs);
            BigDecimal max = parseDecimal(rd.col(9), "库存上限", errs);
            if (purchase.signum() < 0 || sale.signum() < 0 || min.signum() < 0 || max.signum() < 0) {
                errs.add("价格与库存上下限不能为负数");
            }
            if (!errs.isEmpty()) {
                result.getErrors().add(new RowError(rowNo, String.join("；", errs)));
                result.setFailCount(result.getFailCount() + 1);
                continue;
            }
            Long catId = null;
            if (!catName.isEmpty()) {
                catId = catMap.get(catName);
                if (catId == null) {
                    BasCategory c = new BasCategory();
                    c.setParentId(0L);
                    c.setName(catName);
                    c.setSort(0);
                    c.setStatus(1);
                    c.setDeleted(0);
                    categoryMapper.insert(c);
                    catId = c.getId();
                    catMap.put(catName, catId);
                }
            }
            BasProduct p = new BasProduct();
            p.setSkuNo(sku);
            p.setName(name);
            p.setCategoryId(catId);
            p.setSpec(emptyToNull(spec));
            p.setUnit(emptyToNull(unit));
            p.setBarcode(emptyToNull(barcode));
            p.setPurchasePrice(purchase);
            p.setSalePrice(sale);
            p.setMinStock(min);
            p.setMaxStock(max);
            p.setStatus(1);
            p.setRemark(emptyToNull(remark));
            p.setDeleted(0);
            productMapper.insert(p);
            result.setSuccessCount(result.getSuccessCount() + 1);
        }
        if (rows.isEmpty()) {
            throw new BizException("导入文件为空，请使用模板填写数据");
        }
        return result;
    }

    private BigDecimal parseDecimal(String s, String label, List<String> errs) {
        String v = trim(s);
        if (v.isEmpty()) {
            return BigDecimal.ZERO;
        }
        try {
            BigDecimal d = new BigDecimal(v);
            if (d.scale() > 4) {
                errs.add(label + "最多 4 位小数");
            }
            return d;
        } catch (NumberFormatException e) {
            errs.add(label + "不是有效数字：" + v);
            return BigDecimal.ZERO;
        }
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** 行数据收集器 */
    public static class RowListener extends AnalysisEventListener<Map<Integer, String>> {
        private final List<RowData> out;
        private final Map<Integer, String> headerMap = new HashMap<>();

        public RowListener(List<RowData> out) {
            this.out = out;
        }

        @Override
        public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
            headMap.forEach((k, v) -> headerMap.put(k, v.getStringValue()));
        }

        @Override
        public void invoke(Map<Integer, String> data, AnalysisContext context) {
            RowData rd = new RowData();
            rd.rowNum = context.readRowHolder().getRowIndex() + 1;
            rd.cols = data;
            out.add(rd);
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
        }
    }

    public static class RowData {
        public int rowNum;
        public Map<Integer, String> cols;

        public String col(int i) {
            return cols == null ? null : cols.get(i);
        }
    }
}
