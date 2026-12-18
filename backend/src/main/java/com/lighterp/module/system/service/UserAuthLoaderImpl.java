package com.lighterp.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.module.system.entity.SysMenu;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysMenuMapper;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.module.system.mapper.SysUserRoleMapper;
import com.lighterp.security.LoginUser;
import com.lighterp.security.UserAuthLoader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 从数据库加载登录用户的角色与权限（JwtAuthenticationFilter 调用）。
 */
@Service
@RequiredArgsConstructor
public class UserAuthLoaderImpl implements UserAuthLoader {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;

    @Override
    public LoginUser loadLoginUser(Long userId, String client, String jti) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getId, userId).last("LIMIT 1"));
        if (user == null) {
            return null;
        }
        LoginUser lu = new LoginUser();
        lu.setUserId(user.getId());
        lu.setUsername(user.getUsername());
        lu.setNickname(user.getNickname());
        lu.setAvatar(user.getAvatar());
        lu.setStatus(user.getStatus());
        lu.setClient(client);
        lu.setJti(jti);
        List<String> roles = userRoleMapper.selectRoleCodesByUserId(userId);
        lu.setRoles(roles);
        List<String> perms = menuMapper.selectPermsByUserId(userId);
        lu.setPerms(new LinkedHashSet<>(perms));
        return lu;
    }

    /** 供内部使用：查询用户拥有的权限（用于 /auth/info） */
    public List<String> permsOfUser(Long userId) {
        return menuMapper.selectPermsByUserId(userId);
    }

    /** 查询菜单（树形用） */
    public List<SysMenu> menusOfUser(Long userId) {
        return menuMapper.selectMenusByUserId(userId);
    }
}
