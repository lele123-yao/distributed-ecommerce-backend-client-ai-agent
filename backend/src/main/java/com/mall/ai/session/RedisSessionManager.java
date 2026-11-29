package com.mall.ai.session;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.ai.config.AiProperties;
import com.mall.common.constant.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Redis 会话上下文管理
 * <p>
 * 存储三类状态：
 * 1. 对话历史：多轮对话记忆，控制轮数避免 token 膨胀，TTL 过期自动清理；
 * 2. 用户画像：预算 / 品类偏好，跨会话复用，支撑个性化推荐；
 * 3. 浏览记录：用户近期浏览的商品 ID，推荐时加权。
 * <p>
 * 全部走 StringRedisTemplate，序列化用 Jackson，故障时 try-catch 降级（不阻断对话）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisSessionManager {

    private final StringRedisTemplate redisTemplate;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    // ==================== 会话 ID ====================

    /** 生成新会话 ID（memberId-seq），前端未传时使用 */
    public String newSessionId(Long memberId) {
        try {
            Long seq = redisTemplate.opsForValue().increment(RedisKeys.AI_SESSION_SEQ + memberId);
            return "s" + memberId + "-" + (seq == null ? System.currentTimeMillis() : seq);
        } catch (Exception e) {
            return "s" + memberId + "-" + System.currentTimeMillis();
        }
    }

    // ==================== 对话历史 ====================

    /**
     * 读取会话历史（最近 N 轮），Redis 故障返回空列表
     */
    public List<ChatMsg> getHistory(Long memberId, String sessionId) {
        try {
            String key = historyKey(memberId, sessionId);
            List<String> raw = redisTemplate.opsForList().range(key, 0, -1);
            if (raw == null || raw.isEmpty()) {
                return new ArrayList<>();
            }
            List<ChatMsg> list = new ArrayList<>(raw.size());
            for (String r : raw) {
                list.add(objectMapper.readValue(r, ChatMsg.class));
            }
            return list;
        } catch (Exception e) {
            log.warn("读取会话历史失败：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 追加一条消息到历史，并截断到最近 historyMaxRounds 轮（一轮=user+assistant），刷新 TTL
     */
    public void appendMessage(Long memberId, String sessionId, ChatMsg msg) {
        try {
            String key = historyKey(memberId, sessionId);
            redisTemplate.opsForList().rightPush(key, objectMapper.writeValueAsString(msg));
            // 保留最近 2*maxRounds 条（每轮 2 条），超出删最早的
            int keep = aiProperties.getHistoryMaxRounds() * 2;
            redisTemplate.opsForList().trim(key, -keep, -1);
            redisTemplate.expire(key, Duration.ofMinutes(aiProperties.getSessionTtlMinutes()));
        } catch (Exception e) {
            log.warn("写入会话历史失败：{}", e.getMessage());
        }
    }

    public void clearSession(Long memberId, String sessionId) {
        try {
            redisTemplate.delete(historyKey(memberId, sessionId));
        } catch (Exception e) {
            log.warn("清理会话失败：{}", e.getMessage());
        }
    }

    // ==================== 用户画像 ====================

    public UserProfile getProfile(Long memberId) {
        try {
            String json = redisTemplate.opsForValue().get(RedisKeys.AI_PROFILE + memberId);
            if (json == null) {
                return new UserProfile();
            }
            return objectMapper.readValue(json, UserProfile.class);
        } catch (Exception e) {
            return new UserProfile();
        }
    }

    public void saveProfile(Long memberId, UserProfile profile) {
        try {
            // 画像保留 7 天，跨会话复用
            redisTemplate.opsForValue().set(RedisKeys.AI_PROFILE + memberId,
                    objectMapper.writeValueAsString(profile), Duration.ofDays(7));
        } catch (Exception e) {
            log.warn("保存用户画像失败：{}", e.getMessage());
        }
    }

    // ==================== 浏览记录 ====================

    /** 记录用户浏览的商品 ID，保留最近 20 条 */
    public void recordBrowse(Long memberId, Long productId) {
        try {
            String key = RedisKeys.AI_BROWSE + memberId;
            redisTemplate.opsForList().remove(key, 0, String.valueOf(productId));
            redisTemplate.opsForList().leftPush(key, String.valueOf(productId));
            redisTemplate.opsForList().trim(key, 0, 19);
            redisTemplate.expire(key, Duration.ofDays(30));
        } catch (Exception e) {
            log.warn("记录浏览失败：{}", e.getMessage());
        }
    }

    public List<Long> getBrowseHistory(Long memberId) {
        try {
            List<String> raw = redisTemplate.opsForList().range(RedisKeys.AI_BROWSE + memberId, 0, -1);
            if (raw == null) {
                return Collections.emptyList();
            }
            List<Long> ids = new ArrayList<>(raw.size());
            for (String r : raw) {
                ids.add(Long.valueOf(r));
            }
            return ids;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String historyKey(Long memberId, String sessionId) {
        return RedisKeys.AI_SESSION + memberId + ":" + sessionId;
    }

    /** 仅测试用：读取原始 JSON 列表（保留以备扩展） */
    @SuppressWarnings("unused")
    private List<ChatMsg> readList(String json) throws Exception {
        return objectMapper.readValue(json, new TypeReference<>() {});
    }
}
