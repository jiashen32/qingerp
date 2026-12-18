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
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.finance.service.FinancePaymentService;
import com.lighterp.module.inventory.service.StockCalculator;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.lighterp.module.purchase.dto.PurOrderQuery;
import com.lighterp.module.purchase.dto.PurOrderSaveRequest;
import com.lighterp.module.purchase.entity.PurOrder;
import com.lighterp.module.purchase.entity.PurOrderItem;
import com.lighterp.module.purchase.entity.PurReturn;
import com.lighterp.module.purchase.mapper.PurOrderItemMapper;
import com.lighterp.module.purchase.mapper.PurOrderMapper;
import com.lighterp.module.purchase.mapper.PurReturnItemMapper;
import com.lighterp.module.purchase.mapper.PurReturnMapper;
import com.lighterp.module.purchase.service.PurOrderService;
import com.lighterp.module.purchase.vo.PurOrderDetailVO;
import com.lighterp.module.purchase.vo.PurOrderVO;
import com.lighterp.module.purchase.vo.ReturnableItemVO;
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
import java.util.List;
import java.util.Map;

/**
 * 采购入库单服务实现。
 * 审核：按 (warehouseId, productId) 升序 stockIn（移动加权平均）；作废：反向 stockOut 冲销。
 */
@Service
@RequiredArgsConstructor
public class PurOrderServiceImpl implements PurOrderService {

    private final PurOrderMapper orderMapper;
    private final PurOrderItemMapper itemMapper;
    private final PurReturnMapper returnMapper;
    private final PurReturnItemMapper returnItemMapper;
    private final BasSupplierMapper supplierMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final FinancePaymentService financePaymentService;
    private final RedisService redis;

    @Override
    public PageResult<PurOrderVO> page(PurOrderQuery q) {
        LambdaQueryWrapper<PurOrder> w = new LambdaQueryWrapper<>();
        if (q.getStatus() != null) {
            w.eq(PurOrder::getStatus, q.getStatus());
        }
        if (q.getSupplierId() != null) {
            w.eq(PurOrder::getSupplierId, q.getSupplierId());
        }
        if (q.getWarehouseId() != null) {
            w.eq(PurOrder::getWarehouseId, q.getWarehouseId());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("order_no LIKE {0}", kw).or().apply("remark LIKE {0}", kw));
        }
        LocalDate begin = parseDate(q.getBeginDate());
        LocalDate end = parseDate(q.getEndDate());
        if (begin != null) {
            w.ge(PurOrder::getOrderDate, begin);
        }
        if (end != null) {
            w.le(PurOrder::getOrderDate, end);
        }
        w.orderByDesc(PurOrder::getCreateTime).orderByDesc(PurOrder::getId);
        Page<PurOrder> p = orderMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<PurOrderVO> list = new ArrayList<>();
        Map<Long, String> names = new HashMap<>();
        for (PurOrder o : p.getRecords()) {
            PurOrderVO vo = new PurOrderVO();
            fillVO(vo, o, names);
            list.add(vo);
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public PurOrderDetailVO detail(Long id) {
        PurOrder o = require(id);
        Map<Long, String> names = new HashMap<>();
        PurOrderDetailVO vo = new PurOrderDetailVO();
        fillVO(vo, o, names);
        List<PurOrderItem> items = itemsOf(id);
        Map<Long, BasProduct> products = productsOf(items);
        List<ReturnableItemVO> returnable = returnableOf(o, items, products);
        for (int i = 0; i < items.size(); i++) {
            PurOrderItem it = items.get(i);
            ReturnableItemVO ri = returnable.get(i);
            PurOrderDetailVO.Item v = new PurOrderDetailVO.Item();
            v.setId(it.getId());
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
            v.setReturnedQty(ri.getReturnedQty());
            v.setReturnableQty(ri.getReturnableQty());
            v.setRemark(it.getRemark());
            vo.getItems().add(v);
        }
        vo.setPayments(financePaymentService.listBySourceOrder(2, id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PurOrderSaveRequest req) {
        LocalDate orderDate = validate(req);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("CG", () -> orderMapper.maxOrderNo("CG" + day));
        PurOrder o = new PurOrder();
        o.setOrderNo(no);
        o.setSupplierId(req.getSupplierId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        o.setHandlerId(req.getHandlerId() == null ? SecurityUtils.getUserId() : req.getHandlerId());
        o.setRemark(req.getRemark());
        o.setPaidAmount(BigDecimal.ZERO);
        o.setStatus(OrderStatus.DRAFT.getCode());
        o.setDeleted(0);
        applyTotals(o, req);
        orderMapper.insert(o);
        saveItems(o.getId(), req);
        return o.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PurOrderSaveRequest req) {
        PurOrder o = lock(id);
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的采购单可以修改");
        }
        LocalDate orderDate = validate(req);
        o.setSupplierId(req.getSupplierId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        if (req.getHandlerId() != null) {
            o.setHandlerId(req.getHandlerId());
        }
        o.setRemark(req.getRemark());
        applyTotals(o, req);
        orderMapper.updateById(o);
        itemMapper.delete(new LambdaQueryWrapper<PurOrderItem>().eq(PurOrderItem::getOrderId, id));
        saveItems(id, req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PurOrder o = lock(id);
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的采购单可以删除");
        }
        orderMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<PurOrderItem>().eq(PurOrderItem::getOrderId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PurOrder o = lock(id);
        auditInternal(o);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidOrder(Long id) {
        PurOrder o = lock(id);
        if (o.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的采购单可以作废");
        }
        if (o.getPaidAmount() != null && o.getPaidAmount().signum() > 0) {
            throw new BizException("已付款的采购单不可作废，请先处理付款记录");
        }
        Long retCnt = returnMapper.selectCount(new LambdaQueryWrapper<PurReturn>()
                .eq(PurReturn::getSourceOrderId, id).in(PurReturn::getStatus, OrderStatus.DRAFT.getCode(), OrderStatus.EFFECTIVE.getCode()));
        if (retCnt != null && retCnt > 0) {
            throw new BizException("存在未作废的采购退货单，无法作废");
        }
        List<PurOrderItem> items = new ArrayList<>(itemsOf(id));
        items.sort(Comparator.comparing(PurOrderItem::getProductId));
        LocalDate bizDate = o.getOrderDate() == null ? LocalDate.now() : o.getOrderDate();
        for (PurOrderItem it : items) {
            stockService.stockOut(new StockCommand(o.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), null, BizType.PURCHASE_IN, o.getId(),
                    o.getOrderNo(), bizDate, "采购入库单作废冲销"));
        }
        o.setStatus(OrderStatus.VOIDED.getCode());
        orderMapper.updateById(o);
        evictReportCache();
    }

    @Override
    public List<ReturnableItemVO> returnableItems(Long orderId) {
        PurOrder o = require(orderId);
        List<PurOrderItem> items = itemsOf(orderId);
        return returnableOf(o, items, productsOf(items));
    }

    @Override
    public Long pay(Long orderId, PaymentRequest req) {
        return financePaymentService.createPurchasePayment(orderId, req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAndAuditOrder(PurOrderSaveRequest req) {
        LocalDate orderDate = validate(req);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("CG", () -> orderMapper.maxOrderNo("CG" + day));
        PurOrder o = new PurOrder();
        o.setOrderNo(no);
        o.setSupplierId(req.getSupplierId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        o.setHandlerId(SecurityUtils.getUserId());
        o.setRemark(req.getRemark());
        o.setPaidAmount(BigDecimal.ZERO);
        o.setStatus(OrderStatus.DRAFT.getCode());
        o.setDeleted(0);
        applyTotals(o, req);
        orderMapper.insert(o);
        saveItems(o.getId(), req);
        PurOrder locked = lock(o.getId());
        auditInternal(locked);
        return o.getId();
    }

    // ---------------- 内部 ----------------

    private void auditInternal(PurOrder o) {
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        List<PurOrderItem> items = new ArrayList<>(itemsOf(o.getId()));
        if (items.isEmpty()) {
            throw new BizException("采购单没有明细");
        }
        // 按商品 ID 升序（同仓）逐行入库，避免死锁
        items.sort(Comparator.comparing(PurOrderItem::getProductId));
        LocalDate bizDate = o.getOrderDate() == null ? LocalDate.now() : o.getOrderDate();
        for (PurOrderItem it : items) {
            stockService.stockIn(new StockCommand(o.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), it.getPrice().setScale(4, RoundingMode.HALF_UP),
                    BizType.PURCHASE_IN, o.getId(), o.getOrderNo(), bizDate, "采购入库"));
        }
        o.setStatus(OrderStatus.EFFECTIVE.getCode());
        o.setAuditBy(SecurityUtils.getUserId());
        o.setAuditTime(LocalDateTime.now());
        orderMapper.updateById(o);
        evictReportCache();
    }

    private LocalDate validate(PurOrderSaveRequest req) {
        BasSupplier supplier = supplierMapper.selectById(req.getSupplierId());
        if (supplier == null) {
            throw new BizException("供应商不存在");
        }
        BasWarehouse warehouse = warehouseMapper.selectById(req.getWarehouseId());
        if (warehouse == null) {
            throw new BizException("入库仓库不存在");
        }
        LocalDate orderDate = req.getOrderDate() == null ? LocalDate.now() : req.getOrderDate();
        if (orderDate.isAfter(LocalDate.now())) {
            throw new BizException("单据日期不能晚于今天");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new BizException("采购明细不能为空");
        }
        for (PurOrderSaveRequest.Item it : req.getItems()) {
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException("采购数量必须大于 0");
            }
            if (it.getQty().scale() > 3) {
                throw new BizException("采购数量最多 3 位小数");
            }
            if (it.getPrice() == null || it.getPrice().signum() < 0) {
                throw new BizException("采购单价不能为负数");
            }
            if (it.getPrice().scale() > 4) {
                throw new BizException("采购单价最多 4 位小数");
            }
            if (productMapper.selectById(it.getProductId()) == null) {
                throw new BizException("商品不存在: " + it.getProductId());
            }
        }
        return orderDate;
    }

    /** 服务端重算总数量与总金额（忽略客户端传入） */
    private void applyTotals(PurOrder o, PurOrderSaveRequest req) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PurOrderSaveRequest.Item it : req.getItems()) {
            BigDecimal qty = it.getQty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal price = it.getPrice().setScale(4, RoundingMode.HALF_UP);
            totalQty = totalQty.add(qty);
            totalAmount = totalAmount.add(StockCalculator.lineAmount(qty, price));
        }
        o.setTotalQty(totalQty.setScale(3, RoundingMode.HALF_UP));
        o.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    private void saveItems(Long orderId, PurOrderSaveRequest req) {
        for (PurOrderSaveRequest.Item it : req.getItems()) {
            BigDecimal qty = it.getQty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal price = it.getPrice().setScale(4, RoundingMode.HALF_UP);
            PurOrderItem e = new PurOrderItem();
            e.setOrderId(orderId);
            e.setProductId(it.getProductId());
            e.setQty(qty);
            e.setPrice(price);
            e.setAmount(StockCalculator.lineAmount(qty, price));
            e.setRemark(it.getRemark());
            itemMapper.insert(e);
        }
    }

    private PurOrder lock(Long id) {
        PurOrder o = orderMapper.selectForUpdate(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "采购单不存在");
        }
        return o;
    }

    private PurOrder require(Long id) {
        PurOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "采购单不存在");
        }
        return o;
    }

    private List<PurOrderItem> itemsOf(Long orderId) {
        return itemMapper.selectList(new LambdaQueryWrapper<PurOrderItem>()
                .eq(PurOrderItem::getOrderId, orderId).orderByAsc(PurOrderItem::getId));
    }

    private Map<Long, BasProduct> productsOf(List<PurOrderItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (PurOrderItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private List<ReturnableItemVO> returnableOf(PurOrder o, List<PurOrderItem> items, Map<Long, BasProduct> products) {
        List<ReturnableItemVO> out = new ArrayList<>();
        for (PurOrderItem it : items) {
            BigDecimal returned = returnItemMapper.sumEffectiveReturned(o.getId(), it.getProductId());
            if (returned == null) {
                returned = BigDecimal.ZERO;
            }
            returned = returned.setScale(3, RoundingMode.HALF_UP);
            ReturnableItemVO v = new ReturnableItemVO();
            v.setSourceItemId(it.getId());
            v.setProductId(it.getProductId());
            BasProduct p = products.get(it.getProductId());
            if (p != null) {
                v.setSkuNo(p.getSkuNo());
                v.setProductName(p.getName());
                v.setSpec(p.getSpec());
                v.setUnit(p.getUnit());
            }
            v.setOrigQty(it.getQty().setScale(3, RoundingMode.HALF_UP));
            v.setReturnedQty(returned);
            BigDecimal remain = it.getQty().subtract(returned);
            v.setReturnableQty(remain.signum() < 0 ? BigDecimal.ZERO.setScale(3) : remain.setScale(3, RoundingMode.HALF_UP));
            v.setPrice(it.getPrice());
            out.add(v);
        }
        return out;
    }

    private void fillVO(PurOrderVO vo, PurOrder o, Map<Long, String> names) {
        vo.setId(o.getId());
        vo.setOrderNo(o.getOrderNo());
        vo.setSupplierId(o.getSupplierId());
        BasSupplier s = supplierMapper.selectById(o.getSupplierId());
        vo.setSupplierName(s == null ? null : s.getName());
        vo.setWarehouseId(o.getWarehouseId());
        BasWarehouse w = warehouseMapper.selectById(o.getWarehouseId());
        vo.setWarehouseName(w == null ? null : w.getName());
        vo.setOrderDate(o.getOrderDate());
        vo.setHandlerId(o.getHandlerId());
        vo.setHandlerName(userName(o.getHandlerId(), names));
        vo.setTotalQty(o.getTotalQty());
        vo.setTotalAmount(o.getTotalAmount());
        vo.setPaidAmount(o.getPaidAmount());
        vo.setStatus(o.getStatus());
        vo.setStatusName(statusLabel(o.getStatus()));
        vo.setRemark(o.getRemark());
        vo.setAuditBy(o.getAuditBy());
        vo.setAuditTime(o.getAuditTime());
        vo.setCreateBy(o.getCreateBy());
        vo.setCreateByName(userName(o.getCreateBy(), names));
        vo.setCreateTime(o.getCreateTime());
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
            case 1 -> "已入库";
            case 2 -> "已作废";
            default -> "";
        };
    }

}
