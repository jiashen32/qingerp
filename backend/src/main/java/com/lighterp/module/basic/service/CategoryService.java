package com.lighterp.module.basic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.module.basic.dto.CategorySaveRequest;
import com.lighterp.module.basic.entity.BasCategory;
import com.lighterp.module.basic.mapper.BasCategoryMapper;
import com.lighterp.module.basic.vo.CategoryVO;
import com.lighterp.module.basic.mapper.BasProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品分类服务：两级树。
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final BasCategoryMapper categoryMapper;
    private final BasProductMapper productMapper;

    public List<CategoryVO> tree() {
        List<BasCategory> all = categoryMapper.selectList(new LambdaQueryWrapper<BasCategory>()
                .orderByAsc(BasCategory::getSort).orderByAsc(BasCategory::getId));
        Map<Long, CategoryVO> map = new LinkedHashMap<>();
        for (BasCategory c : all) {
            CategoryVO vo = new CategoryVO();
            vo.setId(c.getId());
            vo.setParentId(c.getParentId());
            vo.setName(c.getName());
            vo.setSort(c.getSort());
            vo.setStatus(c.getStatus());
            map.put(c.getId(), vo);
        }
        List<CategoryVO> roots = new ArrayList<>();
        for (CategoryVO vo : map.values()) {
            Long pid = vo.getParentId();
            if (pid != null && pid != 0 && map.containsKey(pid)) {
                map.get(pid).getChildren().add(vo);
            } else {
                roots.add(vo);
            }
        }
        sort(roots);
        return roots;
    }

    public CategoryVO detail(Long id) {
        return toVO(require(id));
    }

    public Long create(CategorySaveRequest req) {
        if (req.getParentId() != null && req.getParentId() != 0) {
            require(req.getParentId());
        }
        BasCategory c = new BasCategory();
        c.setParentId(req.getParentId() == null ? 0L : req.getParentId());
        c.setName(req.getName().trim());
        c.setSort(req.getSort() == null ? 0 : req.getSort());
        c.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        c.setDeleted(0);
        categoryMapper.insert(c);
        return c.getId();
    }

    public void update(Long id, CategorySaveRequest req) {
        require(id);
        Long pid = req.getParentId() == null ? 0L : req.getParentId();
        if (pid.equals(id)) {
            throw new BizException("上级分类不能是自身");
        }
        if (pid != 0) {
            require(pid);
        }
        BasCategory c = new BasCategory();
        c.setId(id);
        c.setParentId(pid);
        c.setName(req.getName().trim());
        c.setSort(req.getSort() == null ? 0 : req.getSort());
        c.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        categoryMapper.updateById(c);
    }

    public void delete(Long id) {
        require(id);
        Long children = categoryMapper.selectCount(new LambdaQueryWrapper<BasCategory>().eq(BasCategory::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException("该分类下存在子分类，无法删除");
        }
        Long products = productMapper.selectCount(new LambdaQueryWrapper<com.lighterp.module.basic.entity.BasProduct>()
                .eq(com.lighterp.module.basic.entity.BasProduct::getCategoryId, id));
        if (products != null && products > 0) {
            throw new BizException("该分类下存在商品，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        require(id);
        BasCategory c = new BasCategory();
        c.setId(id);
        c.setStatus(status);
        categoryMapper.updateById(c);
    }

    private BasCategory require(Long id) {
        BasCategory c = categoryMapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
        }
        return c;
    }

    private void sort(List<CategoryVO> list) {
        list.sort(Comparator.comparing((CategoryVO c) -> c.getSort() == null ? 0 : c.getSort())
                .thenComparing(CategoryVO::getId));
        for (CategoryVO c : list) {
            if (!c.getChildren().isEmpty()) {
                sort(c.getChildren());
            }
        }
    }

    private CategoryVO toVO(BasCategory c) {
        CategoryVO vo = new CategoryVO();
        vo.setId(c.getId());
        vo.setParentId(c.getParentId());
        vo.setName(c.getName());
        vo.setSort(c.getSort());
        vo.setStatus(c.getStatus());
        return vo;
    }
}
