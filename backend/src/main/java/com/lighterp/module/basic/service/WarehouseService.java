package com.lighterp.module.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.RedisService;
import com.lighterp.module.basic.dto.WarehouseSaveRequest;
import com.lighterp.module.basic.entity.BasWarehouse;
import com.lighterp.module.basic.mapper.BasWarehouseMapper;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.basic.vo.WarehouseVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 仓库服务。仓库下拉选项走 Redis 缓存（10 分钟），写操作后删除缓存。
 */
@Service
@RequiredArgsConstructor
public class WarehouseService {

    private static final long CACHE_MINUTES = 10;

    private final BasWarehouseMapper warehouseMapper;
    private final RedisService redis;
    private final JdbcTemplate jdbcTemplate;

    public List<WarehouseVO> list() {
        List<BasWarehouse> rows = warehouseMapper.selectList(new LambdaQueryWrapper<BasWarehouse>()
                .orderByDesc(BasWarehouse::getIsDefault).orderByAsc(BasWarehouse::getId));
        List<WarehouseVO> out = new ArrayList<>();
        for (BasWarehouse w : rows) {
            out.add(toVO(w));
        }
        return out;
    }

    public WarehouseVO detail(Long id) {
        return toVO(require(id));
    }

    /** 下拉选项（启用仓库），带缓存 */
    public List<OptionVO> options() {
        List<OptionVO> cached = redis.getObject(CacheKeys.warehouses(), new TypeReference<List<OptionVO>>() { });
        if (cached != null) {
            return cached;
        }
        List<BasWarehouse> rows = warehouseMapper.selectList(new LambdaQueryWrapper<BasWarehouse>()
                .eq(BasWarehouse::getStatus, 1)
                .orderByDesc(BasWarehouse::getIsDefault).orderByAsc(BasWarehouse::getId));
        List<OptionVO> out = new ArrayList<>();
        for (BasWarehouse w : rows) {
            out.add(new OptionVO(w.getId(), w.getCode(), w.getName(), w.getIsDefault()));
        }
        try {
            redis.setObject(CacheKeys.warehouses(), out, CACHE_MINUTES, TimeUnit.MINUTES);
        } catch (RuntimeException ignored) {
            // Redis 降级
        }
        return out;
    }

    /** 默认仓库 ID（无默认则取第一个启用仓库，再无则 null） */
    public Long defaultWarehouseId() {
        List<OptionVO> opts = options();
        for (OptionVO o : opts) {
            if (o.getIsDefault() != null && o.getIsDefault() == 1) {
                return o.getId();
            }
        }
        return opts.isEmpty() ? null : opts.get(0).getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(WarehouseSaveRequest req) {
        String code = req.getCode().trim();
        Long exists = warehouseMapper.selectCount(new LambdaQueryWrapper<BasWarehouse>().eq(BasWarehouse::getCode, code));
        if (exists != null && exists > 0) {
            throw new BizException("仓库编码已存在");
        }
        int isDefault = req.getIsDefault() == null ? 0 : req.getIsDefault();
        if (isDefault == 1) {
            clearDefault(null);
        }
        BasWarehouse w = new BasWarehouse();
        w.setCode(code);
        w.setName(req.getName().trim());
        w.setManager(req.getManager());
        w.setPhone(req.getPhone());
        w.setAddress(req.getAddress());
        w.setIsDefault(isDefault);
        w.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        w.setRemark(req.getRemark());
        w.setDeleted(0);
        warehouseMapper.insert(w);
        evictCache();
        return w.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, WarehouseSaveRequest req) {
        BasWarehouse old = require(id);
        String code = req.getCode().trim();
        if (!code.equals(old.getCode())) {
            Long exists = warehouseMapper.selectCount(new LambdaQueryWrapper<BasWarehouse>()
                    .eq(BasWarehouse::getCode, code).ne(BasWarehouse::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException("仓库编码已存在");
            }
        }
        int isDefault = req.getIsDefault() == null ? old.getIsDefault() : req.getIsDefault();
        if (isDefault == 1 && (old.getIsDefault() == null || old.getIsDefault() != 1)) {
            clearDefault(id);
        }
        BasWarehouse w = new BasWarehouse();
        w.setId(id);
        w.setCode(code);
        w.setName(req.getName().trim());
        w.setManager(req.getManager());
        w.setPhone(req.getPhone());
        w.setAddress(req.getAddress());
        w.setIsDefault(isDefault);
        w.setStatus(req.getStatus() == null ? old.getStatus() : req.getStatus());
        w.setRemark(req.getRemark());
        warehouseMapper.updateById(w);
        evictCache();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        BasWarehouse old = require(id);
        if (isReferenced(id)) {
            throw new BizException("该仓库已被业务单据或库存引用，无法删除");
        }
        if (old.getIsDefault() != null && old.getIsDefault() == 1) {
            throw new BizException("默认仓库不能删除");
        }
        warehouseMapper.deleteById(id);
        evictCache();
    }

    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        require(id);
        BasWarehouse w = new BasWarehouse();
        w.setId(id);
        w.setStatus(status);
        warehouseMapper.updateById(w);
        evictCache();
    }

    private boolean isReferenced(Long id) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT (SELECT COUNT(*) FROM inv_stock WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_flow WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM pur_order WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM sal_order WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_adjust WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_check WHERE warehouse_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_transfer WHERE from_warehouse_id = ? OR to_warehouse_id = ?)",
                Long.class, id, id, id, id, id, id, id, id);
        return cnt != null && cnt > 0;
    }

    private void clearDefault(Long exceptId) {
        BasWarehouse upd = new BasWarehouse();
        upd.setIsDefault(0);
        var w = new LambdaQueryWrapper<BasWarehouse>().eq(BasWarehouse::getIsDefault, 1);
        if (exceptId != null) {
            w.ne(BasWarehouse::getId, exceptId);
        }
        warehouseMapper.update(upd, w);
    }

    private void evictCache() {
        redis.deleteQuietly(CacheKeys.warehouses());
    }

    private BasWarehouse require(Long id) {
        BasWarehouse w = warehouseMapper.selectById(id);
        if (w == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "仓库不存在");
        }
        return w;
    }

    private WarehouseVO toVO(BasWarehouse w) {
        WarehouseVO vo = new WarehouseVO();
        vo.setId(w.getId());
        vo.setCode(w.getCode());
        vo.setName(w.getName());
        vo.setManager(w.getManager());
        vo.setPhone(w.getPhone());
        vo.setAddress(w.getAddress());
        vo.setIsDefault(w.getIsDefault());
        vo.setStatus(w.getStatus());
        vo.setRemark(w.getRemark());
        vo.setCreateTime(w.getCreateTime());
        return vo;
    }
}
