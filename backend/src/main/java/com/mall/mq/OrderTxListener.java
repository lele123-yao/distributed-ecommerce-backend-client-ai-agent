package com.mall.mq;

import com.mall.module.order.service.OrderCreateContext;
import com.mall.module.order.service.OrderLocalTxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.TransactionListener;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;

/**
 * 下单事务消息监听器
 * 半消息发送成功后执行本地事务（创建订单），成功则 COMMIT，失败则 ROLLBACK
 */
@Slf4j
@RequiredArgsConstructor
public class OrderTxListener implements TransactionListener {

    /** 本地事务异常信息，回传给调用方用于提示 */
    public static final ThreadLocal<String> LAST_ERROR = new ThreadLocal<>();

    private final OrderLocalTxService orderLocalTxService;

    @Override
    public LocalTransactionState executeLocalTransaction(Message msg, Object arg) {
        try {
            OrderCreateContext context = (OrderCreateContext) arg;
            orderLocalTxService.createOrder(context);
            log.info("[MQ事务消息] 本地事务执行成功，订单 {} 已落库，提交半消息",
                    context.getOrder().getOrderNo());
            return LocalTransactionState.COMMIT_MESSAGE;
        } catch (Exception e) {
            LAST_ERROR.set(e.getMessage());
            log.warn("[MQ事务消息] 本地事务执行失败，回滚半消息：{}", e.getMessage());
            return LocalTransactionState.ROLLBACK_MESSAGE;
        }
    }

    @Override
    public LocalTransactionState checkLocalTransaction(MessageExt msg) {
        // 事务回查：返回 UNKNOW 由 Broker 稍后再次回查，避免因瞬时异常误删消息
        return LocalTransactionState.UNKNOW;
    }
}
