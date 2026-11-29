package com.mall.security;

import com.mall.common.constant.RedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Redis Token 存储
 * 1. 登录成功后写入 mall:auth:token:{jti}，TTL 与 JWT 过期时间一致；
 * 2. 每次请求校验 Redis 中是否存在，支持主动登出、管理员踢人；
 * 3. 登出时删除登录态并写入黑名单；
 * 4. Redis 异常由调用方（JWT 过滤器）捕获，采用 fail-closed 策略不再放行请求。
 */
@Component
@RequiredArgsConstructor
public class TokenStore {

    private final StringRedisTemplate stringRedisTemplate;

    public void save(String jti, Long userId) {
        stringRedisTemplate.opsForValue().set(RedisKeys.AUTH_TOKEN + jti, String.valueOf(userId));
    }

    public void save(String jti, Long userId, long ttlSeconds) {
        stringRedisTemplate.opsForValue().set(RedisKeys.AUTH_TOKEN + jti, String.valueOf(userId), ttlSeconds, TimeUnit.SECONDS);
    }

    public boolean isActive(String jti) {
        Boolean exists = stringRedisTemplate.hasKey(RedisKeys.AUTH_TOKEN + jti);
        return Boolean.TRUE.equals(exists);
    }

    public boolean isBlacklisted(String jti) {
        Boolean exists = stringRedisTemplate.hasKey(RedisKeys.AUTH_BLACKLIST + jti);
        return Boolean.TRUE.equals(exists);
    }

    public void remove(String jti) {
        stringRedisTemplate.delete(RedisKeys.AUTH_TOKEN + jti);
    }

    public void blacklist(String jti, long ttlSeconds) {
        if (ttlSeconds > 0) {
            stringRedisTemplate.opsForValue().set(RedisKeys.AUTH_BLACKLIST + jti, "1", ttlSeconds, TimeUnit.SECONDS);
        } else {
            stringRedisTemplate.opsForValue().set(RedisKeys.AUTH_BLACKLIST + jti, "1", 60, TimeUnit.SECONDS);
        }
    }
}
