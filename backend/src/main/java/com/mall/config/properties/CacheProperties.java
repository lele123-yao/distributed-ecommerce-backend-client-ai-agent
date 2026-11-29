package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 两级缓存配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.cache")
public class CacheProperties {

    /** Caffeine 本地缓存过期时间（秒） */
    private long localTtlSeconds = 300;

    /** Redis 缓存过期时间（秒） */
    private long redisTtlSeconds = 1800;

    /** 本地缓存最大条目数 */
    private long maxLocalSize = 2000;
}
