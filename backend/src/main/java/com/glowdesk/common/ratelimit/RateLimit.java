package com.glowdesk.common.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
    /** 自定义限流 Key 前缀，默认使用方法签名 */
    String key() default "";

    /** 时间窗口内允许的最大请求数 */
    int limit() default 30;

    /** 时间窗口（秒） */
    int windowSeconds() default 60;

    /** 是否按登录用户维度限流（未登录时按 IP） */
    boolean byUser() default true;
}
