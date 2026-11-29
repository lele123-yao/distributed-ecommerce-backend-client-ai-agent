package com.mall.mq;

import com.mall.config.properties.RocketMqProperties;
import com.mall.module.order.service.OrderService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * 订单 RocketMQ 消费者
 * 1. 事务消息消费者：订单创建成功后做下游幂等通知（模拟积分/消息推送）
 * 2. 延迟消息消费者：延迟时间到期后关闭未支付订单
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderMqConsumer {

    private final RocketMqProperties mqProperties;
    private final OrderService orderService;
    private final StringRedisTemplate redisTemplate;

    private DefaultMQPushConsumer txConsumer;
    private DefaultMQPushConsumer timeoutConsumer;

    @PostConstruct
    public void start() {
        if (!mqProperties.isEnabled()) {
            return;
        }
        try {
            txConsumer = new DefaultMQPushConsumer(mqProperties.getTxConsumerGroup());
            txConsumer.setNamesrvAddr(mqProperties.getNameServer());
            txConsumer.subscribe(mqProperties.getTxTopic(), "*");
            txConsumer.registerMessageListener((MessageListenerConcurrently) (messages, context) -> {
                for (MessageExt message : messages) {
                    handleOrderCreated(message);
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            });
            txConsumer.start();
            log.info("[MQ] 事务消息消费者启动成功，topic={}", mqProperties.getTxTopic());

            timeoutConsumer = new DefaultMQPushConsumer(mqProperties.getTimeoutConsumerGroup());
            timeoutConsumer.setNamesrvAddr(mqProperties.getNameServer());
            timeoutConsumer.subscribe(mqProperties.getTimeoutTopic(), "*");
            timeoutConsumer.registerMessageListener((MessageListenerConcurrently) (messages, context) -> {
                for (MessageExt message : messages) {
                    handleTimeout(message);
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            });
            timeoutConsumer.start();
            log.info("[MQ] 延迟消息消费者启动成功，topic={}", mqProperties.getTimeoutTopic());
        } catch (Exception e) {
            log.warn("[MQ] 消费者启动失败（订单超时将由 Redis 监听兜底）：{}", e.getMessage());
        }
    }

    /**
     * 事务消息下游处理：只处理一次，Redis 做幂等去重
     */
    private void handleOrderCreated(MessageExt message) {
        // 消息 Key 就是订单号；Body 为 JSON 明细，Key 缺失时再从 Body 解析
        String orderNo = message.getKeys();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        if (!org.springframework.util.StringUtils.hasText(orderNo) && body.startsWith("{")) {
            orderNo = cn.hutool.json.JSONUtil.parseObj(body).getStr("orderNo");
        }
        log.info("[MQ事务消息] 收到下单消息，orderNo={}，body={}", orderNo, body);
        try {
            Boolean first = redisTemplate.opsForValue()
                    .setIfAbsent("mall:mq:order:created:" + orderNo, "1", 1, TimeUnit.DAYS);
            if (Boolean.FALSE.equals(first)) {
                return;
            }
        } catch (Exception e) {
            log.warn("[MQ] 幂等标记写入失败，继续处理，orderNo={}", orderNo);
        }
        log.info("[MQ事务消息] 订单 {} 下游通知处理完成（积分/推送等，演示环境记录日志）", orderNo);
    }

    /**
     * 延迟消息到期：关闭超时未支付订单
     */
    private void handleTimeout(MessageExt message) {
        String orderNo = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            orderService.handleTimeout(orderNo);
            log.info("[MQ延迟消息] 已处理订单 {} 的超时关单逻辑", orderNo);
        } catch (Exception e) {
            log.error("[MQ延迟消息] 处理订单 {} 超时关单失败", orderNo, e);
        }
    }

    @PreDestroy
    public void destroy() {
        if (txConsumer != null) {
            txConsumer.shutdown();
        }
        if (timeoutConsumer != null) {
            timeoutConsumer.shutdown();
        }
    }
}
