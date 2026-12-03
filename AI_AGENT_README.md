# 商城 · 智能商品导购 AI Agent

> 对话式导购 Agent，作为 `com.mall.ai` 模块内嵌进现有「苏三商城」SpringBoot 后端，复用商城用户/商品/订单服务与 SpringSecurity + JWT + Redis 登录体系，**不独立成新项目**。前端以悬浮窗组件嵌入商城用户页面。

## 一、功能特性

| 能力               | 实现                                                                                  |
| ---------------- | ----------------------------------------------------------------------------------- |
| RAG 检索增强         | 文档切片 → 通义 Embedding 向量化 → PGVector 存储；混合检索（向量相似度 + BM25）召回后 RRF 重排；回答带文档来源编号溯源，降低幻觉 |
| Function Calling | Spring AI `@Tool` 封装 6 个业务工具（查库存/价格/优惠/比价/订单/售后），大模型自主判断调用时机，对接商城原有 Service         |
| MCP 标准化对接        | MCP Server 暴露商品/活动能力（`/mcp/sse`），MCP Client 自动发现工具；新增业务服务不改 Agent 核心                |
| SSE 流式输出         | 后端 `SseEmitter` 流式推送，前端 `fetch + ReadableStream` 打字机渲染                              |
| 多轮对话记忆           | Redis 存对话历史（按轮数截断）+ 用户预算偏好画像 + 浏览记录，TTL 过期                                          |
| 降级容错             | 向量故障→纯 BM25；LLM 超时/故障→兜底话术 + 熔断；MCP 故障→直连工具；token 用量统计 + 配额预警                       |
| 权限控制             | 复用商城 SpringSecurity + JWT + Redis，JWT 鉴权，区分会员 / 管理员                                 |
| 意图识别             | 输入先分类（商品推荐/库存/订单/售后/闲聊），闲聊不触发工具调用                                                   |

## 二、技术栈

SpringBoot 3.x · Spring AI 1.0 · Spring AI Alibaba（通义千问 LLM + Embedding）· PGVector（PostgreSQL 插件）· Redis · MCP · SSE · Vue3

## 三、目录结构

```
backend/src/main/java/com/mall/ai/
├── config/
│   ├── AiProperties.java          # AI 调优配置（模型/检索/配额/降级/PG 数据源）
│   └── PgVectorConfig.java        # 独立 PG 数据源 + JdbcTemplate + PgVectorStore 手动装配
├── rag/
│   ├── KnowledgeType.java         # 知识库文档类型枚举
│   ├── DocumentChunker.java       # 自研文档切片器（重叠切分 + 溯源序号）
│   ├── RetrievalHit.java          # 检索命中结果（带溯源）
│   ├── KnowledgeIngestService.java # RAG 入库：切片→元数据→Embedding→写 PGVector
│   └── HybridRetrievalService.java # 混合检索：向量 + BM25 双路召回 → RRF 重排 → 降级
├── tool/
│   └── MallTools.java             # @Tool 业务工具集（memberId 实例绑定防越权）
├── mcp/
│   ├── MallMcpTools.java          # MCP Server 标准化工具（公开数据）
│   ├── McpServerConfig.java       # 注册 ToolCallbackProvider 暴露到 /mcp/sse
│   └── McpClientToolsProvider.java # MCP Client 工具获取（ObjectProvider 容错降级）
├── session/
│   ├── ChatMsg.java               # 会话消息
│   ├── UserProfile.java           # 用户画像（预算/品类偏好）
│   └── RedisSessionManager.java   # Redis 会话历史 + 画像 + 浏览记录管理
├── intent/
│   ├── Intent.java                # 意图枚举（闲聊 toolAllowed=false）
│   └── IntentClassifier.java      # 关键词规则意图识别
├── degrade/
│   └── AiDegradeService.java      # LLM 熔断 + 按意图兜底话术
├── monitor/
│   └── AiUsageMonitor.java        # token 用量统计 + 配额校验 + 预警
├── prompt/
│   └── AgentPromptBuilder.java    # System Prompt 构建（知识库上下文 + 画像 + 反幻觉约束）
├── dto/                           # ChatRequest / KnowledgeIngestRequest
├── service/
│   └── ShoppingAgentService.java  # Agent 编排核心（配额→意图→检索→工具→流式→落库）
└── controller/
    └── ShoppingAgentController.java # SSE 对话 + 知识库管理 + 用量查询接口
```

配套资源：

```
backend/src/main/resources/
├── application.yml                # 追加 spring.ai.* / mall.ai.* 配置
└── db/vector-schema.sql           # PGVector 建表 + BM25 全文索引 + 知识来源表
frontend/src/
├── components/AiAssistant.vue     # 悬浮 AI 导购组件（fetch SSE 流式渲染）
└── layout/MallLayout.vue          # 嵌入 AiAssistant
docs/智能导购AI_Agent_交付文档.md   # 简历介绍 + 架构图 + 时序图 + 面试题
```

## 四、快速开始

### 4.1 前置环境

| 组件           | 版本  | 说明                                             |
| ------------ | --- | ---------------------------------------------- |
| JDK          | 21  | 与商城一致                                          |
| PostgreSQL   | 14+ | 需安装 PGVector 插件                                |
| Redis        | 6+  | 商城已有，复用                                        |
| 通义千问 API Key | -   | [百炼平台](https://bailian.console.aliyun.com/) 申请 |

### 4.2 准备向量库

```sql
-- 1. 创建向量库（与业务 MySQL 库隔离）
CREATE DATABASE mall_vector;

-- 2. 执行初始化脚本（建扩展、vector_store 表、HNSW 索引、BM25 tsvector 索引、知识来源表）
psql -U postgres -d mall_vector -f backend/src/main/resources/db/vector-schema.sql
```

> 也可配置 `mall.ai.pg.initialize-schema: true`，启动时由 PgVectorStore 自动建 `vector_store` 表，但 BM25 的 `content_tsv` 索引与 `knowledge_doc` 表仍需手动执行 `vector-schema.sql`。

### 4.3 配置

`backend/src/main/resources/application.yml` 已追加，按需修改：

```yaml
spring:
  ai:
    dashscope:
      api-key: ${DASHSCOPE_API_KEY:}   # 通义千问 API Key，生产用环境变量注入
      chat:
        options:
          model: qwen-plus
      embedding:
        options:
          model: text-embedding-v3
          dimensions: 1024
    mcp:
      server:
        name: mall-mcp-server
      client:
        sse:
          connections:
            mall:
              url: http://127.0.0.1:8080/mcp/sse
mall:
  ai:
    enabled: true
    top-k: 6
    vector-weight: 0.6
    bm25-weight: 0.4
    session-ttl-minutes: 30
    daily-token-quota: 200000
    pg:
      url: jdbc:postgresql://127.0.0.1:5432/mall_vector
      username: postgres
      password: postgres
```

### 4.4 启动

```bash
# 1. 启动后端（与商城原有启动方式一致）
cd backend
mvn spring-boot:run

# 2. 启动前端
cd frontend
npm install
npm run dev
```

启动后：商城用户页面右下角出现「AI 导购」悬浮球，登录会员后即可对话。

### 4.5 入库知识库（首次必做，否则 RAG 无数据）

调用运营接口（需 admin 登录）把商品与规则灌入向量库：

```bash
# 同步单个商品向量化
curl -X POST http://127.0.0.1:8080/api/ai/knowledge/sync-product/1001 \
  -H "Authorization: Bearer <admin-token>"

# 入库售后规则文档
curl -X POST http://127.0.0.1:8080/api/ai/knowledge/ingest \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{"docCode":"RULE-001","type":"AFTER_SALE_RULE","title":"退换货规则","content":"自签收之日起7天内...","sourceUrl":"/help/return"}'
```

## 五、API 接口

| 方法     | 路径                                           | 权限    | 说明                                   |
| ------ | -------------------------------------------- | ----- | ------------------------------------ |
| POST   | `/api/ai/chat/stream`                        | 会员    | SSE 流式对话（body: `{sessionId, query}`） |
| DELETE | `/api/ai/session/{sessionId}`                | 会员    | 清空会话历史                               |
| GET    | `/api/ai/profile`                            | 会员    | 我的对话画像                               |
| GET    | `/api/ai/usage/me`                           | 会员    | 我的今日 token 用量与剩余配额                   |
| POST   | `/api/ai/knowledge/ingest`                   | admin | 知识库文档入库                              |
| DELETE | `/api/ai/knowledge/{docCode}`                | admin | 按来源删除知识切片                            |
| POST   | `/api/ai/knowledge/sync-product/{productId}` | admin | 同步单商品向量化                             |
| GET    | `/api/ai/usage/global`                       | admin | 全局今日 token 用量（监控）                    |

## 六、核心设计说明

### 6.1 为什么排除 PgVectorStore 自动配置？

商城主数据源是 MySQL（运营库 + ShardingSphere 订单分库）。PGVector starter 的自动配置会取主 DataSource，若不排除会连 MySQL 导致启动失败。因此 `MallApplication` 排除 `PgVectorStoreAutoConfiguration`，由 `PgVectorConfig` 手动声明独立 PG 数据源 + `JdbcTemplate`，再 `PgVectorStore.builder(jdbcTemplate, embeddingModel)` 构建，与业务库完全隔离。

### 6.2 混合检索与降级

`HybridRetrievalService.retrieve()` 并行两路召回：向量（PGVector HNSW 余弦）+ BM25（PG `tsvector` + `ts_rank_cd`），各自 Top12，RRF 融合重排取 Top6。向量路抛异常 → 自动纯 BM25；BM25 也异常 → 返回空，Agent 走兜底。

### 6.3 工具调用防越权

`MallTools` 不加 `@Component`，由 `ShoppingAgentService` 每次请求 `new MallTools(memberId, ...)` 实例化，memberId 通过构造器注入，不出现在 `@Tool` 方法签名里，大模型无法伪造他人 ID 查单。

### 6.4 MCP 解耦

`MallMcpTools` 的公开能力由 `McpServerConfig` 注册为 `ToolCallbackProvider`，starter 自动暴露到 `/mcp/sse`；`McpClientToolsProvider` 用 `ObjectProvider` 获取 Client 发现的工具，连接失败返回空（降级直连）。新增业务服务：加一个 `@Tool` 组件 → 注册 `ToolCallbackProvider` Bean → Client 自动发现，Agent 核心不改。

### 6.5 SSE 为什么用 fetch 不用 EventSource

原生 EventSource 不支持自定义请求头，无法携带 JWT。前端用 `fetch` POST + `ReadableStream` 手动解析 SSE 帧，携带 `Authorization` 头，复用商城 `JwtAuthFilter`，无需为 SSE 改鉴权链路。

### 6.6 全链路降级

- 检索：向量 → 纯 BM25 → 空
- LLM：超时/异常 → 按意图兜底话术；连续失败 5 次触发熔断 30s
- MCP：不可用 → 直连 `@Tool`
- Redis：会话读写失败 → 单轮无状态对话
- 配额：超日配额 → 拒绝服务

## 七、常见问题

**Q：没配置通义千问 API Key 能启动吗？**
A：能启动，但对话会走兜底话术。Agent 全链路降级保证大模型不可用时不影响商城主流程。

**Q：PGVector 连不上会影响商城吗？**
A：不会。PG 数据源是独立的，连接失败只影响 RAG 检索（降级纯 BM25 或兜底），商城商品/订单等业务不受影响。

**Q：embedding 维度改了怎么办？**
A：需重建 `vector_store` 表的 `embedding vector(N)` 字段与 `application.yml` 的 `dimensions` 保持一致，并重新入库。

**Q：MCP Client 启动时连不上自己的 Server？**
A：同进程 Server/Client 存在启动时序，`McpClientToolsProvider` 已做容错，连不上时降级直连工具，不影响对话，不阻塞应用启动。
