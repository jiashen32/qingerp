package com.lighterp.module.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.StrUtils;
import com.lighterp.module.basic.dto.PartnerQuery;
import com.lighterp.module.basic.dto.SupplierSaveRequest;
import com.lighterp.module.basic.entity.BasSupplier;
import com.lighterp.module.basic.mapper.BasSupplierMapper;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.basic.vo.SupplierVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 供应商服务。
 */
@Service
@RequiredArgsConstructor
public class SupplierService {

    private final BasSupplierMapper supplierMapper;
    private final JdbcTemplate jdbcTemplate;

    public PageResult<SupplierVO> page(PartnerQuery q) {
        LambdaQueryWrapper<BasSupplier> w = new LambdaQueryWrapper<>();
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("code LIKE {0}", kw).or().apply("contact LIKE {0}", kw));
        }
        if (q.getStatus() != null) {
            w.eq(BasSupplier::getStatus, q.getStatus());
        }
        w.orderByDesc(BasSupplier::getId);
        Page<BasSupplier> page = supplierMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<SupplierVO> list = new ArrayList<>();
        for (BasSupplier s : page.getRecords()) {
            list.add(toVO(s));
        }
        return PageResult.of(list, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    public SupplierVO detail(Long id) {
        return toVO(require(id));
    }

    public List<OptionVO> options(String keyword) {
        LambdaQueryWrapper<BasSupplier> w = new LambdaQueryWrapper<BasSupplier>().eq(BasSupplier::getStatus, 1);
        String kw = StrUtils.like(keyword);
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("code LIKE {0}", kw));
        }
        w.orderByAsc(BasSupplier::getId).last("LIMIT 50");
        List<OptionVO> out = new ArrayList<>();
        for (BasSupplier s : supplierMapper.selectList(w)) {
            out.add(new OptionVO(s.getId(), s.getCode(), s.getName()));
        }
        return out;
    }

    public Long create(SupplierSaveRequest req) {
        String code = req.getCode().trim();
        Long exists = supplierMapper.selectCount(new LambdaQueryWrapper<BasSupplier>().eq(BasSupplier::getCode, code));
        if (exists != null && exists > 0) {
            throw new BizException("供应商编码已存在");
        }
        BasSupplier s = new BasSupplier();
        apply(s, req, code);
        s.setDeleted(0);
        supplierMapper.insert(s);
        return s.getId();
    }

    public void update(Long id, SupplierSaveRequest req) {
        BasSupplier old = require(id);
        String code = req.getCode().trim();
        if (!code.equals(old.getCode())) {
            Long exists = supplierMapper.selectCount(new LambdaQueryWrapper<BasSupplier>()
                    .eq(BasSupplier::getCode, code).ne(BasSupplier::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException("供应商编码已存在");
            }
        }
        BasSupplier s = new BasSupplier();
        s.setId(id);
        apply(s, req, code);
        supplierMapper.updateById(s);
    }

    public void delete(Long id) {
        require(id);
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT (SELECT COUNT(*) FROM pur_order WHERE supplier_id = ?) "
                        + "+ (SELECT COUNT(*) FROM pur_return WHERE supplier_id = ?) "
                        + "+ (SELECT COUNT(*) FROM fin_payment WHERE partner_id = ? AND source_order_id IN (SELECT id FROM pur_order))",
                Long.class, id, id, id);
        if (cnt != null && cnt > 0) {
            throw new BizException("该供应商已被业务单据引用，无法删除");
        }
        supplierMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        require(id);
        BasSupplier s = new BasSupplier();
        s.setId(id);
        s.setStatus(status);
        supplierMapper.updateById(s);
    }

    private void apply(BasSupplier s, SupplierSaveRequest req, String code) {
        s.setCode(code);
        s.setName(req.getName().trim());
        s.setContact(req.getContact());
        s.setPhone(req.getPhone());
        s.setAddress(req.getAddress());
        s.setInitPayable((req.getInitPayable() == null ? BigDecimal.ZERO : req.getInitPayable()).setScale(2, RoundingMode.HALF_UP));
        s.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        s.setRemark(req.getRemark());
    }

    private BasSupplier require(Long id) {
        BasSupplier s = supplierMapper.selectById(id);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "供应商不存在");
        }
        return s;
    }

    private SupplierVO toVO(BasSupplier s) {
        SupplierVO vo = new SupplierVO();
        vo.setId(s.getId());
        vo.setCode(s.getCode());
        vo.setName(s.getName());
        vo.setContact(s.getContact());
        vo.setPhone(s.getPhone());
        vo.setAddress(s.getAddress());
        vo.setInitPayable(s.getInitPayable());
        vo.setStatus(s.getStatus());
        vo.setRemark(s.getRemark());
        vo.setCreateTime(s.getCreateTime());
        return vo;
    }
}
