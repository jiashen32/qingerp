package com.lighterp.module.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.RedisService;
import com.lighterp.common.StrUtils;
import com.lighterp.common.enums.BizType;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.inventory.dto.FlowQuery;
import com.lighterp.module.inventory.dto.StockQuery;
import com.lighterp.module.inventory.dto.WarningQuery;
import com.lighterp.module.inventory.entity.InvFlow;
import com.lighterp.module.inventory.entity.InvStock;
import com.lighterp.module.inventory.mapper.InvFlowMapper;
import com.lighterp.module.inventory.mapper.InvStockMapper;
import com.lighterp.module.inventory.mapper.InvStockQueryMapper;
import com.lighterp.module.inventory.vo.FlowVO;
import com.lighterp.module.inventory.vo.StockItemVO;
import com.lighterp.module.inventory.vo.WarningVO;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 库存读服务：库存分页、商品库存详情、流水分页、预警分页（带 Redis 缓存）。
 */
@Service
@RequiredArgsConstructor
public class StockQueryService {

    private static final long CACHE_SECONDS = 60;

    private final InvStockMapper stockMapper;
    private final InvFlowMapper flowMapper;
    private final InvStockQueryMapper queryMapper;
    private final BasProductMapper productMapper;
    private final RedisService redis;

    public PageResult<StockItemVO> page(StockQuery q) {
        IPage<StockItemVO> p = queryMapper.selectStockPage(PageUtil.of(q.getPageNum(), q.getPageSize()),
                q.getWarehouseId(), StrUtils.like(q.getKeyword()), q.getWarnType());
        return PageResult.of(p);
    }

    /** 商品库存详情：各仓库存 + 最近 10 条流水（缓存 60 秒） */
    public ProductStockDetailVO productDetail(Long productId) {
        String key = CacheKeys.stockDetail(productId);
        ProductStockDetailVO cached = redis.getObject(key, ProductStockDetailVO.class);
        if (cached != null) {
            return cached;
        }
        BasProduct product = productMapper.selectById(productId);
        ProductStockDetailVO vo = new ProductStockDetailVO();
        if (product == null) {
            return vo;
        }
        vo.setProductId(product.getId());
        vo.setSkuNo(product.getSkuNo());
        vo.setProductName(product.getName());
        vo.setSpec(product.getSpec());
        vo.setUnit(product.getUnit());
        vo.setBarcode(product.getBarcode());
        vo.setPurchasePrice(product.getPurchasePrice());
        vo.setSalePrice(product.getSalePrice());
        vo.setMinStock(product.getMinStock());
        vo.setMaxStock(product.getMaxStock());
        List<StockItemVO> stocks = queryMapper.selectByProduct(productId);
        vo.setStocks(stocks);
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        for (StockItemVO s : stocks) {
            totalQty = totalQty.add(s.getQuantity() == null ? BigDecimal.ZERO : s.getQuantity());
            totalValue = totalValue.add(s.getStockValue() == null ? BigDecimal.ZERO : s.getStockValue());
        }
        vo.setTotalQty(totalQty.setScale(3, RoundingMode.HALF_UP));
        vo.setTotalValue(totalValue.setScale(2, RoundingMode.HALF_UP));
        vo.setFlows(recentFlows(productId, 10));
        try {
            redis.setObject(key, vo, CACHE_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException ignored) {
            // Redis 降级
        }
        return vo;
    }

    /** 单仓单商品库存（缓存旁路 60 秒） */
    public StockSnapshotVO getStock(Long warehouseId, Long productId) {
        String key = CacheKeys.stock(warehouseId, productId);
        StockSnapshotVO cached = redis.getObject(key, StockSnapshotVO.class);
        if (cached != null) {
            return cached;
        }
        InvStock s = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getWarehouseId, warehouseId).eq(InvStock::getProductId, productId));
        StockSnapshotVO vo;
        if (s == null) {
            vo = new StockSnapshotVO(warehouseId, productId, BigDecimal.ZERO, BigDecimal.ZERO);
        } else {
            vo = StockSnapshotVO.of(s);
        }
        try {
            redis.setObject(key, vo, CACHE_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException ignored) {
            // Redis 降级
        }
        return vo;
    }

    public PageResult<FlowVO> flowPage(FlowQuery q) {
        LambdaQueryWrapper<InvFlow> w = new LambdaQueryWrapper<>();
        if (q.getWarehouseId() != null) {
            w.eq(InvFlow::getWarehouseId, q.getWarehouseId());
        }
        if (q.getProductId() != null) {
            w.eq(InvFlow::getProductId, q.getProductId());
        }
        if (q.getBizType() != null) {
            w.eq(InvFlow::getBizType, q.getBizType());
        }
        LocalDateTime begin = parse(q.getBeginDate(), false);
        LocalDateTime end = parse(q.getEndDate(), true);
        if (begin != null) {
            w.ge(InvFlow::getBizDate, begin.toLocalDate());
        }
        if (end != null) {
            w.le(InvFlow::getBizDate, end.toLocalDate());
        }
        w.orderByDesc(InvFlow::getOperTime).orderByDesc(InvFlow::getId);
        IPage<InvFlow> p = flowMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        return toFlowVOs(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    /** 某商品最近 N 条流水（含名称） */
    public List<FlowVO> recentFlows(Long productId, int limit) {
        List<InvFlow> rows = flowMapper.selectList(new LambdaQueryWrapper<InvFlow>()
                .eq(InvFlow::getProductId, productId).orderByDesc(InvFlow::getOperTime).orderByDesc(InvFlow::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 50))));
        return toFlowVOs(rows, rows.size(), 1, rows.size()).getList();
    }

    public PageResult<WarningVO> warningPage(WarningQuery q) {
        String type = q.getType() == null ? "all" : q.getType();
        if (!"low".equals(type) && !"high".equals(type)) {
            type = "all";
        }
        IPage<WarningVO> p = queryMapper.selectWarningPage(PageUtil.of(q.getPageNum(), q.getPageSize()), type,
                q.getWarehouseId(), StrUtils.like(q.getKeyword()));
        return PageResult.of(p);
    }

    /** 缺货预警数（看板/简报用） */
    public long countLowWarnings() {
        return queryMapper.countLowWarnings();
    }

    private PageResult<FlowVO> toFlowVOs(List<InvFlow> rows, long total, int pageNum, int pageSize) {
        Map<Long, BasProduct> pmap = new HashMap<>();
        List<FlowVO> list = new ArrayList<>();
        for (InvFlow f : rows) {
            FlowVO vo = new FlowVO();
            vo.setId(f.getId());
            vo.setWarehouseId(f.getWarehouseId());
            vo.setProductId(f.getProductId());
            BasProduct p = pmap.computeIfAbsent(f.getProductId(), productMapper::selectById);
            if (p != null) {
                vo.setProductName(p.getName());
                vo.setSpec(p.getSpec());
                vo.setUnit(p.getUnit());
            }
            vo.setBizType(f.getBizType());
            vo.setBizTypeName(BizType.labelOf(f.getBizType()));
            vo.setBizId(f.getBizId());
            vo.setBizNo(f.getBizNo());
            vo.setBizDate(f.getBizDate());
            vo.setDirection(f.getDirection());
            vo.setQuantity(f.getQuantity());
            vo.setPrice(f.getPrice());
            vo.setAmount(f.getAmount());
            vo.setBeforeQty(f.getBeforeQty());
            vo.setAfterQty(f.getAfterQty());
            vo.setOperId(f.getOperId());
            vo.setOperName(f.getOperName());
            vo.setOperTime(f.getOperTime());
            vo.setRemark(f.getRemark());
            list.add(vo);
        }
        return PageResult.of(list, total, pageNum, pageSize);
    }

    private LocalDateTime parse(String s, boolean end) {
        if (StrUtils.isBlank(s)) {
            return null;
        }
        try {
            java.time.LocalDate d = java.time.LocalDate.parse(s.trim());
            return end ? d.atTime(23, 59, 59) : d.atStartOfDay();
        } catch (Exception e) {
            return null;
        }
    }

    @Getter
    @Setter
    public static class ProductStockDetailVO {
        private Long productId;
        private String skuNo;
        private String productName;
        private String spec;
        private String unit;
        private String barcode;
        private BigDecimal purchasePrice;
        private BigDecimal salePrice;
        private BigDecimal minStock;
        private BigDecimal maxStock;
        private BigDecimal totalQty;
        private BigDecimal totalValue;
        private List<StockItemVO> stocks = new ArrayList<>();
        private List<FlowVO> flows = new ArrayList<>();
    }
}
