package com.lighterp.module.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.RedisService;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.SeqService;
import com.lighterp.common.StrUtils;
import com.lighterp.common.enums.BizType;
import com.lighterp.common.enums.OrderStatus;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.entity.BasSupplier;
import com.lighterp.module.basic.entity.BasWarehouse;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.basic.mapper.BasSupplierMapper;
import com.lighterp.module.basic.mapper.BasWarehouseMapper;
import com.lighterp.module.inventory.service.StockCalculator;
import com.lighterp.module.inventory.service.StockChangeResult;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.lighterp.module.purchase.dto.PurReturnQuery;
import com.lighterp.module.purchase.dto.ReturnSaveRequest;
import com.lighterp.module.purchase.entity.PurOrder;
import com.lighterp.module.purchase.entity.PurOrderItem;
import com.lighterp.module.purchase.entity.PurReturn;
import com.lighterp.module.purchase.entity.PurReturnItem;
import com.lighterp.module.purchase.mapper.PurOrderItemMapper;
import com.lighterp.module.purchase.mapper.PurOrderMapper;
import com.lighterp.module.purchase.mapper.PurReturnItemMapper;
import com.lighterp.module.purchase.mapper.PurReturnMapper;
import com.lighterp.module.purchase.service.PurReturnService;
import com.lighterp.module.purchase.vo.PurReturnDetailVO;
import com.lighterp.module.purchase.vo.PurReturnVO;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购退货单服务实现。
 * 退货仓库/供应商固定取源采购单；已退数量仅统计已生效退货单；审核出库按当前均价计成本；
 * 作废时按 item.cost_price 回补库存（设计 §5.3）。
 */
@Service
@RequiredArgsConstructor
public class PurReturnServiceImpl implements PurReturnService {

    private final PurReturnMapper returnMapper;
    private final PurReturnItemMapper itemMapper;
    private final PurOrderMapper orderMapper;
    private final PurOrderItemMapper orderItemMapper;
    private final BasSupplierMapper supplierMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final RedisService redis;

    @Override
    public PageResult<PurReturnVO> page(PurReturnQuery q) {
        LambdaQueryWrapper<PurReturn> w = new LambdaQueryWrapper<>();
        if (q.getStatus() != null) {
            w.eq(PurReturn::getStatus, q.getStatus());
        }
        if (q.getSupplierId() != null) {
            w.eq(PurReturn::getSupplierId, q.getSupplierId());
        }
        if (q.getSourceOrderId() != null) {
            w.eq(PurReturn::getSourceOrderId, q.getSourceOrderId());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("return_no LIKE {0}", kw).or().apply("remark LIKE {0}", kw));
        }
        LocalDate begin = parseDate(q.getBeginDate());
        LocalDate end = parseDate(q.getEndDate());
        if (begin != null) {
            w.ge(PurReturn::getReturnDate, begin);
        }
        if (end != null) {
            w.le(PurReturn::getReturnDate, end);
        }
        w.orderByDesc(PurReturn::getCreateTime).orderByDesc(PurReturn::getId);
        Page<PurReturn> p = returnMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        Map<Long, String> names = new HashMap<>();
        List<PurReturnVO> list = new ArrayList<>();
        for (PurReturn r : p.getRecords()) {
            PurReturnVO vo = new PurReturnVO();
            fillVO(vo, r, names);
            list.add(vo);
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public PurReturnDetailVO detail(Long id) {
        PurReturn r = require(id);
        PurReturnDetailVO vo = new PurReturnDetailVO();
        fillVO(vo, r, new HashMap<>());
        List<PurReturnItem> items = itemsOf(id);
        Map<Long, BasProduct> products = productsOf(items);
        for (PurReturnItem it : items) {
            PurReturnDetailVO.Item v = new PurReturnDetailVO.Item();
            v.setId(it.getId());
            v.setSourceItemId(it.getSourceItemId());
            v.setProductId(it.getProductId());
            BasProduct prod = products.get(it.getProductId());
            if (prod != null) {
                v.setSkuNo(prod.getSkuNo());
                v.setProductName(prod.getName());
                v.setSpec(prod.getSpec());
                v.setUnit(prod.getUnit());
            }
            v.setQty(it.getQty());
            v.setPrice(it.getPrice());
            v.setAmount(it.getAmount());
            v.setCostPrice(it.getCostPrice());
            v.setCostAmount(it.getCostAmount());
            vo.getItems().add(v);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ReturnSaveRequest req) {
        PurOrder source = requireSource(req.getSourceOrderId());
        LocalDate returnDate = validate(req, source);
        List<ResolvedItem> resolved = resolveItems(req, source);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("CT", () -> returnMapper.maxReturnNo("CT" + day));
        PurReturn r = new PurReturn();
        r.setReturnNo(no);
        r.setSourceOrderId(source.getId());
        // 仓库/供应商固定取源单，忽略客户端传入
        r.setSupplierId(source.getSupplierId());
        r.setWarehouseId(source.getWarehouseId());
        r.setReturnDate(returnDate);
        r.setHandlerId(req.getHandlerId() == null ? SecurityUtils.getUserId() : req.getHandlerId());
        r.setRemark(req.getRemark());
        r.setStatus(OrderStatus.DRAFT.getCode());
        r.setDeleted(0);
        applyTotals(r, resolved);
        returnMapper.insert(r);
        saveItems(r.getId(), resolved);
        return r.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ReturnSaveRequest req) {
        PurReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的采购退货单可以修改");
        }
        PurOrder source = requireSource(req.getSourceOrderId());
        LocalDate returnDate = validate(req, source);
        List<ResolvedItem> resolved = resolveItems(req, source);
        r.setSourceOrderId(source.getId());
        r.setSupplierId(source.getSupplierId());
        r.setWarehouseId(source.getWarehouseId());
        r.setReturnDate(returnDate);
        if (req.getHandlerId() != null) {
            r.setHandlerId(req.getHandlerId());
        }
        r.setRemark(req.getRemark());
        applyTotals(r, resolved);
        returnMapper.updateById(r);
        itemMapper.delete(new LambdaQueryWrapper<PurReturnItem>().eq(PurReturnItem::getReturnId, id));
        saveItems(id, resolved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PurReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的采购退货单可以删除");
        }
        returnMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<PurReturnItem>().eq(PurReturnItem::getReturnId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PurReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        // 锁原采购单行复核可退数量（防并发超退）
        PurOrder source = orderMapper.selectForUpdate(r.getSourceOrderId());
        if (source == null || source.getStatus() == null || source.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("原采购单未生效，不能退货");
        }
        List<PurReturnItem> items = itemsOf(id);
        if (items.isEmpty()) {
            throw new BizException("退货单没有明细");
        }
        // 按商品聚合比较：原单该商品数量 − 已生效退货同商品数量 ≥ 本单该商品数量
        Map<Long, BigDecimal> origByProduct = new LinkedHashMap<>();
        for (PurOrderItem oi : orderItemMapper.selectList(new LambdaQueryWrapper<PurOrderItem>()
                .eq(PurOrderItem::getOrderId, source.getId()))) {
            origByProduct.merge(oi.getProductId(), oi.getQty(), BigDecimal::add);
        }
        Map<Long, BigDecimal> reqByProduct = new LinkedHashMap<>();
        for (PurReturnItem it : items) {
            reqByProduct.merge(it.getProductId(), it.getQty(), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> e : reqByProduct.entrySet()) {
            BigDecimal orig = origByProduct.getOrDefault(e.getKey(), BigDecimal.ZERO);
            BigDecimal returned = itemMapper.sumEffectiveReturned(source.getId(), e.getKey());
            BigDecimal remain = orig.subtract(returned == null ? BigDecimal.ZERO : returned);
            if (e.getValue().compareTo(remain) > 0) {
                throw new BizException("退货数量超过可退数量（商品ID " + e.getKey() + "，可退 " + remain.stripTrailingZeros().toPlainString() + "）");
            }
        }
        // 按商品升序出库，按当前均价计成本
        List<PurReturnItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(PurReturnItem::getProductId));
        LocalDate bizDate = r.getReturnDate() == null ? LocalDate.now() : r.getReturnDate();
        for (PurReturnItem it : sorted) {
            StockChangeResult res = stockService.stockOut(new StockCommand(r.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), null, BizType.PURCHASE_RETURN, r.getId(),
                    r.getReturnNo(), bizDate, "采购退货"));
            it.setCostPrice(res.price());
            it.setCostAmount(res.amount());
            itemMapper.updateById(it);
        }
        r.setStatus(OrderStatus.EFFECTIVE.getCode());
        r.setAuditBy(SecurityUtils.getUserId());
        r.setAuditTime(LocalDateTime.now());
        returnMapper.updateById(r);
        evictReportCache();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidOrder(Long id) {
        PurReturn r = lock(id);
        if (r.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的采购退货单可以作废");
        }
        List<PurReturnItem> sorted = new ArrayList<>(itemsOf(id));
        sorted.sort(Comparator.comparing(PurReturnItem::getProductId));
        LocalDate bizDate = r.getReturnDate() == null ? LocalDate.now() : r.getReturnDate();
        for (PurReturnItem it : sorted) {
            // 按退货时记录的成本价回补库存
            stockService.stockIn(new StockCommand(r.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), it.getCostPrice(),
                    BizType.PURCHASE_RETURN, r.getId(), r.getReturnNo(), bizDate, "采购退货单作废冲销"));
        }
        r.setStatus(OrderStatus.VOIDED.getCode());
        returnMapper.updateById(r);
        evictReportCache();
    }

    // ---------------- 内部 ----------------

    private PurOrder requireSource(Long sourceOrderId) {
        PurOrder source = orderMapper.selectById(sourceOrderId);
        if (source == null) {
            throw new BizException("原采购单不存在");
        }
        if (source.getStatus() == null || source.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("原采购单未生效，不能退货");
        }
        return source;
    }

    private LocalDate validate(ReturnSaveRequest req, PurOrder source) {
        LocalDate returnDate = req.getReturnDate() == null ? LocalDate.now() : req.getReturnDate();
        if (returnDate.isAfter(LocalDate.now())) {
            throw new BizException("退货日期不能晚于今天");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new BizException("退货明细不能为空");
        }
        return returnDate;
    }

    /** 校验明细并匹配原单明细（sourceItemId 可空时按商品匹配源单第一行），同时校验不超过可退数量 */
    private List<ResolvedItem> resolveItems(ReturnSaveRequest req, PurOrder source) {
        List<PurOrderItem> sourceItems = orderItemMapper.selectList(new LambdaQueryWrapper<PurOrderItem>()
                .eq(PurOrderItem::getOrderId, source.getId()).orderByAsc(PurOrderItem::getId));
        Map<Long, PurOrderItem> byId = new HashMap<>();
        Map<Long, PurOrderItem> byProduct = new HashMap<>();
        Map<Long, BigDecimal> origByProduct = new LinkedHashMap<>();
        for (PurOrderItem si : sourceItems) {
            byId.put(si.getId(), si);
            byProduct.putIfAbsent(si.getProductId(), si);
            origByProduct.merge(si.getProductId(), si.getQty(), BigDecimal::add);
        }
        List<ResolvedItem> out = new ArrayList<>();
        for (ReturnSaveRequest.Item it : req.getItems()) {
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException("退货数量必须大于 0");
            }
            if (it.getQty().scale() > 3) {
                throw new BizException("退货数量最多 3 位小数");
            }
            if (it.getPrice() == null || it.getPrice().signum() < 0) {
                throw new BizException("退货单价不能为负数");
            }
            if (it.getPrice().scale() > 4) {
                throw new BizException("退货单价最多 4 位小数");
            }
            PurOrderItem src = it.getSourceItemId() != null ? byId.get(it.getSourceItemId()) : byProduct.get(it.getProductId());
            if (src == null || !src.getProductId().equals(it.getProductId())) {
                throw new BizException("退货商品不在原采购单中: " + it.getProductId());
            }
            out.add(new ResolvedItem(src.getId(), it.getProductId(), it.getQty(), it.getPrice()));
        }
        // 超量校验：按商品汇总，本单数量 ≤ 原单该商品数量 − 已生效退货数量
        Map<Long, BigDecimal> reqByProduct = new LinkedHashMap<>();
        for (ResolvedItem it : out) {
            reqByProduct.merge(it.productId(), it.qty(), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> e : reqByProduct.entrySet()) {
            BigDecimal orig = origByProduct.getOrDefault(e.getKey(), BigDecimal.ZERO);
            BigDecimal returned = itemMapper.sumEffectiveReturned(source.getId(), e.getKey());
            BigDecimal remain = orig.subtract(returned == null ? BigDecimal.ZERO : returned);
            if (e.getValue().compareTo(remain) > 0) {
                throw new BizException("退货数量超过可退数量（商品ID " + e.getKey() + "，可退 " + remain.stripTrailingZeros().toPlainString() + "）");
            }
        }
        return out;
    }

    private void applyTotals(PurReturn r, List<ResolvedItem> items) {
        BigDecimal qty = BigDecimal.ZERO;
        BigDecimal amount = BigDecimal.ZERO;
        for (ResolvedItem it : items) {
            qty = qty.add(it.qty());
            amount = amount.add(StockCalculator.lineAmount(it.qty(), it.price()));
        }
        r.setTotalQty(qty.setScale(3, RoundingMode.HALF_UP));
        r.setTotalAmount(amount.setScale(2, RoundingMode.HALF_UP));
    }

    private void saveItems(Long returnId, List<ResolvedItem> items) {
        for (ResolvedItem it : items) {
            BigDecimal qty = it.qty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal price = it.price().setScale(4, RoundingMode.HALF_UP);
            PurReturnItem e = new PurReturnItem();
            e.setReturnId(returnId);
            e.setSourceItemId(it.sourceItemId());
            e.setProductId(it.productId());
            e.setQty(qty);
            e.setPrice(price);
            e.setAmount(StockCalculator.lineAmount(qty, price));
            itemMapper.insert(e);
        }
    }

    private PurReturn lock(Long id) {
        PurReturn r = returnMapper.selectForUpdate(id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "采购退货单不存在");
        }
        return r;
    }

    private PurReturn require(Long id) {
        PurReturn r = returnMapper.selectById(id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "采购退货单不存在");
        }
        return r;
    }

    private List<PurReturnItem> itemsOf(Long returnId) {
        return itemMapper.selectList(new LambdaQueryWrapper<PurReturnItem>()
                .eq(PurReturnItem::getReturnId, returnId).orderByAsc(PurReturnItem::getId));
    }

    private Map<Long, BasProduct> productsOf(List<PurReturnItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (PurReturnItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private void fillVO(PurReturnVO vo, PurReturn r, Map<Long, String> names) {
        vo.setId(r.getId());
        vo.setReturnNo(r.getReturnNo());
        vo.setSourceOrderId(r.getSourceOrderId());
        PurOrder src = orderMapper.selectById(r.getSourceOrderId());
        vo.setSourceOrderNo(src == null ? null : src.getOrderNo());
        vo.setSupplierId(r.getSupplierId());
        BasSupplier s = supplierMapper.selectById(r.getSupplierId());
        vo.setSupplierName(s == null ? null : s.getName());
        vo.setWarehouseId(r.getWarehouseId());
        BasWarehouse w = warehouseMapper.selectById(r.getWarehouseId());
        vo.setWarehouseName(w == null ? null : w.getName());
        vo.setReturnDate(r.getReturnDate());
        vo.setHandlerId(r.getHandlerId());
        vo.setHandlerName(userName(r.getHandlerId(), names));
        vo.setTotalQty(r.getTotalQty());
        vo.setTotalAmount(r.getTotalAmount());
        vo.setStatus(r.getStatus());
        vo.setStatusName(statusLabel(r.getStatus()));
        vo.setRemark(r.getRemark());
        vo.setAuditBy(r.getAuditBy());
        vo.setAuditTime(r.getAuditTime());
        vo.setCreateBy(r.getCreateBy());
        vo.setCreateByName(userName(r.getCreateBy(), names));
        vo.setCreateTime(r.getCreateTime());
    }

    private String userName(Long uid, Map<Long, String> cache) {
        if (uid == null) {
            return null;
        }
        return cache.computeIfAbsent(uid, id -> {
            SysUser u = userMapper.selectById(id);
            if (u == null) {
                return null;
            }
            return StrUtils.isNotBlank(u.getNickname()) ? u.getNickname() : u.getUsername();
        });
    }

    private LocalDate parseDate(String s) {
        if (StrUtils.isBlank(s)) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }

    public static String statusLabel(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "已退货";
            case 2 -> "已作废";
            default -> "";
        };
    }

    private record ResolvedItem(Long sourceItemId, Long productId, BigDecimal qty, BigDecimal price) {
    }
}
