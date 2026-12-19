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
import com.lighterp.common.enums.BizType;
import com.lighterp.common.enums.OrderStatus;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.entity.BasWarehouse;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.basic.mapper.BasWarehouseMapper;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.dto.TransferSaveRequest;
import com.lighterp.module.inventory.entity.InvTransfer;
import com.lighterp.module.inventory.entity.InvTransferItem;
import com.lighterp.module.inventory.mapper.InvFlowNoMapper;
import com.lighterp.module.inventory.mapper.InvTransferItemMapper;
import com.lighterp.module.inventory.mapper.InvTransferMapper;
import com.lighterp.module.inventory.vo.TransferVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 库存调拨单服务：调出仓出库（成本传递）→ 调入仓入库；作废时反向。
 */
@Service
@RequiredArgsConstructor
public class TransferService {

    private final InvTransferMapper transferMapper;
    private final InvTransferItemMapper itemMapper;
    private final InvFlowNoMapper flowNoMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final RedisService redis;

    public PageResult<TransferVO> page(DocQuery q) {
        LambdaQueryWrapper<InvTransfer> w = new LambdaQueryWrapper<>();
        if (q.getStatus() != null) {
            w.eq(InvTransfer::getStatus, q.getStatus());
        }
        if (q.getWarehouseId() != null) {
            w.and(x -> x.eq(InvTransfer::getFromWarehouseId, q.getWarehouseId())
                    .or().eq(InvTransfer::getToWarehouseId, q.getWarehouseId()));
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.apply("transfer_no LIKE {0}", kw);
        }
        w.orderByDesc(InvTransfer::getCreateTime).orderByDesc(InvTransfer::getId);
        Page<InvTransfer> p = transferMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<TransferVO> list = new ArrayList<>();
        for (InvTransfer t : p.getRecords()) {
            list.add(toVO(t, null, null));
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    public TransferVO detail(Long id) {
        InvTransfer t = require(id);
        List<InvTransferItem> items = itemsOf(id);
        return toVO(t, items, productMap(items));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(TransferSaveRequest req) {
        validate(req);
        LocalDate today = LocalDate.now();
        String no = seqService.nextNo("DB", () -> flowNoMapper.maxTransferNo("DB" + today.format(DateTimeFormatter.BASIC_ISO_DATE)));
        InvTransfer t = new InvTransfer();
        t.setTransferNo(no);
        t.setFromWarehouseId(req.getFromWarehouseId());
        t.setToWarehouseId(req.getToWarehouseId());
        t.setTransferDate(today);
        t.setStatus(OrderStatus.DRAFT.getCode());
        t.setRemark(req.getRemark());
        t.setDeleted(0);
        transferMapper.insert(t);
        saveItems(t.getId(), req);
        return t.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, TransferSaveRequest req) {
        InvTransfer t = lock(id);
        if (t.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的调拨单可以修改");
        }
        validate(req);
        t.setFromWarehouseId(req.getFromWarehouseId());
        t.setToWarehouseId(req.getToWarehouseId());
        t.setRemark(req.getRemark());
        transferMapper.updateById(t);
        itemMapper.delete(new LambdaQueryWrapper<InvTransferItem>().eq(InvTransferItem::getTransferId, id));
        saveItems(id, req);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InvTransfer t = lock(id);
        if (t.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的调拨单可以删除");
        }
        transferMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<InvTransferItem>().eq(InvTransferItem::getTransferId, id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        InvTransfer t = lock(id);
        if (t.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        List<InvTransferItem> items = itemsOf(id);
        if (items.isEmpty()) {
            throw new BizException("调拨单没有明细");
        }
        Long from = t.getFromWarehouseId();
        Long to = t.getToWarehouseId();
        LocalDate bizDate = t.getTransferDate() == null ? LocalDate.now() : t.getTransferDate();
        // 先按 (from, productId) 升序出库；再按 (to, productId) 升序入库，成本传递
        List<InvTransferItem> byFrom = new ArrayList<>(items);
        byFrom.sort(Comparator.comparing(InvTransferItem::getProductId));
        for (InvTransferItem it : byFrom) {
            StockChangeResult r = stockService.stockOut(new StockCommand(from, it.getProductId(),
                    it.getQty().setScale(3, RoundingMode.HALF_UP), null, BizType.TRANSFER_OUT, t.getId(),
                    t.getTransferNo(), bizDate, "调拨出库"));
            it.setCostPrice(r.price());
            itemMapper.updateById(it);
        }
        List<InvTransferItem> byTo = new ArrayList<>(items);
        byTo.sort(Comparator.comparing(InvTransferItem::getProductId));
        for (InvTransferItem it : byTo) {
            stockService.stockIn(new StockCommand(to, it.getProductId(), it.getQty().setScale(3, RoundingMode.HALF_UP),
                    it.getCostPrice(), BizType.TRANSFER_IN, t.getId(), t.getTransferNo(), bizDate, "调拨入库"));
        }
        t.setStatus(OrderStatus.EFFECTIVE.getCode());
        t.setAuditBy(SecurityUtils.getUserId());
        t.setAuditTime(LocalDateTime.now());
        transferMapper.updateById(t);
        evictReportCache();
    }

    @Transactional(rollbackFor = Exception.class)
    public void voidOrder(Long id) {
        InvTransfer t = lock(id);
        if (t.getStatus() != OrderStatus.EFFECTIVE.getCode()) {
            throw new BizException("仅已生效的调拨单可以作废");
        }
        List<InvTransferItem> items = itemsOf(id);
        Long from = t.getFromWarehouseId();
        Long to = t.getToWarehouseId();
        LocalDate bizDate = t.getTransferDate() == null ? LocalDate.now() : t.getTransferDate();
        // 从调入仓按原成本出库，再回补调出仓
        List<InvTransferItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(InvTransferItem::getProductId));
        for (InvTransferItem it : sorted) {
            stockService.stockOut(new StockCommand(to, it.getProductId(), it.getQty().setScale(3, RoundingMode.HALF_UP),
                    null, BizType.TRANSFER_IN, t.getId(), t.getTransferNo(), bizDate, "调拨单作废冲销"));
        }
        for (InvTransferItem it : sorted) {
            stockService.stockIn(new StockCommand(from, it.getProductId(), it.getQty().setScale(3, RoundingMode.HALF_UP),
                    it.getCostPrice(), BizType.TRANSFER_OUT, t.getId(), t.getTransferNo(), bizDate, "调拨单作废冲销"));
        }
        t.setStatus(OrderStatus.VOIDED.getCode());
        transferMapper.updateById(t);
        evictReportCache();
    }

    // ---------------- 内部 ----------------

    private void validate(TransferSaveRequest req) {
        if (req.getFromWarehouseId().equals(req.getToWarehouseId())) {
            throw new BizException("调出仓库与调入仓库不能相同");
        }
        if (warehouseMapper.selectById(req.getFromWarehouseId()) == null) {
            throw new BizException("调出仓库不存在");
        }
        if (warehouseMapper.selectById(req.getToWarehouseId()) == null) {
            throw new BizException("调入仓库不存在");
        }
        LinkedHashSet<Long> seen = new LinkedHashSet<>();
        for (TransferSaveRequest.Item it : req.getItems()) {
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException("调拨数量必须大于 0");
            }
            if (productMapper.selectById(it.getProductId()) == null) {
                throw new BizException("商品不存在: " + it.getProductId());
            }
            if (!seen.add(it.getProductId())) {
                throw new BizException("同一商品不能重复出现在多行明细中");
            }
        }
    }

    private void saveItems(Long transferId, TransferSaveRequest req) {
        for (TransferSaveRequest.Item it : req.getItems()) {
            InvTransferItem e = new InvTransferItem();
            e.setTransferId(transferId);
            e.setProductId(it.getProductId());
            e.setQty(it.getQty().setScale(3, RoundingMode.HALF_UP));
            itemMapper.insert(e);
        }
    }

    private InvTransfer lock(Long id) {
        InvTransfer t = transferMapper.selectForUpdate(id);
        if (t == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "调拨单不存在");
        }
        return t;
    }

    private InvTransfer require(Long id) {
        InvTransfer t = transferMapper.selectById(id);
        if (t == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "调拨单不存在");
        }
        return t;
    }

    private List<InvTransferItem> itemsOf(Long transferId) {
        return itemMapper.selectList(new LambdaQueryWrapper<InvTransferItem>()
                .eq(InvTransferItem::getTransferId, transferId).orderByAsc(InvTransferItem::getId));
    }

    private String warehouseName(Long id) {
        if (id == null) {
            return null;
        }
        BasWarehouse w = warehouseMapper.selectById(id);
        return w == null ? null : w.getName();
    }

    private Map<Long, BasProduct> productMap(List<InvTransferItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (InvTransferItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private TransferVO toVO(InvTransfer t, List<InvTransferItem> items, Map<Long, BasProduct> pmap) {
        TransferVO vo = new TransferVO();
        vo.setId(t.getId());
        vo.setTransferNo(t.getTransferNo());
        vo.setFromWarehouseId(t.getFromWarehouseId());
        vo.setFromWarehouseName(warehouseName(t.getFromWarehouseId()));
        vo.setToWarehouseId(t.getToWarehouseId());
        vo.setToWarehouseName(warehouseName(t.getToWarehouseId()));
        vo.setTransferDate(t.getTransferDate());
        vo.setStatus(t.getStatus());
        vo.setStatusName(AdjustService.statusLabel(t.getStatus()));
        vo.setRemark(t.getRemark());
        vo.setAuditBy(t.getAuditBy());
        vo.setAuditTime(t.getAuditTime());
        vo.setCreateTime(t.getCreateTime());
        if (items != null) {
            Map<Long, BasProduct> map = pmap != null ? pmap : productMap(items);
            for (InvTransferItem it : items) {
                TransferVO.Item v = new TransferVO.Item();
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
                v.setCostPrice(it.getCostPrice());
                vo.getItems().add(v);
            }
        }
        return vo;
    }

    /** 调拨影响各仓库存总值，审核/作废后清看板与简报缓存 */
    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }
}
