package com.lighterp.module.system.service;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.RedisService;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.StrUtils;
import com.lighterp.module.system.dto.LoginRequest;
import com.lighterp.module.system.dto.PasswordUpdateRequest;
import com.lighterp.module.system.entity.SysLoginLog;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysLoginLogMapper;
import com.lighterp.module.system.mapper.SysMenuMapper;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.module.system.mapper.SysUserRoleMapper;
import com.lighterp.module.system.vo.AuthInfoVO;
import com.lighterp.module.system.vo.CaptchaVO;
import com.lighterp.module.system.vo.MenuVO;
import com.lighterp.module.system.vo.TokenVO;
import com.lighterp.security.LoginUser;
import com.lighterp.security.SecurityProperties;
import com.lighterp.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 认证服务：图形验证码、登录（限流/锁定/验证码）、登出、用户信息、修改密码。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final RedisService redis;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties securityProperties;

    /** 生成图形验证码：一次性、小写答案存 Redis */
    public CaptchaVO captcha() {
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 40, 4, 20);
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String code = captcha.getCode();
        if (code == null) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "验证码生成失败");
        }
        redis.set(CacheKeys.captcha(uuid), code.toLowerCase(), securityProperties.getCaptchaExpireSeconds(), TimeUnit.SECONDS);
        return new CaptchaVO(uuid, "data:image/png;base64," + captcha.getImageBase64Data());
    }

    public TokenVO login(LoginRequest req, HttpServletRequest request) {
        String ip = clientIp(request);
        rateLimit(ip);
        String username = req.getUsername().trim();
        checkLocked(username);
        verifyCaptcha(req.getCaptchaUuid(), req.getCaptchaCode());

        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username).last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordLoginFail(username);
            writeLoginLog(username, ip, request, 1, "用户名或密码错误");
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            writeLoginLog(username, ip, request, 1, "账号已停用");
            throw new BizException(ErrorCode.BAD_REQUEST, "账号已停用");
        }
        redis.deleteQuietly(CacheKeys.loginFail(username));
        SysUser upd = new SysUser();
        upd.setId(user.getId());
        upd.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(upd);
        TokenService.TokenInfo info = tokenService.createToken(user.getId(), user.getUsername(), "pc");
        writeLoginLog(username, ip, request, 0, "登录成功");
        return new TokenVO(info.getToken(), info.getExpiresIn());
    }

    public void logout() {
        LoginUser lu = SecurityUtils.getLoginUser();
        if (lu != null && lu.getJti() != null) {
            tokenService.revoke(lu.getJti());
        }
    }

    public AuthInfoVO info() {
        LoginUser lu = SecurityUtils.getLoginUser();
        if (lu == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        SysUser user = userMapper.selectById(lu.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在");
        }
        AuthInfoVO vo = new AuthInfoVO();
        AuthInfoVO.UserInfo ui = new AuthInfoVO.UserInfo();
        ui.setId(user.getId());
        ui.setUsername(user.getUsername());
        ui.setNickname(user.getNickname());
        ui.setAvatar(user.getAvatar());
        ui.setPhone(user.getPhone());
        ui.setEmail(user.getEmail());
        vo.setUser(ui);
        vo.setRoles(userRoleMapper.selectRoleCodesByUserId(user.getId()));
        List<String> perms = menuMapper.selectPermsByUserId(user.getId());
        vo.setPerms(perms);
        vo.setMenus(buildMenuTree(menuMapper.selectMenusByUserId(user.getId())));
        return vo;
    }

    public void updatePassword(PasswordUpdateRequest req) {
        LoginUser lu = SecurityUtils.getLoginUser();
        if (lu == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        SysUser user = userMapper.selectById(lu.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在");
        }
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new BizException("原密码错误");
        }
        if (req.getOldPassword().equals(req.getNewPassword())) {
            throw new BizException("新密码不能与原密码相同");
        }
        SysUser upd = new SysUser();
        upd.setId(user.getId());
        upd.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userMapper.updateById(upd);
        tokenService.revokeAllOfUser(user.getId());
    }

    // ---------------- 内部 ----------------

    private void rateLimit(String ip) {
        String key = CacheKeys.loginRate(ip);
        Long n = redis.increment(key);
        if (n != null && n == 1L) {
            redis.expire(key, 60, TimeUnit.SECONDS);
        }
        if (n != null && n > securityProperties.getLoginRateLimitPerMinute()) {
            throw new BizException(ErrorCode.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试");
        }
    }

    private void checkLocked(String username) {
        long limit = securityProperties.getLoginFailLimit();
        if (limit <= 0) {
            return;
        }
        String key = CacheKeys.loginFail(username);
        String v = redis.get(key);
        if (v != null) {
            try {
                if (Long.parseLong(v) >= limit) {
                    throw new BizException(ErrorCode.LOCKED,
                            "密码错误次数过多，请 " + securityProperties.getLoginFailMinutes() + " 分钟后再试");
                }
            } catch (NumberFormatException ignored) {
                redis.deleteQuietly(key);
            }
        }
    }

    private void recordLoginFail(String username) {
        long limit = securityProperties.getLoginFailLimit();
        if (limit <= 0) {
            return;
        }
        String key = CacheKeys.loginFail(username);
        Long n = redis.increment(key);
        if (n != null && n == 1L) {
            redis.expire(key, securityProperties.getLoginFailMinutes(), TimeUnit.MINUTES);
        }
    }

    private void verifyCaptcha(String uuid, String code) {
        String key = CacheKeys.captcha(uuid);
        String answer = redis.get(key);
        // 一次性：无论对错都删除
        redis.deleteQuietly(key);
        if (answer == null || code == null || !answer.equalsIgnoreCase(code.trim())) {
            throw new BizException("验证码错误");
        }
    }

    private void writeLoginLog(String username, String ip, HttpServletRequest request, int status, String msg) {
        try {
            SysLoginLog logRow = new SysLoginLog();
            logRow.setUsername(username);
            logRow.setIp(ip);
            String ua = request == null ? null : request.getHeader("User-Agent");
            logRow.setUserAgent(StrUtils.truncate(ua, 500));
            logRow.setStatus(status);
            logRow.setMsg(msg);
            logRow.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(logRow);
        } catch (Exception e) {
            log.warn("登录日志写入失败: {}", e.getMessage());
        }
    }

    private String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (StrUtils.isNotBlank(xff)) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /** 把 M/C 菜单列表组装成树，按 sort 排序 */
    public static List<MenuVO> buildMenuTree(List<com.lighterp.module.system.entity.SysMenu> rows) {
        Map<Long, MenuVO> map = new LinkedHashMap<>();
        for (var m : rows) {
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
            map.put(m.getId(), vo);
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
        sortRecursive(roots);
        return roots;
    }

    private static void sortRecursive(List<MenuVO> list) {
        list.sort(Comparator.comparing((MenuVO m) -> m.getSort() == null ? 0 : m.getSort())
                .thenComparing(MenuVO::getId));
        for (MenuVO m : list) {
            if (!m.getChildren().isEmpty()) {
                sortRecursive(m.getChildren());
            }
        }
    }
}
