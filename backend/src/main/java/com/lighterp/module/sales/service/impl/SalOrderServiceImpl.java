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
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.finance.service.FinancePaymentService;
import com.lighterp.module.inventory.service.StockCalculator;
import com.lighterp.module.inventory.service.StockChangeResult;
import com.lighterp.module.inventory.service.StockCommand;
import com.lighterp.module.inventory.service.StockService;
import com.lighterp.module.purchase.vo.ReturnableItemVO;
import com.lighterp.module.sales.dto.SalOrderQuery;
import com.lighterp.module.sales.dto.SalOrderSaveRequest;
import com.lighterp.module.sales.entity.SalOrder;
import com.lighterp.module.sales.entity.SalOrderItem;
import com.lighterp.module.sales.entity.SalReturn;
import com.lighterp.module.sales.mapper.SalOrderItemMapper;
import com.lighterp.module.sales.mapper.SalOrderMapper;
import com.lighterp.module.sales.mapper.SalReturnItemMapper;
import com.lighterp.module.sales.mapper.SalReturnMapper;
import com.lighterp.module.sales.service.SalOrderService;
import com.lighterp.module.sales.vo.SalOrderDetailVO;
import com.lighterp.module.sales.vo.SalOrderVO;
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
 * 销售出库单服务实现。
 * 审核：按商品升序 stockOut 并回填明细 cost_price/cost_amount；作废：按原 cost_price 反向入库冲销（设计 §5.4）。
 */
@Service
@RequiredArgsConstructor
public class SalOrderServiceImpl implements SalOrderService {

    private final SalOrderMapper orderMapper;
    private final SalOrderItemMapper itemMapper;
    private final SalReturnMapper returnMapper;
    private final SalReturnItemMapper returnItemMapper;
    private final BasCustomerMapper customerMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final FinancePaymentService financePaymentService;
    private final RedisService redis;

    @Override
    public PageResult<SalOrderVO> page(SalOrderQuery q) {
        LambdaQueryWrapper<SalOrder> w = new LambdaQueryWrapper<>();
        if (q.getStatus() != null) {
            w.eq(SalOrder::getStatus, q.getStatus());
        }
        if (q.getCustomerId() != null) {
            w.eq(SalOrder::getCustomerId, q.getCustomerId());
        }
        if (q.getWarehouseId() != null) {
            w.eq(SalOrder::getWarehouseId, q.getWarehouseId());
        }
        if (q.getSalespersonId() != null) {
            w.eq(SalOrder::getSalespersonId, q.getSalespersonId());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("order_no LIKE {0}", kw).or().apply("remark LIKE {0}", kw));
        }
        LocalDate begin = parseDate(q.getBeginDate());
        LocalDate end = parseDate(q.getEndDate());
        if (begin != null) {
            w.ge(SalOrder::getOrderDate, begin);
        }
        if (end != null) {
            w.le(SalOrder::getOrderDate, end);
        }
        w.orderByDesc(SalOrder::getCreateTime).orderByDesc(SalOrder::getId);
        Page<SalOrder> p = orderMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        Map<Long, String> names = new HashMap<>();
        List<SalOrderVO> list = new ArrayList<>();
        for (SalOrder o : p.getRecords()) {
            SalOrderVO vo = new SalOrderVO();
            fillVO(vo, o, names);
            list.add(vo);
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public SalOrderDetailVO detail(Long id) {
        SalOrder o = require(id);
        SalOrderDetailVO vo = new SalOrderDetailVO();
        fillVO(vo, o, new HashMap<>());
        List<SalOrderItem> items = itemsOf(id);
        Map<Long, BasProduct> products = productsOf(items);
        for (SalOrderItem it : items) {
            SalOrderDetailVO.Item v = new SalOrderDetailVO.Item();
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
            v.setCostPrice(it.getCostPrice());
            v.setCostAmount(it.getCostAmount());
            BigDecimal returned = returnItemMapper.sumEffectiveReturned(id, it.getProductId());
            returned = returned == null ? BigDecimal.ZERO : returned.setScale(3, RoundingMode.HALF_UP);
            v.setReturnedQty(returned);
            BigDecimal remain = it.getQty().subtract(returned);
            v.setReturnableQty(remain.signum() < 0 ? BigDecimal.ZERO.setScale(3) : remain.setScale(3, RoundingMode.HALF_UP));
            v.setRemark(it.getRemark());
            vo.getItems().add(v);
        }
        vo.setPayments(financePaymentService.listBySourceOrder(1, id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SalOrderSaveRequest req) {
        LocalDate orderDate = validate(req);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("XS", () -> orderMapper.maxOrderNo("XS" + day));
        SalOrder o = new SalOrder();
        o.setOrderNo(no);
        o.setCustomerId(req.getCustomerId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        o.setSalespersonId(req.getSalespersonId() == null ? SecurityUtils.getUserId() : req.getSalespersonId());
        o.setRemark(req.getRemark());
        o.setReceivedAmount(BigDecimal.ZERO);
        o.setStatus(OrderStatus.DRAFT.getCode());
        o.setDeleted(0);
        applyTotals(o, req);
        orderMapper.insert(o);
        saveItems(o.getId(), req);
        return o.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SalOrderSaveRequest req) {
        SalOrder o = lock(id);
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的销售单可以修改");
        }
        LocalDate orderDate = validate(req);
        o.setCustomerId(req.getCustomerId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        if (req.getSalespersonId() != null) {
            o.setSalespersonId(req.getSalespersonId());
        }
        o.setRemark(req.getRemark());
        applyTotals(o, req);
        orderMapper.updateById(o);
        itemMapper.delete(new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getOrderId, id));
        saveItems(id, req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SalOrder o = lock(id);
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的销售单可以删除");
        }
        orderMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getOrderId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        SalOrder o = lock(id);
        auditInternal(o);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidOrder(Long id) {
        SalOrder o = lock(id);
        if (o.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的销售单可以作废");
        }
        if (o.getReceivedAmount() != null && o.getReceivedAmount().signum() > 0) {
            throw new BizException("已收款的销售单不可作废");
        }
        Long retCnt = returnMapper.selectCount(new LambdaQueryWrapper<SalReturn>()
                .eq(SalReturn::getSourceOrderId, id).in(SalReturn::getStatus, OrderStatus.DRAFT.getCode(), OrderStatus.EFFECTIVE.getCode()));
        if (retCnt != null && retCnt > 0) {
            throw new BizException("存在未作废的销售退货单，无法作废");
        }
        List<SalOrderItem> items = new ArrayList<>(itemsOf(id));
        items.sort(Comparator.comparing(SalOrderItem::getProductId));
        LocalDate bizDate = o.getOrderDate() == null ? LocalDate.now() : o.getOrderDate();
        for (SalOrderItem it : items) {
            // 按原出库成本回补库存
            stockService.stockIn(new StockCommand(o.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), it.getCostPrice(), BizType.SALES_OUT,
                    o.getId(), o.getOrderNo(), bizDate, "销售出库单作废冲销"));
        }
        o.setStatus(OrderStatus.VOIDED.getCode());
        orderMapper.updateById(o);
        evictReportCache();
    }

    @Override
    public List<ReturnableItemVO> returnableItems(Long orderId) {
        SalOrder o = require(orderId);
        List<SalOrderItem> items = itemsOf(orderId);
        Map<Long, BasProduct> products = productsOf(items);
        List<ReturnableItemVO> out = new ArrayList<>();
        for (SalOrderItem it : items) {
            BigDecimal returned = returnItemMapper.sumEffectiveReturned(o.getId(), it.getProductId());
            returned = returned == null ? BigDecimal.ZERO : returned.setScale(3, RoundingMode.HALF_UP);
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

    @Override
    public Long receipt(Long orderId, PaymentRequest req) {
        return financePaymentService.createSalesReceipt(orderId, req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAndAuditOrder(SalOrderSaveRequest req) {
        LocalDate orderDate = validate(req);
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo("XS", () -> orderMapper.maxOrderNo("XS" + day));
        SalOrder o = new SalOrder();
        o.setOrderNo(no);
        o.setCustomerId(req.getCustomerId());
        o.setWarehouseId(req.getWarehouseId());
        o.setOrderDate(orderDate);
        o.setSalespersonId(SecurityUtils.getUserId());
        o.setRemark(req.getRemark());
        o.setReceivedAmount(BigDecimal.ZERO);
        o.setStatus(OrderStatus.DRAFT.getCode());
        o.setDeleted(0);
        applyTotals(o, req);
        orderMapper.insert(o);
        saveItems(o.getId(), req);
        SalOrder locked = lock(o.getId());
        auditInternal(locked);
        return o.getId();
    }

    // ---------------- 内部 ----------------

    private void auditInternal(SalOrder o) {
        if (o.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        List<SalOrderItem> items = new ArrayList<>(itemsOf(o.getId()));
        if (items.isEmpty()) {
            throw new BizException("销售单没有明细");
        }
        items.sort(Comparator.comparing(SalOrderItem::getProductId));
        LocalDate bizDate = o.getOrderDate() == null ? LocalDate.now() : o.getOrderDate();
        for (SalOrderItem it : items) {
            StockChangeResult res = stockService.stockOut(new StockCommand(o.getWarehouseId(), it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), null, BizType.SALES_OUT, o.getId(),
                    o.getOrderNo(), bizDate, "销售出库"));
            // 回填出库成本（均价）
            it.setCostPrice(res.price());
            it.setCostAmount(res.amount());
            itemMapper.updateById(it);
        }
        o.setStatus(OrderStatus.EFFECTIVE.getCode());
        o.setAuditBy(SecurityUtils.getUserId());
        o.setAuditTime(LocalDateTime.now());
        orderMapper.updateById(o);
        evictReportCache();
    }

    private LocalDate validate(SalOrderSaveRequest req) {
        BasCustomer customer = customerMapper.selectById(req.getCustomerId());
        if (customer == null) {
            throw new BizException("客户不存在");
        }
        BasWarehouse warehouse = warehouseMapper.selectById(req.getWarehouseId());
        if (warehouse == null) {
            throw new BizException("出库仓库不存在");
        }
        LocalDate orderDate = req.getOrderDate() == null ? LocalDate.now() : req.getOrderDate();
        if (orderDate.isAfter(LocalDate.now())) {
            throw new BizException("单据日期不能晚于今天");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new BizException("销售明细不能为空");
        }
        for (SalOrderSaveRequest.Item it : req.getItems()) {
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException("销售数量必须大于 0");
            }
            if (it.getQty().scale() > 3) {
                throw new BizException("销售数量最多 3 位小数");
            }
            if (it.getPrice() == null || it.getPrice().signum() < 0) {
                throw new BizException("销售单价不能为负数");
            }
            if (it.getPrice().scale() > 4) {
                throw new BizException("销售单价最多 4 位小数");
            }
            if (productMapper.selectById(it.getProductId()) == null) {
                throw new BizException("商品不存在: " + it.getProductId());
            }
        }
        return orderDate;
    }

    /** 服务端重算总数量与总金额（忽略客户端传入） */
    private void applyTotals(SalOrder o, SalOrderSaveRequest req) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (SalOrderSaveRequest.Item it : req.getItems()) {
            BigDecimal qty = it.getQty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal price = it.getPrice().setScale(4, RoundingMode.HALF_UP);
            totalQty = totalQty.add(qty);
            totalAmount = totalAmount.add(StockCalculator.lineAmount(qty, price));
        }
        o.setTotalQty(totalQty.setScale(3, RoundingMode.HALF_UP));
        o.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    private void saveItems(Long orderId, SalOrderSaveRequest req) {
        for (SalOrderSaveRequest.Item it : req.getItems()) {
            BigDecimal qty = it.getQty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal price = it.getPrice().setScale(4, RoundingMode.HALF_UP);
            SalOrderItem e = new SalOrderItem();
            e.setOrderId(orderId);
            e.setProductId(it.getProductId());
            e.setQty(qty);
            e.setPrice(price);
            e.setAmount(StockCalculator.lineAmount(qty, price));
            e.setRemark(it.getRemark());
            itemMapper.insert(e);
        }
    }

    private SalOrder lock(Long id) {
        SalOrder o = orderMapper.selectForUpdate(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "销售单不存在");
        }
        return o;
    }

    private SalOrder require(Long id) {
        SalOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "销售单不存在");
        }
        return o;
    }

    private List<SalOrderItem> itemsOf(Long orderId) {
        return itemMapper.selectList(new LambdaQueryWrapper<SalOrderItem>()
                .eq(SalOrderItem::getOrderId, orderId).orderByAsc(SalOrderItem::getId));
    }

    private Map<Long, BasProduct> productsOf(List<SalOrderItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (SalOrderItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private void fillVO(SalOrderVO vo, SalOrder o, Map<Long, String> names) {
        vo.setId(o.getId());
        vo.setOrderNo(o.getOrderNo());
        vo.setCustomerId(o.getCustomerId());
        BasCustomer c = customerMapper.selectById(o.getCustomerId());
        vo.setCustomerName(c == null ? null : c.getName());
        vo.setWarehouseId(o.getWarehouseId());
        BasWarehouse w = warehouseMapper.selectById(o.getWarehouseId());
        vo.setWarehouseName(w == null ? null : w.getName());
        vo.setOrderDate(o.getOrderDate());
        vo.setSalespersonId(o.getSalespersonId());
        vo.setSalespersonName(userName(o.getSalespersonId(), names));
        vo.setTotalQty(o.getTotalQty());
        vo.setTotalAmount(o.getTotalAmount());
        vo.setReceivedAmount(o.getReceivedAmount());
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

    public static String statusLabel(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "已出库";
            case 2 -> "已作废";
            default -> "";
        };
    }

    /** 销售出库影响看板/简报（今日销售、毛利、库存总值），审核/作废后清缓存 */
    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }
}
