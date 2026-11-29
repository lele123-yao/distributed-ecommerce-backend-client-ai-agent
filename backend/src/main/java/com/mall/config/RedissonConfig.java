package com.mall.config;

import com.mall.config.properties.RedisModeProperties;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.redisson.config.Config;
import org.redisson.config.SentinelServersConfig;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Redisson 配置：支持单机与哨兵模式，用于分布式锁、缓存重建互斥等场景
 */
@Configuration
public class RedissonConfig {

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(RedisProperties redisProperties, RedisModeProperties modeProperties) {
        Config config = new Config();
        config.setCodec(new JsonJacksonCodec());

        if ("sentinel".equalsIgnoreCase(modeProperties.getMode())) {
            SentinelServersConfig sentinel = config.useSentinelServers()
                    .setMasterName(modeProperties.getSentinel().getMaster())
                    .setDatabase(redisProperties.getDatabase());
            modeProperties.getSentinel().getNodes().forEach(node -> sentinel.addSentinelAddress("redis://" + node));
            if (StringUtils.hasText(redisProperties.getPassword())) {
                sentinel.setPassword(redisProperties.getPassword());
            }
            sentinel.setConnectTimeout(3000).setTimeout(3000).setMasterConnectionPoolSize(8).setSlaveConnectionPoolSize(8);
        } else {
            SingleServerConfig single = config.useSingleServer()
                    .setAddress("redis://" + redisProperties.getHost() + ":" + redisProperties.getPort())
                    .setDatabase(redisProperties.getDatabase())
                    .setConnectionMinimumIdleSize(2)
                    .setConnectionPoolSize(16)
                    .setTimeout(3000);
            if (StringUtils.hasText(redisProperties.getPassword())) {
                single.setPassword(redisProperties.getPassword());
            }
        }
        return Redisson.create(config);
    }
}
