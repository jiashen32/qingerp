package com.lighterp.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.BizException;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.StrUtils;
import com.lighterp.module.system.dto.UserQuery;
import com.lighterp.module.system.dto.UserSaveRequest;
import com.lighterp.module.system.entity.SysRole;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.entity.SysUserRole;
import com.lighterp.module.system.mapper.SysRoleMapper;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.module.system.mapper.SysUserRoleMapper;
import com.lighterp.module.system.vo.UserVO;
import com.lighterp.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 用户管理服务。
 */
@Service
@RequiredArgsConstructor
public class SystemUserService {

    public static final String DEFAULT_PASSWORD = "123456";
    private static final long ADMIN_USER_ID = 1L;

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public PageResult<UserVO> page(UserQuery q) {
        LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
        String kw = StrUtils.like(q.getKeyword());
        if (kw != null) {
            w.and(x -> x.apply("username LIKE {0}", kw).or().apply("nickname LIKE {0}", kw)
                    .or().apply("phone LIKE {0}", kw));
        }
        if (q.getStatus() != null) {
            w.eq(SysUser::getStatus, q.getStatus());
        }
        if (q.getRoleId() != null) {
            List<Long> ids = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getRoleId, q.getRoleId())).stream().map(SysUserRole::getUserId).toList();
            if (ids.isEmpty()) {
                return PageResult.empty(PageUtil.normalizePageNum(q.getPageNum()), PageUtil.normalizePageSize(q.getPageSize()));
            }
            w.in(SysUser::getId, ids);
        }
        w.orderByDesc(SysUser::getCreateTime).orderByDesc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        Map<Long, SysRole> roleMap = loadRoleMap();
        Map<Long, List<Long>> userRoleMap = loadUserRoleMap();
        List<UserVO> list = new ArrayList<>();
        for (SysUser u : page.getRecords()) {
            list.add(toVO(u, roleMap, userRoleMap.getOrDefault(u.getId(), List.of())));
        }
        return PageResult.of(list, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    public UserVO detail(Long id) {
        SysUser u = requireUser(id);
        Map<Long, SysRole> roleMap = loadRoleMap();
        return toVO(u, roleMap, userRoleMapper.selectRoleIdsByUserId(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(UserSaveRequest req) {
        String username = req.getUsername().trim();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException("用户名已存在");
        }
        if (StrUtils.isBlank(req.getPassword())) {
            throw new BizException("密码不能为空");
        }
        if (req.getPassword().length() < 6 || req.getPassword().length() > 20) {
            throw new BizException("密码长度须为 6-20 位");
        }
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setNickname(req.getNickname().trim());
        u.setPhone(req.getPhone());
        u.setEmail(req.getEmail());
        u.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        u.setRemark(req.getRemark());
        u.setDeleted(0);
        userMapper.insert(u);
        saveRoles(u.getId(), req.getRoleIds());
        return u.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, UserSaveRequest req) {
        SysUser old = requireUser(id);
        SysUser u = new SysUser();
        u.setId(id);
        u.setNickname(req.getNickname().trim());
        u.setPhone(req.getPhone());
        u.setEmail(req.getEmail());
        if (req.getStatus() != null) {
            if (id == ADMIN_USER_ID && req.getStatus() != 1) {
                throw new BizException("内置管理员不可停用");
            }
            u.setStatus(req.getStatus());
        }
        u.setRemark(req.getRemark());
        userMapper.updateById(u);
        if (req.getRoleIds() != null) {
            assignRoles(id, req.getRoleIds());
        }
        if (old.getStatus() != null && old.getStatus() == 1 && req.getStatus() != null && req.getStatus() == 0) {
            tokenService.revokeAllOfUser(id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == ADMIN_USER_ID) {
            throw new BizException("内置管理员不可删除");
        }
        Long cur = SecurityUtils.getUserId();
        if (Objects.equals(cur, id)) {
            throw new BizException("不能删除当前登录用户");
        }
        requireUser(id);
        userMapper.deleteById(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        tokenService.revokeAllOfUser(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id) {
        requireUser(id);
        SysUser u = new SysUser();
        u.setId(id);
        u.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        userMapper.updateById(u);
        tokenService.revokeAllOfUser(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException("状态只能为 0 或 1");
        }
        requireUser(id);
        if (id == ADMIN_USER_ID && status == 0) {
            throw new BizException("内置管理员不可停用");
        }
        Long cur = SecurityUtils.getUserId();
        if (Objects.equals(cur, id) && status == 0) {
            throw new BizException("不能停用当前登录用户");
        }
        SysUser u = new SysUser();
        u.setId(id);
        u.setStatus(status);
        userMapper.updateById(u);
        if (status == 0) {
            tokenService.revokeAllOfUser(id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, List<Long> roleIds) {
        if (id == ADMIN_USER_ID) {
            List<Long> old = userRoleMapper.selectRoleIdsByUserId(id);
            if (roleIds == null || !roleIds.contains(1L) || old.size() != roleIds.size()) {
                throw new BizException("内置管理员的角色不可修改");
            }
        }
        requireUser(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        if (roleIds != null) {
            for (Long rid : new java.util.LinkedHashSet<>(roleIds)) {
                if (rid == null) {
                    continue;
                }
                SysRole r = roleMapper.selectById(rid);
                if (r == null) {
                    throw new BizException("角色不存在: " + rid);
                }
                userRoleMapper.insert(new SysUserRole(id, rid));
            }
        }
    }

    // ---------------- 内部 ----------------

    private void saveRoles(Long uid, List<Long> roleIds) {
        if (roleIds == null) {
            return;
        }
        for (Long rid : new java.util.LinkedHashSet<>(roleIds)) {
            if (rid == null) {
                continue;
            }
            if (roleMapper.selectById(rid) == null) {
                throw new BizException("角色不存在: " + rid);
            }
            userRoleMapper.insert(new SysUserRole(uid, rid));
        }
    }

    private SysUser requireUser(Long id) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return u;
    }

    private Map<Long, SysRole> loadRoleMap() {
        Map<Long, SysRole> map = new HashMap<>();
        for (SysRole r : roleMapper.selectList(null)) {
            map.put(r.getId(), r);
        }
        return map;
    }

    private Map<Long, List<Long>> loadUserRoleMap() {
        Map<Long, List<Long>> map = new HashMap<>();
        for (SysUserRole ur : userRoleMapper.selectList(null)) {
            map.computeIfAbsent(ur.getUserId(), k -> new ArrayList<>()).add(ur.getRoleId());
        }
        return map;
    }

    private UserVO toVO(SysUser u, Map<Long, SysRole> roleMap, List<Long> roleIds) {
        UserVO vo = new UserVO();
        vo.setId(u.getId());
        vo.setUsername(u.getUsername());
        vo.setNickname(u.getNickname());
        vo.setAvatar(u.getAvatar());
        vo.setPhone(u.getPhone());
        vo.setEmail(u.getEmail());
        vo.setStatus(u.getStatus());
        vo.setRemark(u.getRemark());
        vo.setHasOpenid(StrUtils.isNotBlank(u.getOpenid()));
        vo.setLastLoginTime(u.getLastLoginTime());
        vo.setCreateTime(u.getCreateTime());
        List<Long> sorted = new ArrayList<>(roleIds);
        sorted.sort(Comparator.naturalOrder());
        vo.setRoleIds(sorted);
        List<String> codes = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Long rid : sorted) {
            SysRole r = roleMap.get(rid);
            if (r != null) {
                codes.add(r.getRoleCode());
                names.add(r.getRoleName());
            }
        }
        vo.setRoleCodes(codes);
        vo.setRoleNames(names);
        return vo;
    }
}
