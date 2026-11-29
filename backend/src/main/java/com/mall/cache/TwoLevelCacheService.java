package com.mall.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mall.common.constant.RedisKeys;
import com.mall.config.properties.CacheProperties;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Caffeine + Redis 两级缓存
 * 读取顺序：本地 Caffeine -> Redis -> 数据库
 * 防护点：
 *  1. 缓存穿透：数据库查不到时缓存空值（短 TTL）
 *  2. 缓存击穿：回源时使用 Redisson 分布式锁，只允许一个线程查库
 *  3. Redis 故障：降级为直接查库，保证业务可用
 */
@Slf4j
@Component
public class TwoLevelCacheService {

    /** 空值占位，防止缓存穿透 */
    private static final String NULL_VALUE = "__NULL__";
    private static final long NULL_TTL_SECONDS = 60;

    private final Cache<String, Object> localCache;
    private final StringRedisTemplate redisTemplate;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final CacheProperties cacheProperties;

    public TwoLevelCacheService(StringRedisTemplate redisTemplate,
                                RedissonClient redissonClient,
                                ObjectMapper objectMapper,
                                CacheProperties cacheProperties) {
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.cacheProperties = cacheProperties;
        this.localCache = Caffeine.newBuilder()
                .maximumSize(cacheProperties.getMaxLocalSize())
                .expireAfterWrite(cacheProperties.getLocalTtlSeconds(), TimeUnit.SECONDS)
                .build();
    }

    public <T> T get(String key, TypeReference<T> type, Supplier<T> loader) {
        // 1. 本地缓存
        Object local = localCache.getIfPresent(key);
        if (local != null) {
            return unwrap(local);
        }

        // 2. Redis 缓存
        String json = null;
        try {
            json = redisTemplate.opsForValue().get(key);
            if (json != null) {
                if (NULL_VALUE.equals(json)) {
                    localCache.put(key, NULL_VALUE);
                    return null;
                }
                T value = objectMapper.readValue(json, type);
                localCache.put(key, value);
                return value;
            }
        } catch (Exception e) {
            // Redis 异常：降级直接查库
            log.warn("读取 Redis 缓存失败，降级查询数据库，key={}", key, e);
            return loader.get();
        }

        // 3. 回源：加分布式锁防止缓存击穿
        RLock lock = redissonClient.getLock(RedisKeys.CACHE_REBUILD_LOCK + key);
        boolean locked = false;
        try {
            locked = lock.tryLock(2, 10, TimeUnit.SECONDS);
            if (locked) {
                // 双重检查，避免等待锁期间其他线程已完成回源
                String again = redisTemplate.opsForValue().get(key);
                if (again != null) {
                    if (NULL_VALUE.equals(again)) {
                        localCache.put(key, NULL_VALUE);
                        return null;
                    }
                    T value = objectMapper.readValue(again, type);
                    localCache.put(key, value);
                    return value;
                }
                T value = loader.get();
                if (value == null) {
                    redisTemplate.opsForValue().set(key, NULL_VALUE, NULL_TTL_SECONDS, TimeUnit.SECONDS);
                    localCache.put(key, NULL_VALUE);
                    return null;
                }
                String valueJson = objectMapper.writeValueAsString(value);
                redisTemplate.opsForValue().set(key, valueJson,
                        cacheProperties.getRedisTtlSeconds(), TimeUnit.SECONDS);
                localCache.put(key, value);
                return value;
            }
        } catch (Exception e) {
            log.warn("缓存回源异常，直接查询数据库，key={}", key, e);
            return loader.get();
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
        // 未抢到锁且缓存仍为空：直接查库兜底，避免请求长时间阻塞
        return loader.get();
    }

    public void evict(String key) {
        localCache.invalidate(key);
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("清除 Redis 缓存失败，key={}", key, e);
        }
    }

    public void evictLocal(String key) {
        localCache.invalidate(key);
    }

    @SuppressWarnings("unchecked")
    private <T> T unwrap(Object value) {
        return NULL_VALUE.equals(value) ? null : (T) value;
    }
}
