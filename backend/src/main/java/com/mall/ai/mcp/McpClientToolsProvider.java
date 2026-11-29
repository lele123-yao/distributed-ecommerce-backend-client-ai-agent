package com.mall.ai.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * MCP Client 工具提供者
 * <p>
 * 职责：从 MCP Server 获取已发现的标准化工具，交给 Agent 注册到 ChatClient。
 * <p>
 * 解耦与降级：
 * 1. 新增业务服务只要在 MCP Server 端加工具，这里自动获取，Agent 核心不改；
 * 2. Client 采用 <b>懒连接</b>：首次对话时才连接本进程的 /mcp/sse，避免应用启动期自连自身
 *    导致 Spring 上下文启动失败；
 * 3. 连接失败时 60 秒内直接降级为空列表，Agent 仅使用直连 @Tool（MallTools），对话不中断。
 */
@Slf4j
@Component
public class McpClientToolsProvider implements DisposableBean {

    /** Spring AI 自动配置注册的 MCP 工具提供者（若存在且含工具，优先使用） */
    private final ObjectProvider<ToolCallbackProvider> mcpToolProvider;

    /** 本进程 MCP Server 的 SSE 端点 */
    private final String mcpServerUrl;

    private final Object lock = new Object();

    /** 懒连接成功后缓存的工具提供者 */
    private volatile ToolCallbackProvider lazyProvider;

    /** 懒连接的客户端，应用关闭时释放 */
    private volatile McpSyncClient lazyClient;

    /** 连接失败后的冷却截止时间，避免每次对话都等待超时 */
    private volatile long nextRetryAt = 0L;

    public McpClientToolsProvider(ObjectProvider<ToolCallbackProvider> mcpToolProvider,
                                  @Value("${mall.ai.mcp-client-url:http://127.0.0.1:8080/mcp/sse}") String mcpServerUrl) {
        this.mcpToolProvider = mcpToolProvider;
        this.mcpServerUrl = mcpServerUrl;
    }

    /**
     * 获取 MCP 标准化工具列表，任何异常都降级为空
     */
    public List<ToolCallbackProvider> getProviders() {
        // 1. 自动配置已就绪且确实发现工具，直接复用
        ToolCallbackProvider autoProvider = safeAutoProvider();
        if (autoProvider != null && countTools(autoProvider) > 0) {
            return List.of(autoProvider);
        }
        // 2. 已懒连接成功
        ToolCallbackProvider cached = lazyProvider;
        if (cached != null) {
            return List.of(cached);
        }
        // 3. 处于失败冷却期，直接降级
        if (System.currentTimeMillis() < nextRetryAt) {
            return List.of();
        }
        synchronized (lock) {
            if (lazyProvider != null) {
                return List.of(lazyProvider);
            }
            if (System.currentTimeMillis() < nextRetryAt) {
                return List.of();
            }
            return List.of(connectAndWrap());
        }
    }

    private ToolCallbackProvider connectAndWrap() {
        try {
            var transport = HttpClientSseClientTransport.builder(mcpServerUrl).build();
            McpSyncClient client = McpClient.sync(transport)
                    .requestTimeout(Duration.ofSeconds(5))
                    .initializationTimeout(Duration.ofSeconds(5))
                    .clientInfo(new McpSchema.Implementation("mall-agent-client", "1.0.0"))
                    .build();
            client.initialize();
            var provider = new SyncMcpToolCallbackProvider(List.of(client));
            int tools = countTools(provider);
            lazyClient = client;
            lazyProvider = provider;
            log.info("MCP Client 连接成功：{}，发现 {} 个标准化工具", mcpServerUrl, tools);
            return provider;
        } catch (Exception e) {
            nextRetryAt = System.currentTimeMillis() + 60_000L;
            log.warn("MCP Client 连接 {} 失败，60 秒内降级为直连工具：{}", mcpServerUrl, e.getMessage());
            return null;
        }
    }

    private ToolCallbackProvider safeAutoProvider() {
        try {
            // 容器内可能存在多个 ToolCallbackProvider（本服务 MCP Server 工具 + 自动配置回调），
            // getIfUnique 在存在歧义时返回 null，由下面的懒连接兜底，避免抛 NoUniqueBeanDefinitionException
            return mcpToolProvider.getIfUnique();
        } catch (Exception e) {
            log.warn("获取自动配置 MCP 工具失败：{}", e.getMessage());
            return null;
        }
    }

    private int countTools(ToolCallbackProvider provider) {
        try {
            return provider.getToolCallbacks().length;
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public void destroy() {
        if (lazyClient != null) {
            try {
                lazyClient.closeGracefully();
            } catch (Exception ignored) {
                // 关闭异常不影响进程退出
            }
        }
    }
}
