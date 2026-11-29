package com.mall.ai.degrade;

import com.mall.ai.config.AiProperties;
import com.mall.ai.intent.Intent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 降级容错服务
 * <p>
 * 职责：
 * 1. 轻量级熔断器：LLM 连续失败达到阈值后，在窗口期内直接短路返回兜底话术，
 *    避免雪崩式无效调用推高延迟与成本；恢复后自动关闭熔断。
 * 2. 按意图返回差异化兜底话术，比单一提示更友好。
 * <p>
 * 向量检索 / BM25 的降级在 HybridRetrievalService 内部完成；
 * 本服务聚焦 LLM 调用层的失败兜底。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiDegradeService {

    /**
     * 连续失败阈值，达到则打开熔断。
     * <p>
     * 故意高于 Sentinel 的 minRequestAmount(5)：突发故障由 Sentinel 按 10s 窗口异常比例先熔断；
     * 本计数器只兜底「低频长尾失败」（失败间隔超过 Sentinel 统计窗口，比例规则统计不到）。
     */
    private static final int FAIL_THRESHOLD = 10;
    /** 熔断打开时长（毫秒），过后放一个探测请求 */
    private static final long OPEN_MS = 30_000L;

    private final AiProperties aiProperties;

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private volatile long circuitOpenUntil = 0L;

    /** 熔断是否打开：打开则跳过 LLM 调用直接兜底 */
    public boolean isCircuitOpen() {
        return System.currentTimeMillis() < circuitOpenUntil;
    }

    /** LLM 调用成功：清零失败计数 */
    public void recordSuccess() {
        consecutiveFailures.set(0);
    }

    /** LLM 调用失败：累加计数，达到阈值打开熔断 */
    public void recordFailure() {
        int n = consecutiveFailures.incrementAndGet();
        if (n >= FAIL_THRESHOLD) {
            circuitOpenUntil = System.currentTimeMillis() + OPEN_MS;
            log.error("【AI 熔断】LLM 连续失败 {} 次，打开熔断 {}ms", n, OPEN_MS);
        }
    }

    /**
     * 按意图返回兜底话术
     */
    public String fallbackAnswer(Intent intent) {
        if (intent == null) {
            return aiProperties.getFallbackMsg();
        }
        return switch (intent) {
            case ORDER_INQUIRY -> "订单查询服务暂时繁忙，请稍后在「我的订单」页面查看，或稍后再问我~";
            case AFTER_SALE -> "售后规则查询暂时繁忙，您可以先查看商品详情页的售后说明，或稍后再试~";
            case STOCK_QUERY, PRICE_QUERY -> "商品信息查询暂时繁忙，请稍后再试，或直接浏览商品列表~";
            case PRODUCT_RECOMMEND, GENERAL -> aiProperties.getFallbackMsg();
            case CHITCHAT -> "我在的，有什么可以帮您？";
        };
    }
}
