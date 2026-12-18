package com.lighterp.module.inventory.service;

import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.RedisService;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.exception.InsufficientStockException;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.inventory.entity.InvFlow;
import com.lighterp.module.inventory.entity.InvStock;
import com.lighterp.module.inventory.mapper.InvFlowMapper;
import com.lighterp.module.inventory.mapper.InvStockMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 库存服务实现：SELECT ... FOR UPDATE 行锁 + 移动加权平均 + 流水记录。
 * 调用方负责按 (warehouseId, productId) 升序调用以避免死锁。
 */
@Service
@RequiredArgsConstructor
public class StockServiceImpl implements StockService {

    private final InvStockMapper stockMapper;
    private final InvFlowMapper flowMapper;
    private final BasProductMapper productMapper;
    private final RedisService redis;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public StockChangeResult stockIn(StockCommand cmd) {
        validate(cmd);
        Long wh = cmd.warehouseId();
        Long pid = cmd.productId();
        BigDecimal qty = cmd.quantity().setScale(3, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new BizException("入库数量必须大于 0");
        }
        stockMapper.lockOrInit(wh, pid);
        InvStock stock = stockMapper.selectForUpdate(wh, pid);
        BigDecimal oldQty = stock.getQuantity();
        BigDecimal oldAvg = stock.getAvgCost();
        BigDecimal price = resolvePrice(cmd.price(), oldAvg, pid);
        BigDecimal amount = StockCalculator.lineAmount(qty, price);
        BigDecimal newQty = oldQty.add(qty).setScale(3, RoundingMode.HALF_UP);
        // 显式指定成本或自动价（price 已解析为当前均价/参考进价）都按移动加权平均公式重算均价
        BigDecimal newAvg = StockCalculator.inboundAvg(oldQty, oldAvg, qty, amount);
        stock.setQuantity(newQty);
        stock.setAvgCost(newAvg);
        stock.setUpdateTime(LocalDateTime.now());
        stockMapper.updateById(stock);
        insertFlow(wh, pid, cmd, 1, qty, price, amount, oldQty, newQty);
        evict(wh, pid);
        return new StockChangeResult(oldQty, newQty, price, amount, newAvg);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public StockChangeResult stockOut(StockCommand cmd) {
        validate(cmd);
        Long wh = cmd.warehouseId();
        Long pid = cmd.productId();
        BigDecimal qty = cmd.quantity().setScale(3, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new BizException("出库数量必须大于 0");
        }
        InvStock stock = stockMapper.selectForUpdate(wh, pid);
        if (stock == null || stock.getQuantity().compareTo(qty) < 0) {
            String productName = productName(pid);
            BigDecimal cur = stock == null ? BigDecimal.ZERO : stock.getQuantity();
            throw new InsufficientStockException(productName, cur, qty);
        }
        BigDecimal oldQty = stock.getQuantity();
        BigDecimal avg = stock.getAvgCost();
        BigDecimal price = avg.setScale(4, RoundingMode.HALF_UP);
        BigDecimal amount = StockCalculator.outboundCost(qty, avg);
        BigDecimal newQty = oldQty.subtract(qty).setScale(3, RoundingMode.HALF_UP);
        stock.setQuantity(newQty);
        stock.setUpdateTime(LocalDateTime.now());
        stockMapper.updateById(stock);
        insertFlow(wh, pid, cmd, -1, qty, price, amount, oldQty, newQty);
        evict(wh, pid);
        return new StockChangeResult(oldQty, newQty, price, amount, avg);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public StockSnapshot getForUpdate(Long warehouseId, Long productId) {
        stockMapper.lockOrInit(warehouseId, productId);
        InvStock s = stockMapper.selectForUpdate(warehouseId, productId);
        return new StockSnapshot(warehouseId, productId, s.getQuantity(), s.getAvgCost());
    }

    private void validate(StockCommand cmd) {
        if (cmd == null || cmd.warehouseId() == null || cmd.productId() == null || cmd.quantity() == null) {
            throw new BizException("库存指令参数不完整");
        }
        if (cmd.bizType() == null) {
            throw new BizException("库存指令缺少业务类型");
        }
        if (cmd.bizDate() == null) {
            throw new BizException("库存指令缺少业务日期");
        }
        if (cmd.quantity().signum() <= 0) {
            throw new BizException("数量必须大于 0");
        }
    }

    private BigDecimal resolvePrice(BigDecimal given, BigDecimal oldAvg, Long pid) {
        if (given != null) {
            if (given.signum() < 0) {
                throw new BizException("入库单价不能为负数");
            }
            return given.setScale(4, RoundingMode.HALF_UP);
        }
        if (oldAvg != null && oldAvg.signum() > 0) {
            return oldAvg.setScale(4, RoundingMode.HALF_UP);
        }
        BasProduct p = productMapper.selectById(pid);
        BigDecimal ref = p == null || p.getPurchasePrice() == null ? BigDecimal.ZERO : p.getPurchasePrice();
        return ref.setScale(4, RoundingMode.HALF_UP);
    }

    private void insertFlow(Long wh, Long pid, StockCommand cmd, int direction, BigDecimal qty,
                            BigDecimal price, BigDecimal amount, BigDecimal before, BigDecimal after) {
        InvFlow f = new InvFlow();
        f.setWarehouseId(wh);
        f.setProductId(pid);
        f.setBizType(cmd.bizType().getCode());
        f.setBizId(cmd.bizId());
        f.setBizNo(cmd.bizNo());
        f.setBizDate(cmd.bizDate());
        f.setDirection(direction);
        f.setQuantity(qty);
        f.setPrice(price);
        f.setAmount(amount);
        f.setBeforeQty(before);
        f.setAfterQty(after);
        Long uid = SecurityUtils.getUserId();
        f.setOperId(uid);
        String name = SecurityUtils.getNickname();
        if (name == null) {
            name = SecurityUtils.getUsername();
        }
        f.setOperName(name == null ? "system" : name);
        f.setOperTime(LocalDateTime.now());
        f.setRemark(cmd.remark());
        flowMapper.insert(f);
    }

    private String productName(Long pid) {
        BasProduct p = productMapper.selectById(pid);
        return p == null ? String.valueOf(pid) : p.getName();
    }

    private void evict(Long wh, Long pid) {
        redis.deleteQuietly(CacheKeys.stock(wh, pid), CacheKeys.stockDetail(pid));
    }
}
