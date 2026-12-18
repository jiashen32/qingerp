package com.lighterp.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.module.system.dto.RoleSaveRequest;
import com.lighterp.module.system.entity.SysMenu;
import com.lighterp.module.system.entity.SysRole;
import com.lighterp.module.system.entity.SysRoleMenu;
import com.lighterp.module.system.entity.SysUserRole;
import com.lighterp.module.system.mapper.SysMenuMapper;
import com.lighterp.module.system.mapper.SysRoleMapper;
import com.lighterp.module.system.mapper.SysRoleMenuMapper;
import com.lighterp.module.system.mapper.SysUserRoleMapper;
import com.lighterp.module.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 角色管理服务。
 */
@Service
@RequiredArgsConstructor
public class SystemRoleService {

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;

    public List<RoleVO> list() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .orderByAsc(SysRole::getSort).orderByAsc(SysRole::getId));
        List<RoleVO> out = new ArrayList<>();
        for (SysRole r : roles) {
            out.add(toVO(r, null));
        }
        return out;
    }

    public RoleVO detail(Long id) {
        SysRole r = requireRole(id);
        return toVO(r, menuMapper.selectMenuIdsByRoleId(id));
    }

    public Long create(RoleSaveRequest req) {
        String code = req.getRoleCode().trim().toUpperCase();
        Long exists = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, code));
        if (exists != null && exists > 0) {
            throw new BizException("角色编码已存在");
        }
        SysRole r = new SysRole();
        r.setRoleName(req.getRoleName().trim());
        r.setRoleCode(code);
        r.setSort(req.getSort() == null ? 0 : req.getSort());
        r.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        r.setRemark(req.getRemark());
        roleMapper.insert(r);
        if (req.getMenuIds() != null) {
            saveMenus(r.getId(), req.getMenuIds());
        }
        return r.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, RoleSaveRequest req) {
        SysRole old = requireRole(id);
        String code = req.getRoleCode().trim().toUpperCase();
        if (!code.equals(old.getRoleCode())) {
            Long exists = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, code).ne(SysRole::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException("角色编码已存在");
            }
        }
        SysRole r = new SysRole();
        r.setId(id);
        r.setRoleName(req.getRoleName().trim());
        r.setRoleCode(code);
        r.setSort(req.getSort() == null ? 0 : req.getSort());
        r.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        r.setRemark(req.getRemark());
        roleMapper.updateById(r);
        if (req.getMenuIds() != null) {
            saveMenus(id, req.getMenuIds());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole r = requireRole(id);
        if ("ADMIN".equals(r.getRoleCode())) {
            throw new BizException("内置超级管理员角色不可删除");
        }
        Long cnt = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, id));
        if (cnt != null && cnt > 0) {
            throw new BizException("该角色下存在用户，无法删除");
        }
        roleMapper.deleteById(id);
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
    }

    public List<Long> menuIds(Long roleId) {
        requireRole(roleId);
        return menuMapper.selectMenuIdsByRoleId(roleId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(Long roleId, List<Long> menuIds) {
        SysRole r = requireRole(roleId);
        if ("ADMIN".equals(r.getRoleCode())) {
            throw new BizException("内置超级管理员角色的权限不可修改");
        }
        saveMenus(roleId, menuIds == null ? List.of() : menuIds);
    }

    private void saveMenus(Long roleId, List<Long> menuIds) {
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        for (Long mid : new LinkedHashSet<>(menuIds)) {
            if (mid == null) {
                continue;
            }
            SysMenu m = menuMapper.selectById(mid);
            if (m == null) {
                throw new BizException("菜单不存在: " + mid);
            }
            roleMenuMapper.insert(new SysRoleMenu(roleId, mid));
        }
    }

    private SysRole requireRole(Long id) {
        SysRole r = roleMapper.selectById(id);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        return r;
    }

    private RoleVO toVO(SysRole r, List<Long> menuIds) {
        RoleVO vo = new RoleVO();
        vo.setId(r.getId());
        vo.setRoleName(r.getRoleName());
        vo.setRoleCode(r.getRoleCode());
        vo.setSort(r.getSort());
        vo.setStatus(r.getStatus());
        vo.setRemark(r.getRemark());
        vo.setCreateTime(r.getCreateTime());
        vo.setMenuIds(menuIds);
        return vo;
    }
}
