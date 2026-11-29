package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 订单相关配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.order")
public class OrderProperties {

    /** 未支付订单自动关闭时间（分钟） */
    private long timeoutMinutes = 15;

    /**
     * 超时关单策略：
     * rocketmq - 优先使用 RocketMQ 延迟消息（MQ 不可用时自动降级 Redis）
     * redis    - 使用 Redis 过期事件监听
     */
    private String timeoutStrategy = "rocketmq";
}
