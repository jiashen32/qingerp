package com.lighterp.module.miniapp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.RedisService;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.StrUtils;
import com.lighterp.module.basic.service.WarehouseService;
import com.lighterp.module.basic.vo.OptionVO;
import com.lighterp.module.miniapp.dto.MiniBindRequest;
import com.lighterp.module.miniapp.dto.MiniDevLoginRequest;
import com.lighterp.module.miniapp.dto.MiniLoginRequest;
import com.lighterp.module.miniapp.vo.MiniLoginVO;
import com.lighterp.module.miniapp.vo.MiniProfileVO;
import com.lighterp.module.system.entity.SysLoginLog;
import com.lighterp.module.system.entity.SysUser;
import com.lighterp.module.system.mapper.SysLoginLogMapper;
import com.lighterp.module.system.mapper.SysMenuMapper;
import com.lighterp.module.system.mapper.SysUserMapper;
import com.lighterp.module.system.mapper.SysUserRoleMapper;
import com.lighterp.module.system.service.AuthService;
import com.lighterp.security.LoginUser;
import com.lighterp.security.SecurityProperties;
import com.lighterp.security.TokenService;
import com.lighterp.security.WeChatProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 小程序认证服务：微信登录（未绑定返回 bindTicket）、账号绑定、开发模式登录、个人信息、解绑、登出。
 * 登录态复用 PC 端 TokenService（client = "mini"），角色权限随 JWT 由 UserAuthLoader 每次请求加载。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniAuthService {

    private final WeChatService weChatService;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final RedisService redis;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties securityProperties;
    private final WeChatProperties weChatProperties;
    private final WarehouseService warehouseService;
    private final AuthService authService;

    /**
     * 微信登录：code 换 openid；已绑定用户直接签发 token，未绑定返回 needBind + bindTicket（Redis 5 分钟）。
     *
     * @param req     登录请求（code + deviceId）
     * @param request HTTP 请求（记录登录日志 IP/UA）
     * @return 登录结果
     */
    public MiniLoginVO login(MiniLoginRequest req, HttpServletRequest request) {
        String ip = clientIp(request);
        rateLimit(ip);
        String openid = weChatService.code2Session(req.getCode().trim(), req.getDeviceId());
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getOpenid, openid).last("LIMIT 1"));
        if (user == null) {
            String ticket = UUID.randomUUID().toString().replace("-", "");
            redis.set(CacheKeys.bind(ticket), openid, weChatProperties.getBindTicketMinutes(), TimeUnit.MINUTES);
            MiniLoginVO vo = new MiniLoginVO();
            vo.setNeedBind(true);
            vo.setBindTicket(ticket);
            return vo;
        }
        requireEnabled(user, ip, request);
        writeLoginLog(user.getUsername(), ip, request, 0, "小程序登录成功");
        return issueToken(user);
    }

    /**
     * 首次登录绑定 ERP 账号：校验 bindTicket、账号密码（失败计数与 PC 登录共用 key 并锁定）、
     * openid 唯一性后写入 sys_user.openid 并签发 token；ticket 一次性使用。
     *
     * @param req     绑定请求
     * @param request HTTP 请求
     * @return 登录结果（含 token）
     */
    public MiniLoginVO bind(MiniBindRequest req, HttpServletRequest request) {
        String ip = clientIp(request);
        rateLimit(ip);
        String ticketKey = CacheKeys.bind(req.getBindTicket());
        String openid = redis.get(ticketKey);
        if (openid == null) {
            throw new BizException("绑定凭证已失效，请重新登录");
        }
        String username = req.getUsername().trim();
        checkLocked(username);
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username).last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordLoginFail(username);
            writeLoginLog(username, ip, request, 1, "用户名或密码错误");
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            writeLoginLog(username, ip, request, 1, "账号已停用");
            throw new BizException("账号已停用");
        }
        Long bound = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getOpenid, openid).ne(SysUser::getId, user.getId()));
        if (bound != null && bound > 0) {
            throw new BizException("该微信已绑定其他账号");
        }
        redis.deleteQuietly(CacheKeys.loginFail(username));
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, user.getId())
                .set(SysUser::getOpenid, openid)
                .set(SysUser::getLastLoginTime, LocalDateTime.now()));
        // 绑定凭证一次性：成功即删除
        redis.deleteQuietly(ticketKey);
        writeLoginLog(username, ip, request, 0, "小程序绑定并登录成功");
        user.setOpenid(openid);
        return issueToken(user);
    }

    /**
     * 开发模式账号密码登录（仅 lighterp.wechat.mock=true 可用）：无验证码，沿用失败计数锁定。
     *
     * @param req     账号密码
     * @param request HTTP 请求
     * @return 登录结果
     */
    public MiniLoginVO devLogin(MiniDevLoginRequest req, HttpServletRequest request) {
        if (!weChatProperties.isMock()) {
            throw new BizException(ErrorCode.FORBIDDEN, "开发模式登录已禁用");
        }
        String ip = clientIp(request);
        rateLimit(ip);
        String username = req.getUsername().trim();
        checkLocked(username);
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username).last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            recordLoginFail(username);
            writeLoginLog(username, ip, request, 1, "用户名或密码错误");
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            writeLoginLog(username, ip, request, 1, "账号已停用");
            throw new BizException("账号已停用");
        }
        redis.deleteQuietly(CacheKeys.loginFail(username));
        SysUser upd = new SysUser();
        upd.setId(user.getId());
        upd.setLastLoginTime(LocalDateTime.now());
        userMapper.updateById(upd);
        writeLoginLog(username, ip, request, 0, "小程序开发模式登录成功");
        return issueToken(user);
    }

    /** 退出登录：撤销当前 token（jti） */
    public void logout() {
        authService.logout();
    }

    /** 解绑微信：置空当前用户的 openid（需显式 UpdateWrapper，updateById 忽略 null 字段） */
    public void unbind() {
        Long uid = SecurityUtils.getUserId();
        if (uid == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, uid)
                .set(SysUser::getOpenid, null));
    }

    /**
     * 个人信息：用户、角色、权限、默认仓库（GET /api/mini/profile）。
     *
     * @return 个人信息
     */
    public MiniProfileVO profile() {
        LoginUser lu = SecurityUtils.getLoginUser();
        if (lu == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        SysUser user = userMapper.selectById(lu.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在");
        }
        MiniProfileVO vo = new MiniProfileVO();
        vo.setUser(toUserInfo(user));
        List<String> roles = userRoleMapper.selectRoleCodesByUserId(user.getId());
        vo.setRoles(roles);
        vo.setRoleCodes(roles);
        vo.setPerms(menuMapper.selectPermsByUserId(user.getId()));
        List<OptionVO> warehouses = warehouseService.options();
        Long defaultId = warehouseService.defaultWarehouseId();
        vo.setWarehouseDefaultId(defaultId);
        if (defaultId != null) {
            for (OptionVO o : warehouses) {
                if (defaultId.equals(o.getId())) {
                    vo.setWarehouseDefault(o);
                    break;
                }
            }
        }
        return vo;
    }

    // ---------------- 内部 ----------------

    private MiniLoginVO issueToken(SysUser user) {
        TokenService.TokenInfo info = tokenService.createToken(user.getId(), user.getUsername(), "mini");
        MiniLoginVO vo = new MiniLoginVO();
        vo.setToken(info.getToken());
        vo.setExpiresIn(info.getExpiresIn());
        vo.setNeedBind(false);
        vo.setUser(toUserInfo(user));
        vo.setRoles(userRoleMapper.selectRoleCodesByUserId(user.getId()));
        vo.setPerms(menuMapper.selectPermsByUserId(user.getId()));
        return vo;
    }

    private MiniProfileVO.UserInfo toUserInfo(SysUser user) {
        MiniProfileVO.UserInfo ui = new MiniProfileVO.UserInfo();
        ui.setId(user.getId());
        ui.setUsername(user.getUsername());
        ui.setNickname(user.getNickname());
        ui.setAvatar(user.getAvatar());
        ui.setPhone(user.getPhone());
        return ui;
    }

    private void requireEnabled(SysUser user, String ip, HttpServletRequest request) {
        if (user.getStatus() == null || user.getStatus() != 1) {
            writeLoginLog(user.getUsername(), ip, request, 1, "账号已停用");
            throw new BizException("账号已停用");
        }
    }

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

    private void writeLoginLog(String username, String ip, HttpServletRequest request, int status, String msg) {
        try {
            SysLoginLog row = new SysLoginLog();
            row.setUsername(username);
            row.setIp(ip);
            String ua = request == null ? null : request.getHeader("User-Agent");
            row.setUserAgent(StrUtils.truncate(ua, 500));
            row.setStatus(status);
            row.setMsg(msg);
            row.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(row);
        } catch (Exception e) {
            log.warn("小程序登录日志写入失败: {}", e.getMessage());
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
}
