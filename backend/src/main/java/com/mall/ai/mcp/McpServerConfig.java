package com.mall.ai.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 配置
 * <p>
 * 把 MallMcpTools 包装为 ToolCallbackProvider 注册为 Bean，
 * spring-ai-starter-mcp-server-webmvc 自动配置会自动发现并暴露到 /mcp/sse（SSE 传输）。
 * <p>
 * 新增业务服务接入 MCP：只需新建一个带 @Tool 的组件 + 在此注册一个 ToolCallbackProvider Bean，
 * MCP Client 下次连接即自动发现，Agent 核心无需改动。
 */
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider mallMcpToolProvider(MallMcpTools mallMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(mallMcpTools)
                .build();
    }
}
