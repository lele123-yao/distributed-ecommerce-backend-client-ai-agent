package com.mall.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 防重复提交注解：基于 Redisson 分布式锁实现
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RepeatSubmit {

    /** 锁持有时间（秒），即在该时间内同一请求只允许提交一次 */
    int seconds() default 3;

    /** 提示信息 */
    String message() default "操作过于频繁，请勿重复提交";
}
