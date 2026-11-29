package com.mall.ai.monitor;

import com.mall.ai.config.AiProperties;
import com.mall.common.constant.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Token 用量监控与配额管理
 * <p>
 * 1. 统计每个会员每日 token 消耗（prompt + completion），同时累计全局用量供监控大盘；
 * 2. 超过 dailyTokenQuota 拒绝服务，防止单个用户刷量推高成本；
 * 3. 达到 quotaWarnRatio 预警阈值时记录 warn 日志，便于成本观察。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiUsageMonitor {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final StringRedisTemplate redisTemplate;
    private final AiProperties aiProperties;

    /**
     * 记录一次对话的 token 消耗
     */
    public void recordUsage(Long memberId, int promptTokens, int completionTokens) {
        int total = promptTokens + completionTokens;
        if (total <= 0) {
            return;
        }
        String date = LocalDate.now().format(DATE_FMT);
        try {
            // 个人日用量（保留 2 天，便于对账）
            String memberKey = RedisKeys.AI_USAGE + memberId + ":" + date;
            redisTemplate.opsForValue().increment(memberKey, total);
            redisTemplate.expire(memberKey, Duration.ofDays(2));

            // 全局日用量 + 预警
            String globalKey = RedisKeys.AI_USAGE_GLOBAL + date;
            Long global = redisTemplate.opsForValue().increment(globalKey, total);
            redisTemplate.expire(globalKey, Duration.ofDays(2));
            long warnLine = (long) (aiProperties.getDailyTokenQuota() * aiProperties.getQuotaWarnRatio());
            if (global != null && global >= warnLine && (global - total) < warnLine) {
                log.warn("【AI 配额预警】全局今日 token 用量已达 {}，阈值 {}", global, warnLine);
            }
        } catch (Exception e) {
            log.warn("记录 token 用量失败：{}", e.getMessage());
        }
    }

    /**
     * 配额检查：返回是否允许继续对话及剩余额度
     */
    public QuotaResult checkQuota(Long memberId) {
        long used = getMemberUsage(memberId);
        long quota = aiProperties.getDailyTokenQuota();
        boolean allowed = used < quota;
        return new QuotaResult(allowed, Math.max(0, quota - used), used, quota);
    }

    public long getMemberUsage(Long memberId) {
        try {
            String v = redisTemplate.opsForValue().get(
                    RedisKeys.AI_USAGE + memberId + ":" + LocalDate.now().format(DATE_FMT));
            return v == null ? 0L : Long.parseLong(v);
        } catch (Exception e) {
            return 0L;
        }
    }

    public long getGlobalUsage() {
        try {
            String v = redisTemplate.opsForValue().get(
                    RedisKeys.AI_USAGE_GLOBAL + LocalDate.now().format(DATE_FMT));
            return v == null ? 0L : Long.parseLong(v);
        } catch (Exception e) {
            return 0L;
        }
    }

    /**
     * 配额检查结果
     */
    public record QuotaResult(boolean allowed, long remaining, long used, long quota) {
    }
}
