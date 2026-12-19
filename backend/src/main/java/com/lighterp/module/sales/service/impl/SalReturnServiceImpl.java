package com.lighterp.module.sales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.RedisService;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.SeqService;
import com.lighterp.common.StrUtils;
import com.lighterp.common.enums.BizType;
import com.lighterp.common.enums.OrderStatus;
import com.lighterp.module.basic.entity.BasCustomer;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.entity.BasWarehouse;
import com.lighterp.module.basic.mapper.BasCustomerMapper;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.basic.mapper.BasWarehouseMapper;
import com.lighterp.module.inventory.service.StockCalculator;
import com.lighterp.module.inventory.service.StockChangeResult;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.lighterp.module.sales.dto.SalReturnQuery;
import com.lighterp.module.sales.dto.SalReturnSaveRequest;
import com.lighterp.module.sales.entity.SalOrder;
import com.lighterp.module.sales.entity.SalOrderItem;
import com.lighterp.module.sales.entity.SalReturn;
import com.lighterp.module.sales.entity.SalReturnItem;
import com.lighterp.module.sales.mapper.SalOrderItemMapper;
import com.lighterp.module.sales.mapper.SalOrderMapper;
import com.lighterp.module.sales.mapper.SalReturnItemMapper;
import com.lighterp.module.sales.mapper.SalReturnMapper;
import com.lighterp.module.sales.service.SalReturnService;
import com.lighterp.module.sales.vo.SalReturnDetailVO;
import com.lighterp.module.sales.vo.SalReturnVO;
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
 * 销售退货单服务实现：须关联已生效销售出库单；仓库/客户固定取原单；
 * 审核入库成本取原销售明细的 cost_price（为空时走自动价）；作废反向出库（设计 §5.5）。
 */
@Service
@RequiredArgsConstructor
public class SalReturnServiceImpl implements SalReturnService {

    private final SalReturnMapper returnMapper;
    private final SalReturnItemMapper itemMapper;
    private final SalOrderMapper orderMapper;
    private final SalOrderItemMapper orderItemMapper;
    private final BasCustomerMapper customerMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final RedisService redis;

    @Override
    public PageResult<SalReturnVO> page(SalReturnQuery q) {
        LambdaQueryWrapper<SalReturn> w = new LambdaQueryWrapper<>();
        if (q.getStatus() != null) {
            w.eq(SalReturn::getStatus, q.getStatus());
        }
        if (q.getCustomerId() != null) {
            w.eq(SalReturn::getCustomerId, q.getCustomerId());
        }
        if (q.getSourceOrderId() != null) {
            w.eq(SalReturn::getSourceOrderId, q.getSourceOrderId());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("return_no LIKE {0}", kw).or().apply("remark LIKE {0}", kw));
        }
        LocalDate begin = parseDate(q.getBeginDate());
        LocalDate end = parseDate(q.getEndDate());
        if (begin != null) {
            w.ge(SalReturn::getReturnDate, begin);
        }
        if (end != null) {
            w.le(SalReturn::getReturnDate, end);
        }
        w.orderByDesc(SalReturn::getCreateTime).orderByDesc(SalReturn::getId);
        Page<SalReturn> p = returnMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        Map<Long, String> names = new HashMap<>();
        List<SalReturnVO> list = new ArrayList<>();
        for (SalReturn r : p.getRecords()) {
            SalReturnVO vo = new SalReturnVO();
            fillVO(vo, r, names);
            list.add(vo);
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public SalReturnDetailVO detail(Long id) {
        SalReturn r = require(id);
        SalReturnDetailVO vo = new SalReturnDetailVO();
        fillVO(vo, r, new HashMap<>());
        List<SalReturnItem> items = itemsOf(id);
        Map<Long, BasProduct> products = productsOf(items);
        for (SalReturnItem it : items) {
            SalReturnDetailVO.Item v = new SalReturnDetailVO.Item();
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
    public Long create(SalReturnSaveRequest req) {
        SalOrder source = requireSource(req.getSourceOrderId());
        LocalDate returnDate = validate(req);
        List<ResolvedItem> resolved = resolveItems(req, source);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("XT", () -> returnMapper.maxReturnNo("XT" + day));
        SalReturn r = new SalReturn();
        r.setReturnNo(no);
        r.setSourceOrderId(source.getId());
        // 仓库/客户固定取源单，忽略客户端传入
        r.setCustomerId(source.getCustomerId());
        r.setWarehouseId(source.getWarehouseId());
        r.setReturnDate(returnDate);
        r.setSalespersonId(req.getSalespersonId() == null ? source.getSalespersonId() : req.getSalespersonId());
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
    public void update(Long id, SalReturnSaveRequest req) {
        SalReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的销售退货单可以修改");
        }
        SalOrder source = requireSource(req.getSourceOrderId());
        LocalDate returnDate = validate(req);
        List<ResolvedItem> resolved = resolveItems(req, source);
        r.setSourceOrderId(source.getId());
        r.setCustomerId(source.getCustomerId());
        r.setWarehouseId(source.getWarehouseId());
        r.setReturnDate(returnDate);
        if (req.getSalespersonId() != null) {
            r.setSalespersonId(req.getSalespersonId());
        }
        r.setRemark(req.getRemark());
        applyTotals(r, resolved);
        returnMapper.updateById(r);
        itemMapper.delete(new LambdaQueryWrapper<SalReturnItem>().eq(SalReturnItem::getReturnId, id));
        saveItems(id, resolved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SalReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的销售退货单可以删除");
        }
        returnMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<SalReturnItem>().eq(SalReturnItem::getReturnId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        SalReturn r = lock(id);
        if (r.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        // 锁原销售单行复核可退数量（防并发超退）
        SalOrder source = orderMapper.selectForUpdate(r.getSourceOrderId());
        if (source == null || source.getStatus() == null || source.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("原销售单未生效，不能退货");
        }
        List<SalReturnItem> items = itemsOf(id);
        if (items.isEmpty()) {
            throw new BizException("退货单没有明细");
        }
        List<SalOrderItem> sourceItems = orderItemMapper.selectList(new LambdaQueryWrapper<SalOrderItem>()
                .eq(SalOrderItem::getOrderId, source.getId()));
        Map<Long, BigDecimal> origByProduct = new LinkedHashMap<>();
        Map<Long, BigDecimal> costByProduct = new HashMap<>();
        for (SalOrderItem oi : sourceItems) {
            origByProduct.merge(oi.getProductId(), oi.getQty(), BigDecimal::add);
            costByProduct.putIfAbsent(oi.getProductId(), oi.getCostPrice());
        }
        Map<Long, BigDecimal> reqByProduct = new LinkedHashMap<>();
        for (SalReturnItem it : items) {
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
        // 按商品升序入库，成本取原销售明细 cost_price（为空/≤0 时走自动价）
        List<SalReturnItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(SalReturnItem::getProductId));
        LocalDate bizDate = r.getReturnDate() == null ? LocalDate.now() : r.getReturnDate();
        for (SalReturnItem it : sorted) {
            BigDecimal cost = it.getCostPrice() != null ? it.getCostPrice() : costByProduct.get(it.getProductId());
            BigDecimal price = cost != null && cost.signum() > 0 ? cost.setScale(4, RoundingMode.HALF_UP) : null;
            StockChangeResult res = stockService.stockIn(new StockCommand(r.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), price, BizType.SALES_RETURN, r.getId(),
                    r.getReturnNo(), bizDate, "销售退货"));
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
        SalReturn r = lock(id);
        if (r.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的销售退货单可以作废");
        }
        List<SalReturnItem> sorted = new ArrayList<>(itemsOf(id));
        sorted.sort(Comparator.comparing(SalReturnItem::getProductId));
        LocalDate bizDate = r.getReturnDate() == null ? LocalDate.now() : r.getReturnDate();
        for (SalReturnItem it : sorted) {
            // 反向出库（库存不足则整单回滚）
            stockService.stockOut(new StockCommand(r.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), null, BizType.SALES_RETURN, r.getId(),
                    r.getReturnNo(), bizDate, "销售退货单作废冲销"));
        }
        r.setStatus(OrderStatus.VOIDED.getCode());
        returnMapper.updateById(r);
        evictReportCache();
    }

    // ---------------- 内部 ----------------

    private SalOrder requireSource(Long sourceOrderId) {
        SalOrder source = orderMapper.selectById(sourceOrderId);
        if (source == null) {
            throw new BizException("原销售单不存在");
        }
        if (source.getStatus() == null || source.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("原销售单未生效，不能退货");
        }
        return source;
    }

    private LocalDate validate(SalReturnSaveRequest req) {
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
    private List<ResolvedItem> resolveItems(SalReturnSaveRequest req, SalOrder source) {
        List<SalOrderItem> sourceItems = orderItemMapper.selectList(new LambdaQueryWrapper<SalOrderItem>()
                .eq(SalOrderItem::getOrderId, source.getId()).orderByAsc(SalOrderItem::getId));
        Map<Long, SalOrderItem> byId = new HashMap<>();
        Map<Long, SalOrderItem> byProduct = new HashMap<>();
        Map<Long, BigDecimal> origByProduct = new LinkedHashMap<>();
        for (SalOrderItem si : sourceItems) {
            byId.put(si.getId(), si);
            byProduct.putIfAbsent(si.getProductId(), si);
            origByProduct.merge(si.getProductId(), si.getQty(), BigDecimal::add);
        }
        List<ResolvedItem> out = new ArrayList<>();
        for (SalReturnSaveRequest.Item it : req.getItems()) {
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
            SalOrderItem src = it.getSourceItemId() != null ? byId.get(it.getSourceItemId()) : byProduct.get(it.getProductId());
            if (src == null || !src.getProductId().equals(it.getProductId())) {
                throw new BizException("退货商品不在原销售单中: " + it.getProductId());
            }
            out.add(new ResolvedItem(src.getId(), it.getProductId(), it.getQty(), it.getPrice(),
                    src.getCostPrice()));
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
                throw new BizException("退货数量超过可退数量（商品ID " + e.getKey() + "，可退 "
                        + remain.stripTrailingZeros().toPlainString() + "）");
            }
        }
        return out;
    }

    private void applyTotals(SalReturn r, List<ResolvedItem> items) {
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
            SalReturnItem e = new SalReturnItem();
            e.setReturnId(returnId);
            e.setSourceItemId(it.sourceItemId());
            e.setProductId(it.productId());
            e.setQty(qty);
            e.setPrice(price);
            e.setAmount(StockCalculator.lineAmount(qty, price));
            itemMapper.insert(e);
        }
    }

    private SalReturn lock(Long id) {
        SalReturn r = returnMapper.selectForUpdate(id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "销售退货单不存在");
        }
        return r;
    }

    private SalReturn require(Long id) {
        SalReturn r = returnMapper.selectById(id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "销售退货单不存在");
        }
        return r;
    }

    private List<SalReturnItem> itemsOf(Long returnId) {
        return itemMapper.selectList(new LambdaQueryWrapper<SalReturnItem>()
                .eq(SalReturnItem::getReturnId, returnId).orderByAsc(SalReturnItem::getId));
    }

    private Map<Long, BasProduct> productsOf(List<SalReturnItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (SalReturnItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private void fillVO(SalReturnVO vo, SalReturn r, Map<Long, String> names) {
        vo.setId(r.getId());
        vo.setReturnNo(r.getReturnNo());
        vo.setSourceOrderId(r.getSourceOrderId());
        SalOrder src = orderMapper.selectById(r.getSourceOrderId());
        vo.setSourceOrderNo(src == null ? null : src.getOrderNo());
        vo.setCustomerId(r.getCustomerId());
        BasCustomer c = customerMapper.selectById(r.getCustomerId());
        vo.setCustomerName(c == null ? null : c.getName());
        vo.setWarehouseId(r.getWarehouseId());
        BasWarehouse w = warehouseMapper.selectById(r.getWarehouseId());
        vo.setWarehouseName(w == null ? null : w.getName());
        vo.setReturnDate(r.getReturnDate());
        vo.setSalespersonId(r.getSalespersonId());
        vo.setSalespersonName(userName(r.getSalespersonId(), names));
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

    private record ResolvedItem(Long sourceItemId, Long productId, BigDecimal qty, BigDecimal price,
                                BigDecimal costPrice) {
    }

    /** 销售退货影响看板/简报，审核/作废后清缓存 */
    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }
}
