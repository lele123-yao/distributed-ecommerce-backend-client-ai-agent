package com.mall.ai.service;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.Tracer;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.mall.ai.config.SentinelRulesConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.ai.config.AiProperties;
import com.mall.ai.degrade.AiDegradeService;
import com.mall.ai.dto.ChatRequest;
import com.mall.ai.intent.Intent;
import com.mall.ai.intent.IntentClassifier;
import com.mall.ai.key.AiModelFactory;
import com.mall.ai.mcp.McpClientToolsProvider;
import com.mall.ai.monitor.AiUsageMonitor;
import com.mall.ai.prompt.AgentPromptBuilder;
import com.mall.ai.rag.HybridRetrievalService;
import com.mall.ai.rag.RetrievalHit;
import com.mall.ai.session.ChatMsg;
import com.mall.ai.session.RedisSessionManager;
import com.mall.ai.session.UserProfile;
import com.mall.ai.tool.MallTools;
import com.mall.common.exception.BusinessException;
import com.mall.module.coupon.service.CouponService;
import com.mall.module.order.service.OrderService;
import com.mall.module.product.mapper.ProductMapper;
import com.mall.module.seckill.mapper.SeckillMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智能导购 Agent 编排服务
 * <p>
 * 完整链路：配额校验 → 意图识别 → 熔断检查 → RAG 混合检索 → 构建 Prompt →
 * （按意图）注册工具 → LLM 流式生成 → SSE 推送 → 用量/历史/画像落库。
 * <p>
 * 降级点：
 * - 超配额 / 熔断打开：直接返回兜底话术，不调用 LLM；
 * - 向量检索故障：HybridRetrievalService 内部降级纯 BM25；
 * - LLM 超时/异常：catch 后返回按意图兜底话术，累计失败触发熔断；
 * - MCP 不可用：McpClientToolsProvider 返回空，Agent 仅用直连 @Tool。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShoppingAgentService {

    /** 从自然语言提取预算上限，如「预算3000元」「500以内」 */
    private static final Pattern BUDGET_PATTERN = Pattern.compile("(?:预算|不超过|以内|低于|小于)?\\s*(\\d{2,6})\\s*(?:元|块钱|块)");

    private final IntentClassifier intentClassifier;
    private final HybridRetrievalService retrievalService;
    private final AiModelFactory modelFactory;
    private final RedisSessionManager sessionManager;
    private final AiUsageMonitor usageMonitor;
    private final AiDegradeService degradeService;
    private final McpClientToolsProvider mcpToolsProvider;
    private final AgentPromptBuilder promptBuilder;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    // 构造 MallTools 所需依赖
    private final ProductMapper productMapper;
    private final SeckillMapper seckillMapper;
    private final CouponService couponService;
    private final OrderService orderService;

    /**
     * 流式对话入口（SSE）
     *
     * @param apiKey 用户通过请求头携带的自己的 Key（服务端不落库，仅本次请求内存使用）
     */
    public void streamChat(Long memberId, String apiKey, ChatRequest request, SseEmitter emitter) {
        // Sentinel 接口级限流：超出 QPS 快速失败，避免瞬时流量打爆线程池
        Entry chatEntry;
        try {
            chatEntry = SphU.entry(SentinelRulesConfig.RES_AI_CHAT);
        } catch (BlockException e) {
            log.warn("AI 对话触发 Sentinel 限流，memberId={}", memberId);
            sendAndComplete(emitter, "当前咨询人数较多，请稍后再试~");
            return;
        }
        try {
            handleChat(memberId, apiKey, request, emitter);
        } finally {
            chatEntry.exit();
        }
    }

    /** 对话主流程：Key 校验 → 配额 → 意图识别 → 检索 → 异步流式生成 */
    private void handleChat(Long memberId, String apiKey, ChatRequest request, SseEmitter emitter) {
        String sessionId = (request.getSessionId() == null || request.getSessionId().isBlank())
                ? sessionManager.newSessionId(memberId) : request.getSessionId();
        String query = request.getQuery();

        // 0. BYOK：必须携带用户自己的 Key；未携带时直接提示，不调用任何大模型 / Embedding
        if (apiKey == null || apiKey.isBlank()) {
            sendAndComplete(emitter, "请先配置你自己的通义千问 API Key（点击面板右上角钥匙图标），保存后才能使用 AI 导购。");
            return;
        }

        // 1. 配额校验
        AiUsageMonitor.QuotaResult quota = usageMonitor.checkQuota(memberId);
        if (!quota.allowed()) {
            sendAndComplete(emitter, "今日对话额度已用完，请明天再来~");
            return;
        }

        // 2. 意图识别
        Intent intent = intentClassifier.classify(query);

        // 3. 熔断：LLM 连续故障时短路
        if (degradeService.isCircuitOpen()) {
            sendAndComplete(emitter, degradeService.fallbackAnswer(intent));
            return;
        }

        // 4. 先写入用户消息到历史（多轮记忆），画像更新最近意图
        UserProfile profile = sessionManager.getProfile(memberId);
        profile.setLastIntent(intent.name());
        sessionManager.appendMessage(memberId, sessionId, new ChatMsg(ChatMsg.ROLE_USER, query));

        // 5. RAG 检索：闲聊跳过；向量路用用户自己的 Key，节省一次 Embedding 调用
        List<RetrievalHit> hits = intent == Intent.CHITCHAT ? List.of() : retrievalService.retrieve(query, apiKey);

        // 6. 历史消息 + System Prompt
        List<Message> historyMessages = toSpringMessages(sessionManager.getHistory(memberId, sessionId));
        String systemPrompt = promptBuilder.buildSystem(hits, profile, intent);

        final String sid = sessionId;
        // 7. 异步流式执行（SseEmitter 需在请求线程返回，生成在后台线程）
        CompletableFuture.runAsync(() ->
                doStream(memberId, sid, query, intent, hits, historyMessages, systemPrompt, apiKey, emitter));
    }

    /**
     * 真正的流式生成逻辑
     */
    private void doStream(Long memberId, String sessionId, String query, Intent intent,
                          List<RetrievalHit> hits, List<Message> historyMessages,
                          String systemPrompt, String apiKey, SseEmitter emitter) {
        StringBuilder answer = new StringBuilder();
        AtomicReference<Usage> usageRef = new AtomicReference<>();
        // Sentinel 模型级熔断：LLM 异常比例超阈值时直接走兜底话术，不再发起调用
        Entry llmEntry;
        try {
            llmEntry = SphU.entry(SentinelRulesConfig.RES_LLM_CHAT);
        } catch (BlockException e) {
            log.warn("LLM 调用被 Sentinel 熔断，memberId={}", memberId);
            safeSend(emitter, degradeService.fallbackAnswer(intent));
            emitter.complete();
            return;
        }
        try {
            // 构建本次对话的 ChatClient：用该用户自己的 Key，费用由其账户承担
            ChatClient chatClient = ChatClient.create(modelFactory.chatModel(apiKey));
            var spec = chatClient.prompt()
                    .system(systemPrompt)
                    .messages(historyMessages)
                    .user(query);

            // 非闲聊才注册工具：MallTools（绑定 memberId，防越权）+ MCP 标准化工具
            if (intent.isToolAllowed()) {
                spec.tools(new MallTools(memberId, productMapper, seckillMapper,
                        couponService, orderService, retrievalService, objectMapper, apiKey));
                for (ToolCallbackProvider provider : mcpToolsProvider.getProviders()) {
                    spec.toolCallbacks(provider);
                }
            }

            // 流式拉取 ChatResponse，超时兜底
            Flux<ChatResponse> flux = spec.stream().chatResponse()
                    .timeout(Duration.ofMillis(aiProperties.getLlmTimeoutMs()));

            flux.doOnNext(response -> {
                // 增量文本推送（打字机效果）
                if (response.getResult() != null && response.getResult().getOutput() != null) {
                    String chunk = response.getResult().getOutput().getText();
                    if (chunk != null && !chunk.isEmpty()) {
                        answer.append(chunk);
                        safeSend(emitter, chunk);
                    }
                }
                // 采集 token 用量（最后一个 response 含完整 usage）
                if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                    usageRef.set(response.getMetadata().getUsage());
                }
            }).blockLast();

            // 成功：清零熔断计数 + 记录用量 + 写助手回复 + 更新画像
            degradeService.recordSuccess();
            Usage usage = usageRef.get();
            int promptTokens = usage != null ? nz(usage.getPromptTokens()) : 0;
            int completionTokens = usage != null ? nz(usage.getCompletionTokens()) : estimateTokens(answer.toString());
            usageMonitor.recordUsage(memberId, promptTokens, completionTokens);

            sessionManager.appendMessage(memberId, sessionId,
                    new ChatMsg(ChatMsg.ROLE_ASSISTANT, answer.toString()));
            updateProfileFromQuery(memberId, query);

            // 推送溯源来源列表（前端可展示「参考来源」）
            sendSources(emitter, hits);
            emitter.complete();
        } catch (Exception e) {
            // 计入 Sentinel 异常统计，供异常比例熔断规则判断
            Tracer.trace(e);
            // 打印 DashScope 上游返回的错误体，便于定位 400/403 等参数类问题
            if (e instanceof org.springframework.web.reactive.function.client.WebClientResponseException we) {
                log.error("DashScope 上游错误：status={}, body={}", we.getStatusCode(), we.getResponseBodyAsString());
            }
            log.error("AI 流式对话异常，memberId={}, intent={}", memberId, intent, e);
            degradeService.recordFailure();
            // 兜底：若已有部分回答则补一句提示，否则给完整兜底话术
            if (answer.length() == 0) {
                safeSend(emitter, degradeService.fallbackAnswer(intent));
            } else {
                safeSend(emitter, "\n\n（回答中断，" + degradeService.fallbackAnswer(intent) + "）");
            }
            emitter.complete();
        } finally {
            llmEntry.exit();
        }
    }

    // ==================== 辅助方法 ====================

    private List<Message> toSpringMessages(List<ChatMsg> history) {
        List<Message> messages = new ArrayList<>(history.size());
        for (ChatMsg m : history) {
            switch (m.getRole()) {
                case ChatMsg.ROLE_USER -> messages.add(new UserMessage(m.getContent()));
                case ChatMsg.ROLE_ASSISTANT -> messages.add(new AssistantMessage(m.getContent()));
                default -> messages.add(new SystemMessage(m.getContent()));
            }
        }
        return messages;
    }

    /** 从用户输入提取预算上限，更新画像（体现「记忆预算偏好」） */
    private void updateProfileFromQuery(Long memberId, String query) {
        try {
            Matcher matcher = BUDGET_PATTERN.matcher(query);
            if (matcher.find()) {
                java.math.BigDecimal budget = new java.math.BigDecimal(matcher.group(1));
                UserProfile profile = sessionManager.getProfile(memberId);
                profile.setBudgetMax(budget);
                sessionManager.saveProfile(memberId, profile);
            }
        } catch (Exception e) {
            log.debug("更新画像失败：{}", e.getMessage());
        }
    }

    private void sendSources(SseEmitter emitter, List<RetrievalHit> hits) {
        if (hits == null || hits.isEmpty()) {
            return;
        }
        try {
            List<java.util.Map<String, String>> sources = hits.stream()
                    .filter(h -> h.getDocCode() != null)
                    .map(h -> java.util.Map.of("docCode", h.getDocCode(),
                            "title", h.getTitle() == null ? "" : h.getTitle()))
                    .distinct()
                    .limit(5)
                    .toList();
            emitter.send(SseEmitter.event().name("sources").data(objectMapper.writeValueAsString(sources)));
        } catch (Exception e) {
            log.debug("推送来源失败：{}", e.getMessage());
        }
    }

    private void safeSend(SseEmitter emitter, String data) {
        try {
            emitter.send(SseEmitter.event().data(data));
        } catch (IOException e) {
            // 客户端断开，停止推送
            throw new RuntimeException("client disconnected", e);
        } catch (Exception e) {
            log.debug("SSE 推送失败：{}", e.getMessage());
        }
    }

    private void sendAndComplete(SseEmitter emitter, String msg) {
        try {
            emitter.send(SseEmitter.event().data(msg));
            emitter.complete();
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }

    /** 中文 token 估算：约 1 字 0.5 token，兜底用于拿不到 usage 时 */
    private int estimateTokens(String text) {
        return text == null ? 0 : text.length() / 2;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }

    /** 供 Controller 校验登录态 */
    public void requireMember(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(401, "请先登录后再使用智能导购");
        }
    }
}
