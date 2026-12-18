package com.lighterp.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 防重复提交注解：同一用户 + 同一方法 + 相同参数在 interval 毫秒内只允许提交一次。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RepeatSubmit {

    /** 防重间隔（毫秒），默认 3 秒 */
    long interval() default 3000;
}
