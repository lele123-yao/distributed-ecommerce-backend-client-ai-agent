package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RocketMQ 相关配置
 * enabled=false 时整个 MQ 能力自动关闭，订单超时降级为 Redis 过期监听
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.rocketmq")
public class RocketMqProperties {

    /** 是否启用 RocketMQ */
    private boolean enabled = false;

    /** NameServer 地址，多个用分号分隔 */
    private String nameServer = "127.0.0.1:9876";

    /** 普通消息生产者组（延迟消息使用） */
    private String producerGroup = "mall-admin-producer";

    /** 事务消息生产者组 */
    private String txProducerGroup = "mall-admin-tx-producer";

    /** 下单事务消息 Topic */
    private String txTopic = "mall-order-tx-topic";

    /** 订单超时延迟消息 Topic */
    private String timeoutTopic = "mall-order-timeout-topic";

    /** 事务消息消费者组（下游通知） */
    private String txConsumerGroup = "mall-order-tx-consumer";

    /** 延迟消息消费者组（超时关单） */
    private String timeoutConsumerGroup = "mall-order-timeout-consumer";
}
