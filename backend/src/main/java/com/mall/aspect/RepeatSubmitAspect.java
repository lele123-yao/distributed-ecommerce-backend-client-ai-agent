package com.mall.aspect;

import cn.hutool.core.util.ArrayUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.json.JSONUtil;
import com.mall.common.constant.RedisKeys;
import com.mall.common.exception.BusinessException;
import com.mall.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.TimeUnit;

/**
 * 防重提交切面：
 * 用 Redisson 锁 + 用户 + 接口 + 参数 生成唯一 Key，在时间窗口内只允许一次请求通过，
 * 防止网络抖动/重复点击造成的重复下单、重复领券。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RepeatSubmitAspect {

    private final RedissonClient redissonClient;

    @Around("@annotation(repeatSubmit)")
    public Object around(ProceedingJoinPoint joinPoint, RepeatSubmit repeatSubmit) throws Throwable {
        Long userId = SecurityUtils.getUserId();
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String uri = "";
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            uri = request.getRequestURI();
        }
        Object[] args = joinPoint.getArgs();
        String argsJson = ArrayUtil.isEmpty(args) ? "" : JSONUtil.toJsonStr(args);
        String key = RedisKeys.REPEAT_SUBMIT + SecureUtil.md5(
                userId + ":" + uri + ":" + signature.getMethod().getName() + ":" + argsJson);

        RLock lock = redissonClient.getLock(key);
        boolean locked;
        try {
            locked = lock.tryLock(0, repeatSubmit.seconds(), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("请求被中断，请重试");
        }
        if (!locked) {
            throw new BusinessException(repeatSubmit.message());
        }
        try {
            Object result = joinPoint.proceed();
            // 成功时不主动释放锁：让锁在 TTL 到期后自动释放，
            // 从而在时间窗口内拦截“重复点击/重复提交”，而不是只拦截并发请求
            return result;
        } catch (Throwable e) {
            // 业务失败立即释放锁，方便用户修正参数后马上重试
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
            throw e;
        }
    }
}
