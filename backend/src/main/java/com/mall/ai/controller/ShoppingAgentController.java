package com.mall.ai.controller;

import com.mall.ai.config.AiProperties;
import com.mall.ai.dto.ChatRequest;
import com.mall.ai.dto.KnowledgeIngestRequest;
import com.mall.ai.key.UserApiKeyService;
import com.mall.ai.monitor.AiUsageMonitor;
import com.mall.ai.rag.KnowledgeIngestService;
import com.mall.ai.rag.KnowledgeType;
import com.mall.ai.service.ShoppingAgentService;
import com.mall.ai.session.RedisSessionManager;
import com.mall.ai.session.UserProfile;
import com.mall.common.Result;
import com.mall.common.exception.BusinessException;
import com.mall.module.product.entity.Product;
import com.mall.module.product.service.ProductService;
import com.mall.security.JwtTokenProvider;
import com.mall.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 智能导购 AI Agent 接口
 * <p>
 * 鉴权：全部接口不加 @NoLogin，复用商城 JwtAuthFilter（SpringSecurity + JWT + Redis）。
 * 权限：/chat 与 /usage/me 面向 C 端会员；/knowledge/** 与 /usage/global 仅 admin 可用。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class ShoppingAgentController {

    private final ShoppingAgentService agentService;
    private final KnowledgeIngestService ingestService;
    private final AiUsageMonitor usageMonitor;
    private final RedisSessionManager sessionManager;
    private final ProductService productService;
    private final AiProperties aiProperties;
    private final UserApiKeyService apiKeyService;

    // ==================== C 端：API Key（BYOK，不落库） ====================

    /**
     * 校验用户 Key 是否可用（仅试调一次 Embedding，不保存任何内容）
     * 前端校验通过后由浏览器本地保存，之后每次请求通过 X-Api-Key 头携带
     */
    @PostMapping("/apikey/verify")
    public Result<Map<String, Object>> verifyApiKey(@RequestBody Map<String, String> body) {
        String apiKey = body == null ? null : body.get("apiKey");
        apiKeyService.verify(apiKey);
        return Result.ok(Map.of("masked", apiKeyService.mask(apiKey)));
    }

    // ==================== C 端：对话 ====================

    /**
     * 流式对话（SSE）：前端用 fetch + ReadableStream 接收，支持自定义 Authorization 头
     * 用户 Key 通过 X-Api-Key 请求头携带，服务端不持久化
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@Valid @RequestBody ChatRequest request,
                                 @RequestHeader(value = UserApiKeyService.HEADER, required = false) String apiKey) {
        Long memberId = SecurityUtils.getMemberId();
        agentService.requireMember(memberId);
        // 超时 = LLM 超时 + 缓冲，避免连接过早断开
        SseEmitter emitter = new SseEmitter(aiProperties.getLlmTimeoutMs() + 30_000L);
        agentService.streamChat(memberId, apiKey, request, emitter);
        return emitter;
    }

    /** 清空指定会话历史 */
    @DeleteMapping("/session/{sessionId}")
    public Result<Void> clearSession(@PathVariable String sessionId) {
        Long memberId = SecurityUtils.getMemberId();
        agentService.requireMember(memberId);
        sessionManager.clearSession(memberId, sessionId);
        return Result.ok();
    }

    /** 我的对话画像（预算/偏好） */
    @GetMapping("/profile")
    public Result<UserProfile> myProfile() {
        Long memberId = SecurityUtils.getMemberId();
        agentService.requireMember(memberId);
        return Result.ok(sessionManager.getProfile(memberId));
    }

    // ==================== C 端：用量 ====================

    @GetMapping("/usage/me")
    public Result<AiUsageMonitor.QuotaResult> myUsage() {
        Long memberId = SecurityUtils.getMemberId();
        agentService.requireMember(memberId);
        return Result.ok(usageMonitor.checkQuota(memberId));
    }

    // ==================== 运营端：知识库管理（admin） ====================

    /** 文档入库：商品详情/规格/评价/售后规则/活动文档 */
    @PostMapping("/knowledge/ingest")
    public Result<Map<String, Object>> ingest(@Valid @RequestBody KnowledgeIngestRequest req,
                                              @RequestHeader(value = UserApiKeyService.HEADER, required = false) String apiKey) {
        requireAdmin();
        String key = apiKeyService.requireKey(apiKey);
        int chunks = ingestService.ingestText(req.getDocCode(), req.getType(),
                req.getTitle(), req.getContent(), req.getSourceUrl(), key);
        return Result.ok(Map.of("docCode", req.getDocCode(), "chunks", chunks));
    }

    /** 按来源删除知识切片 */
    @DeleteMapping("/knowledge/{docCode}")
    public Result<Void> deleteKnowledge(@PathVariable String docCode) {
        requireAdmin();
        ingestService.deleteByDocCode(docCode);
        return Result.ok();
    }

    /** 把单个商品同步向量化到知识库 */
    @PostMapping("/knowledge/sync-product/{productId}")
    public Result<Map<String, Object>> syncProduct(@PathVariable Long productId,
                                                   @RequestHeader(value = UserApiKeyService.HEADER, required = false) String apiKey) {
        requireAdmin();
        String key = apiKeyService.requireKey(apiKey);
        Product product = productService.detail(productId);
        int chunks = ingestService.ingestProduct(product, key);
        return Result.ok(Map.of("productId", productId, "chunks", chunks));
    }

    /** 全局 token 用量（监控大盘） */
    @GetMapping("/usage/global")
    public Result<Map<String, Object>> globalUsage() {
        requireAdmin();
        return Result.ok(Map.of("globalToday", usageMonitor.getGlobalUsage(),
                "dailyQuota", aiProperties.getDailyTokenQuota()));
    }

    // ==================== 权限校验 ====================

    private void requireAdmin() {
        String userType = SecurityUtils.getUserType();
        if (!JwtTokenProvider.USER_TYPE_ADMIN.equals(userType)) {
            throw new BusinessException(403, "仅管理员可操作");
        }
    }
}
