package com.lighterp.module.finance.service;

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
import com.lighterp.common.enums.PaymentType;
import com.lighterp.module.finance.dto.PaymentQuery;
import com.lighterp.module.finance.dto.PaymentRequest;
import com.lighterp.module.finance.entity.FinPayment;
import com.lighterp.module.finance.mapper.FinancePaymentMapper;
import com.lighterp.module.finance.vo.PaymentVO;
import com.lighterp.module.purchase.entity.PurOrder;
import com.lighterp.module.purchase.mapper.PurOrderMapper;
import com.lighterp.module.sales.entity.SalOrder;
import com.lighterp.module.sales.mapper.SalOrderMapper;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 收付款服务实现。
 * 数据范围：SALES 仅见收款(type=1)、PURCHASER 仅见付款(type=2)、WAREHOUSE/BOSS/ADMIN 见全部（设计 §4.4）。
 */
@Service
@RequiredArgsConstructor
public class FinancePaymentServiceImpl implements FinancePaymentService {

    private final FinancePaymentMapper paymentMapper;
    private final PurOrderMapper purOrderMapper;
    private final SalOrderMapper salOrderMapper;
    private final com.lighterp.module.basic.mapper.BasSupplierMapper supplierMapper;
    private final com.lighterp.module.basic.mapper.BasCustomerMapper customerMapper;
    private final SysUserMapper userMapper;
    private final SeqService seqService;
    private final RedisService redis;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPurchasePayment(Long orderId, PaymentRequest req) {
        PurOrder order = purOrderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "采购单不存在");
        }
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BizException("仅已生效的采购单可以付款");
        }
        BigDecimal amount = normalizeAmount(req);
        BigDecimal paid = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        BigDecimal total = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        if (paid.add(amount).compareTo(total) > 0) {
            throw new BizException("付款金额超过未付金额");
        }
        LocalDate payDate = normalizePayDate(req);
        int method = normalizeMethod(req);
        Long id = insertPayment(PaymentType.PAYMENT, orderId, order.getOrderNo(), order.getSupplierId(),
                supplierName(order.getSupplierId()), amount, payDate, method, req.getRemark());
        // 更新已付金额
        PurOrder upd = new PurOrder();
        upd.setId(orderId);
        upd.setPaidAmount(paid.add(amount).setScale(2, RoundingMode.HALF_UP));
        purOrderMapper.updateById(upd);
        evictReportCache();
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSalesReceipt(Long orderId, PaymentRequest req) {
        SalOrder order = salOrderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "销售单不存在");
        }
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BizException("仅已生效的销售单可以收款");
        }
        BigDecimal amount = normalizeAmount(req);
        BigDecimal received = order.getReceivedAmount() == null ? BigDecimal.ZERO : order.getReceivedAmount();
        BigDecimal total = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        if (received.add(amount).compareTo(total) > 0) {
            throw new BizException("收款金额超过未收金额");
        }
        LocalDate payDate = normalizePayDate(req);
        int method = normalizeMethod(req);
        Long id = insertPayment(PaymentType.RECEIPT, orderId, order.getOrderNo(), order.getCustomerId(),
                customerName(order.getCustomerId()), amount, payDate, method, req.getRemark());
        SalOrder upd = new SalOrder();
        upd.setId(orderId);
        upd.setReceivedAmount(received.add(amount).setScale(2, RoundingMode.HALF_UP));
        salOrderMapper.updateById(upd);
        evictReportCache();
        return id;
    }

    @Override
    public PageResult<PaymentVO> page(PaymentQuery q) {
        LambdaQueryWrapper<FinPayment> w = new LambdaQueryWrapper<>();
        Integer scope = scopeType();
        if (scope != null) {
            // 按角色强制覆盖查询类型，忽略前端传入
            w.eq(FinPayment::getType, scope);
        } else if (q.getType() != null) {
            w.eq(FinPayment::getType, q.getType());
        }
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("payment_no LIKE {0}", kw).or().apply("source_order_no LIKE {0}", kw)
                    .or().apply("partner_name LIKE {0}", kw));
        }
        if (StrUtils.isNotBlank(q.getBeginDate())) {
            w.ge(FinPayment::getPayDate, parseDate(q.getBeginDate()));
        }
        if (StrUtils.isNotBlank(q.getEndDate())) {
            w.le(FinPayment::getPayDate, parseDate(q.getEndDate()));
        }
        w.orderByDesc(FinPayment::getPayDate).orderByDesc(FinPayment::getId);
        Page<FinPayment> p = paymentMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        List<PaymentVO> list = toVOs(p.getRecords());
        return PageResult.of(list, p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public PaymentVO detail(Long id) {
        FinPayment p = paymentMapper.selectById(id);
        if (p == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "收付款记录不存在");
        }
        Integer scope = scopeType();
        if (scope != null && !scope.equals(p.getType())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该收付款记录");
        }
        List<PaymentVO> list = toVOs(List.of(p));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<PaymentVO> listBySourceOrder(Integer type, Long sourceOrderId) {
        Integer scope = scopeType();
        if (scope != null && !scope.equals(type)) {
            return List.of();
        }
        List<FinPayment> rows = paymentMapper.selectList(new LambdaQueryWrapper<FinPayment>()
                .eq(FinPayment::getType, type).eq(FinPayment::getSourceOrderId, sourceOrderId)
                .orderByAsc(FinPayment::getPayDate).orderByAsc(FinPayment::getId));
        return toVOs(rows);
    }

    // ---------------- 内部 ----------------

    /**
     * 当前登录用户的收付款可见类型：null = 全部；1 = 仅收款；2 = 仅付款。
     */
    private Integer scopeType() {
        LoginUser lu = SecurityUtils.getLoginUser();
        if (lu == null || lu.getRoles() == null) {
            return null;
        }
        List<String> roles = lu.getRoles();
        if (roles.contains("ADMIN") || roles.contains("WAREHOUSE") || roles.contains("BOSS")) {
            return null;
        }
        boolean sales = roles.contains("SALES");
        boolean purchaser = roles.contains("PURCHASER");
        if (sales && !purchaser) {
            return PaymentType.RECEIPT.getCode();
        }
        if (purchaser && !sales) {
            return PaymentType.PAYMENT.getCode();
        }
        return null;
    }

    private BigDecimal normalizeAmount(PaymentRequest req) {
        if (req == null || req.getAmount() == null) {
            throw new BizException("金额不能为空");
        }
        BigDecimal amount = req.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new BizException("金额必须大于 0");
        }
        return amount;
    }

    private LocalDate normalizePayDate(PaymentRequest req) {
        LocalDate d = req.getPayDate() == null ? LocalDate.now() : req.getPayDate();
        if (d.isAfter(LocalDate.now())) {
            throw new BizException("收付款日期不能晚于今天");
        }
        return d;
    }

    private int normalizeMethod(PaymentRequest req) {
        int method = req.getMethod() == null ? 1 : req.getMethod();
        if (method < 1 || method > 5) {
            throw new BizException("收付款方式无效");
        }
        return method;
    }

    private Long insertPayment(PaymentType type, Long sourceOrderId, String sourceOrderNo, Long partnerId,
                               String partnerName, BigDecimal amount, LocalDate payDate, int method, String remark) {
        String prefix = type == PaymentType.RECEIPT ? "SK" : "FK";
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String no = seqService.nextNo(prefix, () -> paymentMapper.maxPaymentNo(prefix + day));
        FinPayment p = new FinPayment();
        p.setPaymentNo(no);
        p.setType(type.getCode());
        p.setSourceOrderId(sourceOrderId);
        p.setSourceOrderNo(sourceOrderNo);
        p.setPartnerId(partnerId);
        p.setPartnerName(partnerName == null ? "" : partnerName);
        p.setAmount(amount);
        p.setPayDate(payDate);
        p.setMethod(method);
        p.setRemark(remark);
        paymentMapper.insert(p);
        return p.getId();
    }

    private String supplierName(Long id) {
        if (id == null) {
            return "";
        }
        com.lighterp.module.basic.entity.BasSupplier s = supplierMapper.selectById(id);
        return s == null ? "" : s.getName();
    }

    private String customerName(Long id) {
        if (id == null) {
            return "";
        }
        com.lighterp.module.basic.entity.BasCustomer c = customerMapper.selectById(id);
        return c == null ? "" : c.getName();
    }

    private LocalDate parseDate(String s) {
        try {
            return LocalDate.parse(s.trim());
        } catch (Exception e) {
            throw new BizException("日期格式错误");
        }
    }

    private void evictReportCache() {
        redis.deleteQuietly(CacheKeys.dashboard(), CacheKeys.brief());
    }

    private List<PaymentVO> toVOs(List<FinPayment> rows) {
        Map<Long, String> userNames = new HashMap<>();
        List<PaymentVO> list = new ArrayList<>();
        for (FinPayment p : rows) {
            PaymentVO vo = new PaymentVO();
            vo.setId(p.getId());
            vo.setPaymentNo(p.getPaymentNo());
            vo.setType(p.getType());
            vo.setTypeName(PaymentType.labelOf(p.getType()));
            vo.setSourceOrderId(p.getSourceOrderId());
            vo.setSourceOrderNo(p.getSourceOrderNo());
            vo.setPartnerId(p.getPartnerId());
            vo.setPartnerName(p.getPartnerName());
            vo.setAmount(p.getAmount());
            vo.setPayDate(p.getPayDate());
            vo.setMethod(p.getMethod());
            vo.setMethodName(PaymentType.methodLabel(p.getMethod()));
            vo.setRemark(p.getRemark());
            vo.setCreateBy(p.getCreateBy());
            if (p.getCreateBy() != null) {
                String name = userNames.computeIfAbsent(p.getCreateBy(), uid -> {
                    SysUser u = userMapper.selectById(uid);
                    if (u == null) {
                        return "";
                    }
                    return StrUtils.isNotBlank(u.getNickname()) ? u.getNickname() : u.getUsername();
                });
                vo.setCreateByName(name);
            }
            vo.setCreateTime(p.getCreateTime());
            list.add(vo);
        }
        return list;
    }
}
