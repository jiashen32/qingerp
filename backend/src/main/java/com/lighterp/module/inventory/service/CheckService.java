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
import com.lighterp.module.inventory.dto.CheckCreateRequest;
import com.lighterp.module.inventory.dto.CheckItemsRequest;
import com.lighterp.module.inventory.dto.DocQuery;
import com.lighterp.module.inventory.entity.InvCheck;
import com.lighterp.module.inventory.entity.InvCheckItem;
import com.lighterp.module.inventory.entity.InvStock;
import com.lighterp.module.inventory.mapper.InvCheckItemMapper;
import com.lighterp.module.inventory.mapper.InvCheckMapper;
import com.lighterp.module.inventory.mapper.InvFlowNoMapper;
import com.lighterp.module.inventory.mapper.InvStockMapper;
import com.lighterp.module.inventory.vo.CheckVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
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
 * 库存盘点单服务。
 * 创建：锁仓库行 → 校验同仓无未完成盘点单 → 对库存 > 0 的商品生成快照（book_qty）。
 * 审核：按实时库存重算 book_qty 与 diff，盘盈入库（7）、盘亏出库（8）。已审核不可作废。
 */
@Service
@RequiredArgsConstructor
public class CheckService {

    private final InvCheckMapper checkMapper;
    private final InvCheckItemMapper itemMapper;
    private final InvStockMapper stockMapper;
    private final InvFlowNoMapper flowNoMapper;
    private final BasWarehouseMapper warehouseMapper;
    private final BasProductMapper productMapper;
    private final StockService stockService;
    private final SeqService seqService;
    private final JdbcTemplate jdbcTemplate;
    private final RedisService redis;

    public PageResult<CheckVO> page(DocQuery q) {
        LambdaQueryWrapper<InvCheck> w = new LambdaQueryWrapper<>();
        if (q.getWarehouseId() != null) {
            w.eq(InvCheck::getWarehouseId, q.getWarehouseId());
        }
        if (q.getStatus() != null) {
            w.eq(InvCheck::getStatus, q.getStatus());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.apply("check_no LIKE {0}", kw);
        }
        w.orderByDesc(InvCheck::getCreateTime).orderByDesc(InvCheck::getId);
        Page<InvCheck> p = checkMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<CheckVO> list = new ArrayList<>();
        for (InvCheck c : p.getRecords()) {
            CheckVO vo = toVO(c, null, null, null);
            Long cnt = itemMapper.selectCount(new LambdaQueryWrapper<InvCheckItem>().eq(InvCheckItem::getCheckId, c.getId()));
            vo.setItemCount(cnt == null ? 0 : cnt.intValue());
            list.add(vo);
        }
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    public CheckVO detail(Long id) {
        InvCheck c = require(id);
        List<InvCheckItem> items = itemsOf(id);
        CheckVO vo = toVO(c, items, warehouseName(c.getWarehouseId()), productMap(items));
        for (CheckVO.Item it : vo.getItems()) {
            InvStock s = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                    .eq(InvStock::getWarehouseId, c.getWarehouseId()).eq(InvStock::getProductId, it.getProductId()));
            it.setCurrentQty(s == null ? BigDecimal.ZERO : s.getQuantity());
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CheckCreateRequest req) {
        // 锁仓库行，防止同仓并发创建多张草稿盘点单
        List<Long> locked = jdbcTemplate.queryForList("SELECT id FROM bas_warehouse WHERE id = ? AND deleted = 0 FOR UPDATE",
                Long.class, req.getWarehouseId());
        if (locked.isEmpty()) {
            throw new BizException("仓库不存在");
        }
        Long draftCnt = checkMapper.selectCount(new LambdaQueryWrapper<InvCheck>()
                .eq(InvCheck::getWarehouseId, req.getWarehouseId()).eq(InvCheck::getStatus, OrderStatus.DRAFT.getCode()));
        if (draftCnt != null && draftCnt > 0) {
            throw new BizException("该仓库已有未完成的盘点单");
        }
        LocalDate today = LocalDate.now();
        String no = seqService.nextNo("PD", () -> flowNoMapper.maxCheckNo("PD" + today.format(DateTimeFormatter.BASIC_ISO_DATE)));
        InvCheck c = new InvCheck();
        c.setCheckNo(no);
        c.setWarehouseId(req.getWarehouseId());
        c.setCheckDate(today);
        c.setStatus(OrderStatus.DRAFT.getCode());
        c.setRemark(req.getRemark());
        c.setDeleted(0);
        checkMapper.insert(c);
        // 快照：该仓库库存 > 0 的商品
        List<InvStock> stocks = stockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getWarehouseId, req.getWarehouseId()).gt(InvStock::getQuantity, BigDecimal.ZERO)
                .orderByAsc(InvStock::getProductId));
        for (InvStock s : stocks) {
            InvCheckItem it = new InvCheckItem();
            it.setCheckId(c.getId());
            it.setProductId(s.getProductId());
            it.setBookQty(s.getQuantity().setScale(3, RoundingMode.HALF_UP));
            itemMapper.insert(it);
        }
        return c.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveItems(Long id, CheckItemsRequest req) {
        InvCheck c = lock(id);
        if (c.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的盘点单可以录入实盘数");
        }
        Map<Long, InvCheckItem> existing = new HashMap<>();
        for (InvCheckItem it : itemsOf(id)) {
            existing.put(it.getId(), it);
        }
        for (CheckItemsRequest.Item in : req.getItems()) {
            InvCheckItem it = existing.get(in.getId());
            if (it == null) {
                throw new BizException("盘点明细不存在: " + in.getId());
            }
            it.setActualQty(in.getActualQty() == null ? null : in.getActualQty().setScale(3, RoundingMode.HALF_UP));
            itemMapper.updateById(it);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InvCheck c = lock(id);
        if (c.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("仅草稿状态的盘点单可以删除");
        }
        checkMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<InvCheckItem>().eq(InvCheckItem::getCheckId, id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        InvCheck c = lock(id);
        if (c.getStatus() != OrderStatus.DRAFT.getCode()) {
            throw new BizException("当前状态不允许审核");
        }
        List<InvCheckItem> items = itemsOf(id);
        boolean anyActual = items.stream().anyMatch(i -> i.getActualQty() != null);
        if (!anyActual) {
            throw new BizException("请至少录入一行实盘数量");
        }
        Long wh = c.getWarehouseId();
        LocalDate bizDate = c.getCheckDate() == null ? LocalDate.now() : c.getCheckDate();
        List<InvCheckItem> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(InvCheckItem::getProductId));
        for (InvCheckItem it : sorted) {
            // 锁库存行并取实时库存
            stockMapper.lockOrInit(wh, it.getProductId());
            InvStock cur = stockMapper.selectForUpdate(wh, it.getProductId());
            BigDecimal book = cur.getQuantity().setScale(3, RoundingMode.HALF_UP);
            it.setBookQty(book);
            if (it.getActualQty() == null) {
                it.setDiffQty(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
                it.setCostPrice(null);
                itemMapper.updateById(it);
                continue;
            }
            BigDecimal actual = it.getActualQty().setScale(3, RoundingMode.HALF_UP);
            BigDecimal diff = actual.subtract(book).setScale(3, RoundingMode.HALF_UP);
            it.setDiffQty(diff);
            if (diff.signum() > 0) {
                StockChangeResult r = stockService.stockIn(new StockCommand(wh, it.getProductId(), diff, null,
                        BizType.CHECK_GAIN, c.getId(), c.getCheckNo(), bizDate, "盘盈"));
                it.setCostPrice(r.price());
            } else if (diff.signum() < 0) {
                StockChangeResult r = stockService.stockOut(new StockCommand(wh, it.getProductId(), diff.abs(), null,
                        BizType.CHECK_LOSS, c.getId(), c.getCheckNo(), bizDate, "盘亏"));
                it.setCostPrice(r.price());
            } else {
                it.setCostPrice(null);
            }
            itemMapper.updateById(it);
        }
        c.setStatus(OrderStatus.EFFECTIVE.getCode());
        c.setAuditBy(SecurityUtils.getUserId());
        c.setAuditTime(LocalDateTime.now());
        checkMapper.updateById(c);
        evictReportCache();
    }

    /** 作废：盘点单已审核不允许作废（设计 §5.7 / 5.10） */
    public void voidOrder(Long id) {
        throw new BizException("盘点单不支持作废");
    }

    // ---------------- 内部 ----------------

    private InvCheck lock(Long id) {
        InvCheck c = checkMapper.selectForUpdate(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "盘点单不存在");
        }
        return c;
    }

    private InvCheck require(Long id) {
        InvCheck c = checkMapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "盘点单不存在");
        }
        return c;
    }

    private List<InvCheckItem> itemsOf(Long checkId) {
        return itemMapper.selectList(new LambdaQueryWrapper<InvCheckItem>()
                .eq(InvCheckItem::getCheckId, checkId).orderByAsc(InvCheckItem::getProductId));
    }

    private String warehouseName(Long id) {
        BasWarehouse w = warehouseMapper.selectById(id);
        return w == null ? null : w.getName();
    }

    private Map<Long, BasProduct> productMap(List<InvCheckItem> items) {
        Map<Long, BasProduct> map = new HashMap<>();
        for (InvCheckItem it : items) {
            map.computeIfAbsent(it.getProductId(), productMapper::selectById);
        }
        return map;
    }

    private CheckVO toVO(InvCheck c, List<InvCheckItem> items, String warehouseName, Map<Long, BasProduct> pmap) {
        CheckVO vo = new CheckVO();
        vo.setId(c.getId());
        vo.setCheckNo(c.getCheckNo());
        vo.setWarehouseId(c.getWarehouseId());
        vo.setWarehouseName(warehouseName != null ? warehouseName : warehouseName(c.getWarehouseId()));
        vo.setCheckDate(c.getCheckDate());
        vo.setStatus(c.getStatus());
        vo.setStatusName(statusLabel(c.getStatus()));
        vo.setRemark(c.getRemark());
        vo.setAuditBy(c.getAuditBy());
        vo.setAuditTime(c.getAuditTime());
        vo.setCreateTime(c.getCreateTime());
        if (items != null) {
            Map<Long, BasProduct> map = pmap != null ? pmap : productMap(items);
            for (InvCheckItem it : items) {
                CheckVO.Item v = new CheckVO.Item();
                v.setId(it.getId());
                v.setProductId(it.getProductId());
                BasProduct p = map.get(it.getProductId());
                if (p != null) {
                    v.setSkuNo(p.getSkuNo());
                    v.setProductName(p.getName());
                    v.setSpec(p.getSpec());
                    v.setUnit(p.getUnit());
                }
                v.setBookQty(it.getBookQty());
                v.setActualQty(it.getActualQty());
                v.setDiffQty(it.getDiffQty());
                v.setCostPrice(it.getCostPrice());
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
            case 1 -> "已审核";
            case 2 -> "已作废";
            default -> "";
        };
    }

    /** 盘点盈亏影响库存总值与预警，审核后清看板与简报缓存 */
    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }
}
