package com.lighterp.security;

import com.lighterp.common.BizException;
import com.lighterp.common.CacheKeys;
import com.lighterp.common.ErrorCode;
import com.lighterp.common.JsonUtils;
import com.lighterp.common.RedisService;
import com.lighterp.common.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * 防重复提交切面：@RepeatSubmit + Redis SETNX。
 */
@Slf4j
@Aspect
@Component
@Order(1)
@RequiredArgsConstructor
public class RepeatSubmitAspect {

    private final RedisService redis;

    @Around("@annotation(repeatSubmit)")
    public Object around(ProceedingJoinPoint pjp, RepeatSubmit repeatSubmit) throws Throwable {
        Long uid = SecurityUtils.getUserId();
        String user = uid == null ? "anonymous" : String.valueOf(uid);
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        String methodKey = pjp.getTarget().getClass().getSimpleName() + "." + method.getName();
        String md5 = md5Args(pjp.getArgs());
        String key = CacheKeys.repeat(user, methodKey, md5);
        boolean ok;
        try {
            ok = redis.setIfAbsent(key, "1", repeatSubmit.interval());
        } catch (RuntimeException e) {
            // Redis 不可用时放行（登录态校验已依赖 Redis，此处置降级不阻塞业务）
            log.warn("防重复提交 Redis 异常，放行: {}", e.getMessage());
            return pjp.proceed();
        }
        if (!ok) {
            throw new BizException(ErrorCode.CONFLICT, "请勿重复提交");
        }
        return pjp.proceed();
    }

    private String md5Args(Object[] args) {
        try {
            List<Object> list = new ArrayList<>();
            if (args != null) {
                for (Object a : args) {
                    if (a instanceof MultipartFile f) {
                        // 上传文件按「原始文件名 + 大小」参与摘要，避免不同文件互相判重
                        list.add("multipart:" + f.getOriginalFilename() + ":" + f.getSize());
                    } else if (a instanceof jakarta.servlet.ServletRequest || a instanceof jakarta.servlet.ServletResponse) {
                        list.add("servlet");
                    } else {
                        list.add(a);
                    }
                }
            }
            String json = JsonUtils.toJson(list);
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(json == null ? new byte[0] : json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) {
            return "na";
        }
    }
}
