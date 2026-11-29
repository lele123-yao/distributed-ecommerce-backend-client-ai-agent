package com.mall.mq;

import cn.hutool.json.JSONUtil;
import com.mall.common.exception.BusinessException;
import com.mall.config.properties.OrderProperties;
import com.mall.config.properties.RocketMqProperties;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.service.OrderCreateContext;
import com.mall.module.order.service.OrderLocalTxService;
import com.mall.module.product.entity.Product;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.TransactionMQProducer;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.common.message.Message;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 订单 RocketMQ 生产者
 * 1. 事务消息：下单时先发半消息，本地事务落库成功后提交，保证订单与下游通知最终一致
 * 2. 延迟消息：订单创建后投递延迟消息，到期未支付则自动关单
 * MQ 不可用时全部方法返回 false，由调用方自动降级
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderMqProducer {

    /** RocketMQ 18 个延迟级别对应的秒数 */
    private static final int[] DELAY_LEVEL_SECONDS = {1, 5, 10, 30, 60, 120, 180, 240, 300,
            360, 420, 480, 540, 600, 720, 900, 1080, 1260, 1440, 1620, 1800};

    private final RocketMqProperties mqProperties;
    private final OrderProperties orderProperties;
    private final OrderLocalTxService orderLocalTxService;

    private DefaultMQProducer producer;
    private TransactionMQProducer txProducer;
    private volatile boolean ready = false;

    @PostConstruct
    public void init() {
        if (!mqProperties.isEnabled()) {
            log.info("RocketMQ 未启用，订单超时关单降级为 Redis 过期监听");
            return;
        }
        try {
            producer = new DefaultMQProducer(mqProperties.getProducerGroup());
            producer.setNamesrvAddr(mqProperties.getNameServer());
            producer.setSendMsgTimeout(3000);
            producer.setRetryTimesWhenSendFailed(1);
            producer.start();

            txProducer = new TransactionMQProducer(mqProperties.getTxProducerGroup());
            txProducer.setNamesrvAddr(mqProperties.getNameServer());
            txProducer.setSendMsgTimeout(3000);
            txProducer.setExecutorService(new ThreadPoolExecutor(2, 4, 60, TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(200), r -> {
                        Thread t = new Thread(r, "order-tx-check");
                        t.setDaemon(true);
                        return t;
                    }));
            txProducer.setTransactionListener(new OrderTxListener(orderLocalTxService));
            txProducer.start();

            ready = true;
            log.info("RocketMQ 生产者启动成功，nameServer={}", mqProperties.getNameServer());
        } catch (Exception e) {
            ready = false;
            log.warn("RocketMQ 生产者启动失败，将降级为本地事务 + Redis 过期关单：{}", e.getMessage());
        }
    }

    public boolean isReady() {
        return ready;
    }

    /**
     * 事务消息下单
     *
     * @return true 表示事务消息链路已完整执行（本地事务已提交）
     */
    public boolean createOrderByTx(MallOrder order, Product product, BigDecimal total, Long couponId) {
        if (!ready) {
            return false;
        }
        try {
            // 用 Map 组装消息体，保证序列化字段名稳定（记录类的序列化行为依赖工具库版本）
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("orderNo", order.getOrderNo());
            payload.put("userId", order.getUserId());
            payload.put("productId", order.getProductId());
            payload.put("payAmount", order.getPayAmount());
            Message message = new Message(mqProperties.getTxTopic(), "CREATE",
                    order.getOrderNo(), JSONUtil.toJsonStr(payload).getBytes(StandardCharsets.UTF_8));
            message.putUserProperty("orderNo", order.getOrderNo());

            OrderTxListener.LAST_ERROR.remove();
            TransactionSendResult result = txProducer.sendMessageInTransaction(message,
                    new OrderCreateContext(order, product, total, couponId));
            if (result.getLocalTransactionState() == LocalTransactionState.COMMIT_MESSAGE) {
                return true;
            }
            String error = OrderTxListener.LAST_ERROR.get();
            if (error != null) {
                throw new BusinessException(error);
            }
            log.warn("事务消息未提交，orderNo={}，state={}", order.getOrderNo(),
                    result.getLocalTransactionState());
            return false;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("事务消息发送失败，降级为本地事务下单：{}", e.getMessage());
            return false;
        } finally {
            OrderTxListener.LAST_ERROR.remove();
        }
    }

    /**
     * 投递订单超时延迟消息
     *
     * @return true 表示延迟消息投递成功
     */
    public boolean sendTimeoutDelay(String orderNo) {
        if (!ready) {
            return false;
        }
        try {
            Message message = new Message(mqProperties.getTimeoutTopic(), "TIMEOUT",
                    orderNo, orderNo.getBytes(StandardCharsets.UTF_8));
            message.setDelayTimeLevel(resolveDelayLevel(orderProperties.getTimeoutMinutes()));
            producer.send(message);
            log.info("订单 {} 超时延迟消息投递成功，延迟级别 {}", orderNo,
                    resolveDelayLevel(orderProperties.getTimeoutMinutes()));
            return true;
        } catch (Exception e) {
            log.warn("订单 {} 超时延迟消息投递失败，降级为 Redis 过期监听：{}", orderNo, e.getMessage());
            return false;
        }
    }

    /**
     * 根据超时分钟数换算 RocketMQ 延迟级别（取不小于目标时间的最小级别）
     */
    private int resolveDelayLevel(long minutes) {
        long target = Math.max(1, minutes) * 60;
        for (int i = 0; i < DELAY_LEVEL_SECONDS.length; i++) {
            if (DELAY_LEVEL_SECONDS[i] >= target) {
                return i + 1;
            }
        }
        return DELAY_LEVEL_SECONDS.length;
    }

    @PreDestroy
    public void destroy() {
        if (producer != null) {
            producer.shutdown();
        }
        if (txProducer != null) {
            txProducer.shutdown();
        }
    }
}
