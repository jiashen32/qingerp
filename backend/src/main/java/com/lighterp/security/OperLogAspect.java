package com.lighterp.security;

import com.lighterp.common.JsonUtils;
import com.lighterp.common.SecurityUtils;
import com.lighterp.common.StrUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 操作日志切面：记录 @OperLog 标注方法的调用信息到 sys_oper_log。
 * 日志写入失败不影响主流程；密码字段脱敏；参数与结果截断 2000 字符。
 */
@Slf4j
@Aspect
@Component
@org.springframework.core.annotation.Order(0)
public class OperLogAspect {

    private static final int MAX_LEN = 2000;
    private static final String INSERT_SQL =
            "INSERT INTO sys_oper_log (title, business_type, method, request_method, oper_id, oper_name, oper_url, "
                    + "oper_ip, oper_param, json_result, status, error_msg, cost_time, oper_time) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    public OperLogAspect(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint pjp, OperLog operLog) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            try {
                save(pjp, operLog, result, error, System.currentTimeMillis() - start);
            } catch (Exception e) {
                log.warn("操作日志记录失败: {}", e.getMessage());
            }
        }
    }

    private void save(ProceedingJoinPoint pjp, OperLog operLog, Object result, Throwable error, long cost) {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        HttpServletRequest req = currentRequest();
        String operName = SecurityUtils.getUsername();
        Long operId = SecurityUtils.getUserId();
        String paramJson = serializeArgs(pjp.getArgs());
        String resultJson = "";
        if (result != null) {
            try {
                resultJson = StrUtils.truncate(StrUtils.maskPassword(JsonUtils.toJson(result)), MAX_LEN);
            } catch (Exception e) {
                resultJson = "<unserializable>";
            }
        }
        String errMsg = error == null ? null : StrUtils.truncate(error.getMessage(), MAX_LEN);
        jdbcTemplate.update(INSERT_SQL,
                StrUtils.truncate(operLog.title(), 100),
                operLog.businessType().name(),
                pjp.getTarget().getClass().getSimpleName() + "." + method.getName(),
                req == null ? null : req.getMethod(),
                operId,
                operName,
                req == null ? null : StrUtils.truncate(req.getRequestURI(), 255),
                req == null ? null : clientIp(req),
                StrUtils.truncate(StrUtils.maskPassword(paramJson), MAX_LEN),
                resultJson,
                error == null ? 0 : 1,
                errMsg,
                cost,
                Timestamp.valueOf(LocalDateTime.now()));
    }

    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return "";
        }
        List<Object> list = new ArrayList<>();
        for (Object a : args) {
            if (a instanceof MultipartFile f) {
                list.add("file:" + f.getOriginalFilename() + ":" + f.getSize());
            } else if (a instanceof jakarta.servlet.ServletRequest || a instanceof jakarta.servlet.ServletResponse) {
                continue;
            } else {
                list.add(a);
            }
        }
        try {
            return JsonUtils.toJson(list);
        } catch (Exception e) {
            return "<unserializable>";
        }
    }

    private HttpServletRequest currentRequest() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return sra.getRequest();
        }
        return null;
    }

    private String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (StrUtils.isNotBlank(xff)) {
            return StrUtils.truncate(xff.split(",")[0].trim(), 64);
        }
        return StrUtils.truncate(req.getRemoteAddr(), 64);
    }
}
