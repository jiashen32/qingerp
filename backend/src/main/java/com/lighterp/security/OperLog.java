package com.lighterp.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解：标注在 Controller 方法上，由 OperLogAspect 记录到 sys_oper_log。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperLog {

    /** 日志标题，如「采购入库」 */
    String title();

    com.lighterp.common.enums.BusinessType businessType() default com.lighterp.common.enums.BusinessType.OTHER;
}
