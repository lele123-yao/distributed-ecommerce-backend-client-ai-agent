package com.mall.module.order.listener;

import com.mall.common.constant.RedisKeys;
import com.mall.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

/**
 * Redis 过期事件监听器：实现超时未支付订单自动关闭（不引入 MQ）
 * 监听频道 __keyevent@0__:expired，消息内容即过期的 Key
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutListener implements MessageListener {

    private final OrderService orderService;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = new String(message.getBody());
        if (expiredKey == null || !expiredKey.startsWith(RedisKeys.ORDER_TIMEOUT)) {
            return;
        }
        String orderNo = expiredKey.substring(RedisKeys.ORDER_TIMEOUT.length());
        try {
            orderService.handleTimeout(orderNo);
        } catch (Exception e) {
            // 监听线程内必须吞掉异常，避免影响后续事件消费
            log.error("处理订单超时关单失败，orderNo={}", orderNo, e);
        }
    }
}
