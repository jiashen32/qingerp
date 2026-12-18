package com.lighterp.module.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.StrUtils;
import com.lighterp.module.basic.dto.CustomerSaveRequest;
import com.lighterp.module.basic.dto.PartnerQuery;
import com.lighterp.module.basic.entity.BasCustomer;
import com.lighterp.module.basic.mapper.BasCustomerMapper;
import com.lighterp.module.basic.vo.CustomerVO;
import com.lighterp.module.basic.vo.OptionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户服务。
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final BasCustomerMapper customerMapper;
    private final JdbcTemplate jdbcTemplate;

    public PageResult<CustomerVO> page(PartnerQuery q) {
        LambdaQueryWrapper<BasCustomer> w = new LambdaQueryWrapper<>();
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("code LIKE {0}", kw).or().apply("contact LIKE {0}", kw));
        }
        if (q.getStatus() != null) {
            w.eq(BasCustomer::getStatus, q.getStatus());
        }
        w.orderByDesc(BasCustomer::getId);
        Page<BasCustomer> page = customerMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<CustomerVO> list = new ArrayList<>();
        for (BasCustomer c : page.getRecords()) {
            list.add(toVO(c));
        }
        return PageResult.of(list, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    public CustomerVO detail(Long id) {
        return toVO(require(id));
    }

    public List<OptionVO> options(String keyword) {
        LambdaQueryWrapper<BasCustomer> w = new LambdaQueryWrapper<BasCustomer>().eq(BasCustomer::getStatus, 1);
        String kw = StrUtils.like(keyword);
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("code LIKE {0}", kw));
        }
        w.orderByAsc(BasCustomer::getId).last("LIMIT 50");
        List<OptionVO> out = new ArrayList<>();
        for (BasCustomer c : customerMapper.selectList(w)) {
            out.add(new OptionVO(c.getId(), c.getCode(), c.getName()));
        }
        return out;
    }

    public Long create(CustomerSaveRequest req) {
        String code = req.getCode().trim();
        Long exists = customerMapper.selectCount(new LambdaQueryWrapper<BasCustomer>().eq(BasCustomer::getCode, code));
        if (exists != null && exists > 0) {
            throw new BizException("客户编码已存在");
        }
        BasCustomer c = new BasCustomer();
        apply(c, req, code);
        c.setDeleted(0);
        customerMapper.insert(c);
        return c.getId();
    }

    public void update(Long id, CustomerSaveRequest req) {
        BasCustomer old = require(id);
        String code = req.getCode().trim();
        if (!code.equals(old.getCode())) {
            Long exists = customerMapper.selectCount(new LambdaQueryWrapper<BasCustomer>()
                    .eq(BasCustomer::getCode, code).ne(BasCustomer::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException("客户编码已存在");
            }
        }
        BasCustomer c = new BasCustomer();
        c.setId(id);
        apply(c, req, code);
        customerMapper.updateById(c);
    }

    public void delete(Long id) {
        require(id);
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT (SELECT COUNT(*) FROM sal_order WHERE customer_id = ?) "
                        + "+ (SELECT COUNT(*) FROM sal_return WHERE customer_id = ?) "
                        + "+ (SELECT COUNT(*) FROM fin_payment WHERE partner_id = ? AND source_order_id IN (SELECT id FROM sal_order))",
                Long.class, id, id, id);
        if (cnt != null && cnt > 0) {
            throw new BizException("该客户已被业务单据引用，无法删除");
        }
        customerMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        require(id);
        BasCustomer c = new BasCustomer();
        c.setId(id);
        c.setStatus(status);
        customerMapper.updateById(c);
    }

    private void apply(BasCustomer c, CustomerSaveRequest req, String code) {
        c.setCode(code);
        c.setName(req.getName().trim());
        c.setContact(req.getContact());
        c.setPhone(req.getPhone());
        c.setAddress(req.getAddress());
        c.setCreditLimit((req.getCreditLimit() == null ? BigDecimal.ZERO : req.getCreditLimit()).setScale(2, RoundingMode.HALF_UP));
        c.setInitReceivable((req.getInitReceivable() == null ? BigDecimal.ZERO : req.getInitReceivable()).setScale(2, RoundingMode.HALF_UP));
        c.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        c.setRemark(req.getRemark());
    }

    private BasCustomer require(Long id) {
        BasCustomer c = customerMapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "客户不存在");
        }
        return c;
    }

    private CustomerVO toVO(BasCustomer c) {
        CustomerVO vo = new CustomerVO();
        vo.setId(c.getId());
        vo.setCode(c.getCode());
        vo.setName(c.getName());
        vo.setContact(c.getContact());
        vo.setPhone(c.getPhone());
        vo.setAddress(c.getAddress());
        vo.setCreditLimit(c.getCreditLimit());
        vo.setInitReceivable(c.getInitReceivable());
        vo.setStatus(c.getStatus());
        vo.setRemark(c.getRemark());
        vo.setCreateTime(c.getCreateTime());
        return vo;
    }
}
