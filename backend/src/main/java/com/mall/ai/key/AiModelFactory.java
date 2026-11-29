package com.mall.ai.key;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingModel;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingOptions;
import com.mall.ai.config.AiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按用户 API Key 动态构建模型客户端
 * <p>
 * BYOK 核心：不再使用平台注入的 ChatModel / EmbeddingModel，而是用当前登录用户
 * 自己的 DashScope Key 创建客户端，费用完全由用户自己的账户承担。
 * <p>
 * 缓存：同一 Key 复用同一个客户端实例，避免每次对话都重建连接池；
 * Key 只以 SHA-256 摘要作为缓存键，不在内存 map 的 key 中保存明文。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiModelFactory {

    /** 缓存上限，防止恶意刷 Key 撑爆内存 */
    private static final int MAX_CACHE_SIZE = 200;

    private final AiProperties aiProperties;

    private final ConcurrentHashMap<String, ChatModel> chatCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, EmbeddingModel> embeddingCache = new ConcurrentHashMap<>();

    public ChatModel chatModel(String apiKey) {
        String cacheKey = cacheKey(apiKey);
        ChatModel cached = chatCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        DashScopeApi api = buildApi(apiKey);
        ChatModel model = DashScopeChatModel.builder()
                .dashScopeApi(api)
                .defaultOptions(DashScopeChatOptions.builder()
                        .withModel(aiProperties.getChatModel())
                        .withTemperature(0.3)
                        .build())
                .build();
        evictIfNeeded(chatCache);
        chatCache.put(cacheKey, model);
        return model;
    }

    public EmbeddingModel embeddingModel(String apiKey) {
        String cacheKey = cacheKey(apiKey);
        EmbeddingModel cached = embeddingCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        DashScopeApi api = buildApi(apiKey);
        EmbeddingModel model = new DashScopeEmbeddingModel(api, MetadataMode.EMBED,
                DashScopeEmbeddingOptions.builder()
                        .withModel(aiProperties.getEmbeddingModel())
                        .withDimensions(aiProperties.getEmbeddingDimensions())
                        .build());
        evictIfNeeded(embeddingCache);
        embeddingCache.put(cacheKey, model);
        return model;
    }

    /** 构建 DashScope 客户端；配置了业务空间专属域名时优先使用 */
    private DashScopeApi buildApi(String apiKey) {
        DashScopeApi.Builder builder = DashScopeApi.builder().apiKey(apiKey);
        String baseUrl = aiProperties.getDashscopeBaseUrl();
        if (baseUrl != null && !baseUrl.isBlank()) {
            builder.baseUrl(baseUrl.trim());
        }
        return builder.build();
    }

    private void evictIfNeeded(ConcurrentHashMap<String, ?> cache) {
        if (cache.size() >= MAX_CACHE_SIZE) {
            cache.clear();
            log.info("模型客户端缓存已达上限 {}，已清空", MAX_CACHE_SIZE);
        }
    }

    private String cacheKey(String apiKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(apiKey.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(apiKey.hashCode());
        }
    }
}
