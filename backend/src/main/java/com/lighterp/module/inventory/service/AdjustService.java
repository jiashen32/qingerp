package com.lighterp.module.inventory.service;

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
import com.lighterp.common.enums.AdjustType;
import com.lighterp.common.enums.BizType;
import com.lighterp.common.enums.OrderStatus;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.entity.BasWarehouse;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.basic.mapper.BasWarehouseMapper;
import com.lighterp.module.inventory.dto.AdjustSaveRequest;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.entity.InvAdjust;
import com.lighterp.module.inventory.entity.InvAdjustItem;
import com.lighterp.module.inventory.mapper.InvAdjustItemMapper;
import com.lighterp.module.inventory.mapper.InvAdjustMapper;
import com.lighterp.module.inventory.mapper.InvFlowNoMapper;
import com.lighterp.module.inventory.vo.AdjustVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 库存调整单服务：草稿 → 审核 → 作废。正数行入库（流水 调整增），负数行出库（流水 调整减）。
 */
@Service
@RequiredArgsConstructor
public class AdjustService {

    private final InvAdjustMapper adjustMapper;
    private final InvAdjustItemMapper itemMapper;
    private final InvFlowNoMapper flowNoMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final RedisService redis;

    public PageResult<AdjustVO> page(DocQuery q) {
        LambdaQueryWrapper<InvAdjust> w = new LambdaQueryWrapper<>();
        if (q.getWarehouseId() != null) {
            w.eq(InvAdjust::getWarehouseId, q.getWarehouseId());
        }
        if (q.getStatus() != null) {
            w.eq(InvAdjust::getStatus, q.getStatus());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.apply("adjust_no LIKE {0}", kw);
        }
        w.orderByDesc(InvAdjust::getCreateTime).orderByDesc(InvAdjust::getId);
        Page<InvAdjust> p = adjustMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<AdjustVO> list = new ArrayList<>();
        for (InvAdjust a : p.getRecords()) {
            list.add(toVO(a, null, null, null));
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    public AdjustVO detail(Long id) {
        InvAdjust a = require(id);
        List<InvAdjustItem> items = itemsOf(id);
        return toVO(a, items, warehouseName(a.getWarehouseId()), productMap(items));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(AdjustSaveRequest req) {
        validate(req);
        LocalDate today = LocalDate.now();
        String no = seqService.nextNo("TZ", () -> flowNoMapper.maxAdjustNo("TZ" + today.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)));
        InvAdjust a = new InvAdjust();
        a.setAdjustNo(no);
        a.setWarehouseId(req.getWarehouseId());
        a.setAdjustType(req.getAdjustType());
        a.setReason(req.getReason());
        a.setRemark(req.getRemark());
        a.setStatus(OrderStatus.DRAFT.getCode());
        a.setDeleted(0);
        adjustMapper.insert(a);
        saveItems(a.getId(), req);
        return a.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AdjustSaveRequest req) {
        InvAdjust a = lock(id);
        if (a.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的调整单可以修改");
        }
        validate(req);
        a.setWarehouseId(req.getWarehouseId());
        a.setAdjustType(req.getAdjustType());
        a.setReason(req.getReason());
        a.setRemark(req.getRemark());
        adjustMapper.updateById(a);
        itemMapper.delete(new LambdaQueryWrapper<InvAdjustItem>().eq(InvAdjustItem::getAdjustId, id));
        saveItems(id, req);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InvAdjust a = lock(id);
        if (a.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的调整单可以删除");
        }
        adjustMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<InvAdjustItem>().eq(InvAdjustItem::getAdjustId, id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        InvAdjust a = lock(id);
        if (a.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        List<InvAdjustItem> items = itemsOf(id);
        if (items.isEmpty()) {
            throw new BizException("调整单没有明细");
        }
        LocalDate bizDate = a.getCreateTime() == null ? LocalDate.now() : a.getCreateTime().toLocalDate();
        String typeLabel = AdjustType.labelOf(a.getAdjustType());
        // 按 (warehouseId, productId) 升序逐行变更
        List<InvAdjustItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(InvAdjustItem::getProductId));
        for (InvAdjustItem it : sorted) {
            if (it.getQty().signum() == 0) {
                continue;
            }
            BigDecimal abs = it.getQty().abs().setScale(3, RoundingMode.HALF_UP);
            if (it.getQty().signum() > 0) {
                StockChangeResult r = stockService.stockIn(new StockCommand(a.getWarehouseId(), it.getProductId(), abs,
                        it.getPrice(), BizType.ADJUST_GAIN, a.getId(), a.getAdjustNo(), bizDate,
                        "库存调整-" + typeLabel));
                it.setPrice(r.price());
                it.setAmount(r.amount());
            } else {
                StockChangeResult r = stockService.stockOut(new StockCommand(a.getWarehouseId(), it.getProductId(), abs,
                        null, BizType.ADJUST_LOSS, a.getId(), a.getAdjustNo(), bizDate,
                        "库存调整-" + typeLabel));
                it.setPrice(r.price());
                it.setAmount(r.amount().negate());
            }
            itemMapper.updateById(it);
        }
        a.setStatus(OrderStatus.EFFECTIVE.getCode());
        a.setAuditBy(SecurityUtils.getUserId());
        a.setAuditTime(java.time.LocalDateTime.now());
        adjustMapper.updateById(a);
        evictReportCache();
    }

    @Transactional(rollbackFor = Exception.class)
    public void voidOrder(Long id) {
        InvAdjust a = lock(id);
        if (a.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的调整单可以作废");
        }
        List<InvAdjustItem> items = itemsOf(id);
        LocalDate bizDate = a.getCreateTime() == null ? LocalDate.now() : a.getCreateTime().toLocalDate();
        List<InvAdjustItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(InvAdjustItem::getProductId));
        for (InvAdjustItem it : sorted) {
            if (it.getQty().signum() == 0) {
                continue;
            }
            BigDecimal abs = it.getQty().abs().setScale(3, RoundingMode.HALF_UP);
            if (it.getQty().signum() > 0) {
                stockService.stockOut(new StockCommand(a.getWarehouseId(), it.getProductId(), abs, null,
                        BizType.ADJUST_GAIN, a.getId(), a.getAdjustNo(), bizDate, "库存调整单作废冲销"));
            } else {
                stockService.stockIn(new StockCommand(a.getWarehouseId(), it.getProductId(), abs, it.getPrice(),
                        BizType.ADJUST_LOSS, a.getId(), a.getAdjustNo(), bizDate, "库存调整单作废冲销"));
            }
        }
        a.setStatus(OrderStatus.VOIDED.getCode());
        adjustMapper.updateById(a);
        evictReportCache();
    }

    // ---------------- 内部 ----------------

    private void validate(AdjustSaveRequest req) {
        if (warehouseMapper.selectById(req.getWarehouseId()) == null) {
            throw new BizException("仓库不存在");
        }
        if (req.getAdjustType() == null || req.getAdjustType() < 1 || req.getAdjustType() > 5) {
            throw new BizException("调整类型无效");
        }
        boolean any = false;
        for (AdjustSaveRequest.Item it : req.getItems()) {
            if (it.getQty() == null || it.getQty().signum() == 0) {
                continue;
            }
            any = true;
            if (it.getQty().scale() > 3) {
                throw new BizException("调整数量最多 3 位小数");
            }
            if (productMapper.selectById(it.getProductId()) == null) {
                throw new BizException("商品不存在: " + it.getProductId());
            }
        }
        if (!any) {
            throw new BizException("至少需要一行非零数量的调整明细");
        }
        LinkedHashSet<Long> seen = new LinkedHashSet<>();
        for (AdjustSaveRequest.Item it : req.getItems()) {
            if (!seen.add(it.getProductId())) {
                throw new BizException("同一商品不能重复出现在多行明细中");
            }
        }
    }

    private void saveItems(Long adjustId, AdjustSaveRequest req) {
        for (AdjustSaveRequest.Item it : req.getItems()) {
            InvAdjustItem e = new InvAdjustItem();
            e.setAdjustId(adjustId);
            e.setProductId(it.getProductId());
            e.setQty(it.getQty().setScale(3, RoundingMode.HALF_UP));
            e.setPrice(it.getPrice() == null ? null : it.getPrice().setScale(4, RoundingMode.HALF_UP));
            e.setAmount(null);
            itemMapper.insert(e);
        }
    }

    private InvAdjust lock(Long id) {
        InvAdjust a = adjustMapper.selectForUpdate(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "调整单不存在");
        }
        return a;
    }

    private InvAdjust require(Long id) {
        InvAdjust a = adjustMapper.selectById(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "调整单不存在");
        }
        return a;
    }

    private List<InvAdjustItem> itemsOf(Long adjustId) {
        return itemMapper.selectList(new LambdaQueryWrapper<InvAdjustItem>()
                .eq(InvAdjustItem::getAdjustId, adjustId).orderByAsc(InvAdjustItem::getId));
    }

    private String warehouseName(Long id) {
        BasWarehouse w = warehouseMapper.selectById(id);
        return w == null ? null : w.getName();
    }

    private Map<Long, BasProduct> productMap(List<InvAdjustItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (InvAdjustItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private AdjustVO toVO(InvAdjust a, List<InvAdjustItem> items, String warehouseName, Map<Long, BasProduct> pmap) {
        AdjustVO vo = new AdjustVO();
        vo.setId(a.getId());
        vo.setAdjustNo(a.getAdjustNo());
        vo.setWarehouseId(a.getWarehouseId());
        vo.setWarehouseName(warehouseName != null ? warehouseName : warehouseName(a.getWarehouseId()));
        vo.setAdjustType(a.getAdjustType());
        vo.setAdjustTypeName(AdjustType.labelOf(a.getAdjustType()));
        vo.setReason(a.getReason());
        vo.setStatus(a.getStatus());
        vo.setStatusName(statusLabel(a.getStatus()));
        vo.setRemark(a.getRemark());
        vo.setAuditBy(a.getAuditBy());
        vo.setAuditTime(a.getAuditTime());
        vo.setCreateTime(a.getCreateTime());
        if (items != null) {
            Map<Long, BasProduct> map = pmap != null ? pmap : productMap(items);
            for (InvAdjustItem it : items) {
                AdjustVO.Item v = new AdjustVO.Item();
                v.setId(it.getId());
                v.setProductId(it.getProductId());
                BasProduct p = map.get(it.getProductId());
                if (p != null) {
                    v.setSkuNo(p.getSkuNo());
                    v.setProductName(p.getName());
                    v.setSpec(p.getSpec());
                    v.setUnit(p.getUnit());
                }
                v.setQty(it.getQty());
                v.setPrice(it.getPrice());
                v.setAmount(it.getAmount());
                vo.getItems().add(v);
            }
        }
        return vo;
    }

    public static String statusLabel(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "已生效";
            case 2 -> "已作废";
            default -> "";
        };
    }

    /** 库存调整影响库存总值与预警，审核/作废后清看板与简报缓存 */
    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }
}
