package com.lighterp.module.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.StrUtils;
import com.lighterp.module.basic.dto.ProductQuery;
import com.lighterp.module.basic.dto.ProductSaveRequest;
import com.lighterp.module.basic.entity.BasCategory;
import com.lighterp.module.basic.entity.BasProduct;
import com.lighterp.module.basic.mapper.BasCategoryMapper;
import com.lighterp.module.basic.mapper.BasProductMapper;
import com.lighterp.module.basic.vo.ProductOptionVO;
import com.lighterp.module.basic.vo.ProductVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品档案服务。
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final BasProductMapper productMapper;
    private final BasCategoryMapper categoryMapper;
    private final JdbcTemplate jdbcTemplate;

    public PageResult<ProductVO> page(ProductQuery q) {
        LambdaQueryWrapper<BasProduct> w = new LambdaQueryWrapper<>();
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("sku_no LIKE {0}", kw)
                    .or().apply("barcode LIKE {0}", kw));
        }
        if (q.getCategoryId() != null) {
            List<Long> ids = new ArrayList<>();
            ids.add(q.getCategoryId());
            List<BasCategory> subs = categoryMapper.selectList(new LambdaQueryWrapper<BasCategory>()
                    .eq(BasCategory::getParentId, q.getCategoryId()));
            for (BasCategory c : subs) {
                ids.add(c.getId());
            }
            w.in(BasProduct::getCategoryId, ids);
        }
        if (q.getStatus() != null) {
            w.eq(BasProduct::getStatus, q.getStatus());
        }
        w.orderByDesc(BasProduct::getId);
        Page<BasProduct> page = productMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        Map<Long, String> catNames = categoryNames();
        List<ProductVO> list = new ArrayList<>();
        for (BasProduct p : page.getRecords()) {
            list.add(toVO(p, catNames));
        }
        return PageResult.of(list, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    public ProductVO detail(Long id) {
        return toVO(require(id), categoryNames());
    }

    /** 条码精确查找（未删除；停用也返回） */
    public ProductVO byBarcode(String barcode) {
        BasProduct p = productMapper.selectOne(new LambdaQueryWrapper<BasProduct>()
                .eq(BasProduct::getBarcode, barcode).last("LIMIT 1"));
        if (p == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未找到条码对应的商品");
        }
        return toVO(p, categoryNames());
    }

    /** 下拉选项：仅启用商品，keyword 匹配名称/编码/条码，最多 50 条 */
    public List<ProductOptionVO> options(String keyword) {
        LambdaQueryWrapper<BasProduct> w = new LambdaQueryWrapper<BasProduct>().eq(BasProduct::getStatus, 1);
        String kw = StrUtils.like(keyword);
        if (kw != null) {
            w.and(x -> x.apply("name LIKE {0}", kw).or().apply("sku_no LIKE {0}", kw)
                    .or().apply("barcode LIKE {0}", kw));
        }
        w.orderByAsc(BasProduct::getId).last("LIMIT 50");
        List<ProductOptionVO> out = new ArrayList<>();
        for (BasProduct p : productMapper.selectList(w)) {
            out.add(toOption(p));
        }
        return out;
    }

    public Long create(ProductSaveRequest req) {
        String sku = req.getSkuNo().trim();
        Long exists = productMapper.selectCount(new LambdaQueryWrapper<BasProduct>().eq(BasProduct::getSkuNo, sku));
        if (exists != null && exists > 0) {
            throw new BizException("商品编码已存在");
        }
        validateStockRange(req);
        if (req.getCategoryId() != null && categoryMapper.selectById(req.getCategoryId()) == null) {
            throw new BizException("分类不存在");
        }
        BasProduct p = new BasProduct();
        apply(p, req, sku);
        p.setDeleted(0);
        productMapper.insert(p);
        return p.getId();
    }

    public void update(Long id, ProductSaveRequest req) {
        BasProduct old = require(id);
        String sku = req.getSkuNo().trim();
        if (!sku.equals(old.getSkuNo())) {
            Long exists = productMapper.selectCount(new LambdaQueryWrapper<BasProduct>()
                    .eq(BasProduct::getSkuNo, sku).ne(BasProduct::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException("商品编码已存在");
            }
        }
        validateStockRange(req);
        if (req.getCategoryId() != null && categoryMapper.selectById(req.getCategoryId()) == null) {
            throw new BizException("分类不存在");
        }
        BasProduct p = new BasProduct();
        p.setId(id);
        apply(p, req, sku);
        productMapper.updateById(p);
    }

    public void delete(Long id) {
        require(id);
        if (isReferencedByBusiness(id)) {
            throw new BizException("该商品已被库存或业务单据引用，无法删除");
        }
        productMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        require(id);
        BasProduct p = new BasProduct();
        p.setId(id);
        p.setStatus(status);
        productMapper.updateById(p);
    }

    public BasProduct require(Long id) {
        BasProduct p = productMapper.selectById(id);
        if (p == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
        return p;
    }

    private boolean isReferencedByBusiness(Long id) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT (SELECT COUNT(*) FROM inv_stock WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_flow WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM pur_order_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM pur_return_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM sal_order_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM sal_return_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_adjust_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_check_item WHERE product_id = ?) "
                        + "+ (SELECT COUNT(*) FROM inv_transfer_item WHERE product_id = ?)",
                Long.class, id, id, id, id, id, id, id, id, id);
        return cnt != null && cnt > 0;
    }

    private void validateStockRange(ProductSaveRequest req) {
        if (req.getMaxStock() != null && req.getMinStock() != null
                && req.getMaxStock().signum() > 0 && req.getMaxStock().compareTo(req.getMinStock()) < 0) {
            throw new BizException("库存上限不能小于库存下限");
        }
    }

    private void apply(BasProduct p, ProductSaveRequest req, String sku) {
        p.setSkuNo(sku);
        p.setName(req.getName().trim());
        p.setCategoryId(req.getCategoryId());
        p.setSpec(req.getSpec());
        p.setUnit(req.getUnit());
        p.setBarcode(StrUtils.isBlank(req.getBarcode()) ? null : req.getBarcode().trim());
        p.setPurchasePrice(scale4(req.getPurchasePrice()));
        p.setSalePrice(scale4(req.getSalePrice()));
        p.setMinStock(scale3(req.getMinStock()));
        p.setMaxStock(scale3(req.getMaxStock()));
        p.setImage(req.getImage());
        p.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        p.setRemark(req.getRemark());
    }

    private BigDecimal scale4(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal scale3(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(3, RoundingMode.HALF_UP);
    }

    private Map<Long, String> categoryNames() {
        Map<Long, String> map = new HashMap<>();
        for (BasCategory c : categoryMapper.selectList(null)) {
            map.put(c.getId(), c.getName());
        }
        return map;
    }

    private ProductVO toVO(BasProduct p, Map<Long, String> catNames) {
        ProductVO vo = new ProductVO();
        vo.setId(p.getId());
        vo.setSkuNo(p.getSkuNo());
        vo.setName(p.getName());
        vo.setCategoryId(p.getCategoryId());
        vo.setCategoryName(p.getCategoryId() == null ? null : catNames.get(p.getCategoryId()));
        vo.setSpec(p.getSpec());
        vo.setUnit(p.getUnit());
        vo.setBarcode(p.getBarcode());
        vo.setPurchasePrice(p.getPurchasePrice());
        vo.setSalePrice(p.getSalePrice());
        vo.setMinStock(p.getMinStock());
        vo.setMaxStock(p.getMaxStock());
        vo.setImage(p.getImage());
        vo.setStatus(p.getStatus());
        vo.setRemark(p.getRemark());
        vo.setCreateTime(p.getCreateTime());
        return vo;
    }

    private ProductOptionVO toOption(BasProduct p) {
        ProductOptionVO vo = new ProductOptionVO();
        vo.setId(p.getId());
        vo.setSkuNo(p.getSkuNo());
        vo.setName(p.getName());
        vo.setSpec(p.getSpec());
        vo.setUnit(p.getUnit());
        vo.setBarcode(p.getBarcode());
        vo.setPurchasePrice(p.getPurchasePrice());
        vo.setSalePrice(p.getSalePrice());
        vo.setImage(p.getImage());
        return vo;
    }
}
