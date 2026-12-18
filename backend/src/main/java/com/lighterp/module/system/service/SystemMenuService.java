package com.lighterp.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.module.system.dto.MenuSaveRequest;
import com.lighterp.module.system.entity.SysMenu;
import com.lighterp.module.system.mapper.SysMenuMapper;
import com.lighterp.module.system.mapper.SysRoleMenuMapper;
import com.lighterp.module.system.vo.MenuVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单管理服务。
 */
@Service
@RequiredArgsConstructor
public class SystemMenuService {

    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    /** 全部菜单树（含 M/C/F） */
    public List<MenuVO> tree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSort).orderByAsc(SysMenu::getId));
        return buildTree(all);
    }

    public MenuVO detail(Long id) {
        return toVO(requireMenu(id));
    }

    public Long create(MenuSaveRequest req) {
        if (req.getParentId() != null && req.getParentId() != 0) {
            SysMenu parent = menuMapper.selectById(req.getParentId());
            if (parent == null) {
                throw new BizException("上级菜单不存在");
            }
        }
        SysMenu m = new SysMenu();
        apply(m, req);
        menuMapper.insert(m);
        return m.getId();
    }

    public void update(Long id, MenuSaveRequest req) {
        requireMenu(id);
        if (req.getParentId() != null && req.getParentId().equals(id)) {
            throw new BizException("上级菜单不能是自身");
        }
        if (req.getParentId() != null && req.getParentId() != 0) {
            if (menuMapper.selectById(req.getParentId()) == null) {
                throw new BizException("上级菜单不存在");
            }
            if (hasAncestor(req.getParentId(), id)) {
                throw new BizException("上级菜单不能是自身的子菜单");
            }
        }
        SysMenu m = new SysMenu();
        m.setId(id);
        apply(m, req);
        menuMapper.updateById(m);
    }

    public void delete(Long id) {
        requireMenu(id);
        Long children = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException("存在子菜单，无法删除");
        }
        if (roleMenuMapper.countByMenuId(id) > 0) {
            throw new BizException("菜单已被角色引用，无法删除");
        }
        menuMapper.deleteById(id);
    }

    private void apply(SysMenu m, MenuSaveRequest req) {
        m.setParentId(req.getParentId() == null ? 0L : req.getParentId());
        m.setMenuName(req.getMenuName().trim());
        m.setMenuType(req.getMenuType());
        m.setPath(req.getPath());
        m.setComponent(req.getComponent());
        m.setPerms(req.getPerms());
        m.setIcon(req.getIcon());
        m.setSort(req.getSort() == null ? 0 : req.getSort());
        m.setVisible(req.getVisible() == null ? 1 : req.getVisible());
        m.setStatus(req.getStatus() == null ? 1 : req.getStatus());
    }

    private boolean hasAncestor(Long nodeId, Long ancestorId) {
        Long cur = nodeId;
        int guard = 0;
        while (cur != null && cur != 0 && guard++ < 20) {
            if (cur.equals(ancestorId)) {
                return true;
            }
            SysMenu m = menuMapper.selectById(cur);
            if (m == null) {
                return false;
            }
            cur = m.getParentId();
        }
        return false;
    }

    private SysMenu requireMenu(Long id) {
        SysMenu m = menuMapper.selectById(id);
        if (m == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "菜单不存在");
        }
        return m;
    }

    public static List<MenuVO> buildTree(List<SysMenu> all) {
        Map<Long, MenuVO> map = new LinkedHashMap<>();
        for (SysMenu m : all) {
            map.put(m.getId(), toVO(m));
        }
        List<MenuVO> roots = new ArrayList<>();
        for (MenuVO vo : map.values()) {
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

    private static void sort(List<MenuVO> list) {
        list.sort(Comparator.comparing((MenuVO m) -> m.getSort() == null ? 0 : m.getSort())
                .thenComparing(MenuVO::getId));
        for (MenuVO m : list) {
            if (!m.getChildren().isEmpty()) {
                sort(m.getChildren());
            }
        }
    }

    private static MenuVO toVO(SysMenu m) {
        MenuVO vo = new MenuVO();
        vo.setId(m.getId());
        vo.setParentId(m.getParentId());
        vo.setName(m.getMenuName());
        vo.setType(m.getMenuType());
        vo.setPath(m.getPath());
        vo.setComponent(m.getComponent());
        vo.setPerms(m.getPerms());
        vo.setIcon(m.getIcon());
        vo.setSort(m.getSort());
        vo.setVisible(m.getVisible());
        vo.setStatus(m.getStatus());
        return vo;
    }
}
