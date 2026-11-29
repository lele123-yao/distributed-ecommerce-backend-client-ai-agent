# 商城-智能商品导购 AI Agent 交付文档

> 模块定位：作为 `com.mall.ai` 模块嵌入现有「苏三商城」SpringBoot 后端，复用商城用户/商品/订单服务与 SpringSecurity + JWT + Redis 登录体系，不独立成新项目。前端以悬浮窗组件嵌入商城用户页面（MallLayout）。

---

## 一、项目介绍（简历可直接粘贴）

**项目名称：** 苏三商城 - 智能商品导购 AI Agent

**核心技术：** SpringBoot 3.x、Spring AI 1.0、Spring AI Alibaba（通义千问 LLM + Embedding）、PGVector（PostgreSQL 向量插件）、Redis、MCP（Model Context Protocol）、SSE 流式输出、Vue3

**项目描述：**
在分布式电商商城后端内嵌一个对话式导购 Agent，用户通过自然语言咨询商品推荐、比价、查库存、查优惠、查订单、售后规则等。Agent 综合运用 RAG 混合检索、Function Calling 工具调用、MCP 标准化服务对接、多轮会话记忆与全链路降级容错，把大模型回答落地到商城真实业务数据上，避免空泛问答，同时具备成本监控与权限隔离能力。

**个人职责：**
1. 独立完成 AI Agent 模块的架构设计与编码落地，作为 `com.mall.ai` 包嵌入现有商城，复用商城 JWT 鉴权、商品/订单/优惠券 Service，不破坏原有双数据源（MySQL + ShardingSphere）与 Redis 体系。
2. 实现 RAG 知识库：自研文档切片器，通义 Embedding 向量化，PGVector 存储，向量相似度 + BM25（PG 全文索引）双路召回后 RRF 重排，回答带文档来源编号溯源。
3. 基于 Spring AI `@Tool` 封装 6 个业务工具（查库存/价格/优惠/比价/订单/售后），由大模型自主调度；同时搭建 MCP Server + Client，标准化对接商品/订单服务，新服务接入不改 Agent 核心。
4. 实现 SSE 流式打字机输出、Redis 多轮会话上下文（对话历史 + 预算偏好画像 + 浏览记录）、意图识别（闲聊不触发工具）、LLM 熔断降级与 token 用量配额监控。

**项目亮点：**
1. **向量库与业务库隔离：** 商城主库是 MySQL + ShardingSphere 分库，若直接让 PGVector 自动配置会误用 MySQL 主数据源导致启动失败。通过排除 `PgVectorStoreAutoConfiguration`，手动装配独立的 PostgreSQL 数据源 + JdbcTemplate 构建 PgVectorStore，向量检索与 BM25 全文检索复用同一 PG 连接，既不影响业务库，又降低检索网络开销。
2. **混合检索降级链路：** 向量检索依赖 Embedding 接口，存在超时/故障风险。设计向量 + BM25 双路召回，向量路异常时自动切换纯 BM25，BM25 基于 PG `tsvector` + `ts_rank_cd` 实现；两路结果用 RRF 融合重排，避免分数尺度不一致，保证召回稳定。
3. **工具调用防越权：** 大模型调用「查我的订单」类工具时，如果把 memberId 作为工具参数暴露给模型，存在被伪造他人 ID 越权查单的风险。改为将 memberId 绑定到工具实例（每次请求新建 MallTools 实例注入 memberId），工具签名不出现用户 ID，从机制上杜绝越权。
4. **MCP 解耦 + 故障降级：** 用 MCP Server 把商品/活动能力以 `/mcp/sse` 标准化暴露，Agent 通过 MCP Client 自动发现工具，新增业务服务只需在 Server 端注册一个 `@Tool`，Agent 核心零改动；MCP Client 连接失败时（ObjectProvider 容错）自动降级为直连本地 `@Tool`，对话不中断。
5. **全链路降级与成本控制：** 实现轻量熔断器（LLM 连续失败 5 次短路 30s 走兜底话术）、按意图差异化兜底、单会员每日 token 配额（超配额拒绝服务）+ 全局用量预警，向量故障→纯 BM25、LLM 故障→兜底话术、MCP 故障→直连工具，任何单点故障都不阻断用户对话。
6. **SSE 鉴权方案：** 浏览器原生 EventSource 不支持自定义请求头，无法携带 JWT。改用 `fetch + ReadableStream` 手动解析 SSE 帧并携带 Authorization 头，完美复用商城现有 JwtAuthFilter，无需为 SSE 单独开白名单或改鉴权链路。
7. **多轮记忆与个性化：** 对话历史存 Redis 并按轮数截断（控制 token 膨胀），从用户输入中正则提取预算上限写入画像（如「预算3000元」），跨会话复用，推荐时贴合用户预算与品类偏好。

---

## 二、系统架构图（Mermaid）

```mermaid
flowchart TB
    U[C端用户] --> FE[商城前端 Vue3<br/>悬浮 AI 导购组件]
    FE -->|SSE fetch + JWT| CTL[ShoppingAgentController]

    subgraph 商城后端 SpringBoot
        CTL --> JWT[JwtAuthFilter<br/>SpringSecurity+JWT+Redis 鉴权]
        CTL --> AG[ShoppingAgentService 编排]

        AG --> INT[意图识别<br/>IntentClassifier]
        AG --> Q[配额校验<br/>AiUsageMonitor]
        AG --> CB[熔断降级<br/>AiDegradeService]
        AG --> RAG[混合检索<br/>HybridRetrievalService]
        AG --> PB[Prompt 构建<br/>AgentPromptBuilder]
        AG --> SESS[Redis 会话管理<br/>RedisSessionManager]

        RAG -->|向量相似度召回| PG[(PGVector 向量库)]
        RAG -->|BM25 全文召回| PG
    end

    AG -->|流式 ChatClient| LLM[通义千问 LLM / Embedding]
    LLM -->|@Tool 自主调用| TOOLS[MallTools 业务工具]
    LLM -->|MCP 协议| MCPC[MCP Client]
    MCPC --> MCPS[MCP Server /mcp/sse]
    MCPS --> MALL[商品/订单/活动 Service]
    TOOLS --> MALL
    MALL --> DB[(MySQL 业务库 + ShardingSphere 分库)]
    MALL --> REDIS[(Redis 缓存/会话/用量)]

    ADMIN[运营后台] --> INGEST[知识库入库<br/>KnowledgeIngestService]
    INGEST -->|切片 + Embedding 向量化| PG
```

**架构说明：**
- **数据面隔离：** 业务数据走 MySQL（运营库 + 订单分库），向量知识走独立 PostgreSQL（PGVector），互不干扰；
- **检索面：** 向量语义检索 + BM25 关键词检索在同一 PG 库完成，RRF 重排；
- **能力面：** 直连 `@Tool`（需用户身份的高频工具）+ MCP 标准化工具（公开数据）双轨接入；
- **稳定性面：** 意图识别分流闲聊、配额控制成本、熔断降级兜底、Redis 会话记忆。

---

## 三、核心业务时序图（用户咨询商品推荐完整流程，Mermaid）

```mermaid
sequenceDiagram
    autonumber
    participant U as 用户
    participant FE as 前端组件
    participant CTL as Controller
    participant AG as Agent编排
    participant INT as 意图识别
    participant RAG as 混合检索
    participant REDIS as Redis
    participant LLM as 通义千问
    participant TOOL as @Tool工具
    participant SVC as 商城服务
    participant PG as PGVector

    U->>FE: 输入「推荐一款3000元以内的手机」
    FE->>CTL: POST /api/ai/chat/stream（fetch + JWT）
    CTL->>CTL: JwtAuthFilter 鉴权，解析 memberId
    CTL->>AG: streamChat(memberId, sessionId, query)

    AG->>AG: 配额校验（超配额直接返回提示）
    AG->>INT: classify(query)
    INT-->>AG: PRODUCT_RECOMMEND（允许工具调用）
    AG->>AG: 熔断检查（未打开则继续）

    AG->>REDIS: 读取对话历史 + 用户画像（预算/偏好）
    AG->>REDIS: 写入本轮 user 消息
    AG->>RAG: retrieve("3000元手机推荐")

    par 双路召回
        RAG->>PG: 向量相似度检索 Top12（HNSW 余弦）
    and
        RAG->>PG: BM25 全文检索 Top12（ts_rank_cd）
    end
    RAG->>RAG: RRF 融合重排，取 Top6（带 doc_code 溯源）
    RAG-->>AG: 命中片段 + 来源编号列表

    AG->>AG: 构建 System Prompt（角色+知识库+画像+反幻觉约束）
    AG->>LLM: 流式请求（注册 MallTools + MCP 工具）

    LLM->>TOOL: 自主判断调用 comparePrice("手机")
    TOOL->>SVC: 按关键词查商品价格（直连 ProductMapper）
    SVC-->>TOOL: 实时价格列表 JSON
    TOOL-->>LLM: 工具结果

    LLM->>TOOL: 调用 queryStock(productId) 确认库存
    TOOL->>SVC: 查库存（memberId 已绑定实例，防越权）
    SVC-->>TOOL: 库存数据
    TOOL-->>LLM: 工具结果

    loop 流式输出（打字机）
        LLM-->>AG: 增量文本 token
        AG-->>FE: SSE data 帧推送
    end

    LLM-->>AG: 最终 ChatResponse（含 token usage）
    AG->>REDIS: 写入 assistant 回复 + 更新预算画像（提取3000上限）
    AG->>AG: 记录 token 用量（个人日累计 + 全局，达阈值预警）
    AG-->>FE: SSE event=sources 帧（参考来源编号）
    FE-->>U: 渲染回答正文 + 来源溯源标签
```

---

## 四、面试高频问题 + 口述回答稿

### Q1：为什么选 PGVector 而不是 Milvus / Elasticsearch？你怎么做的向量库选型？
**口述稿：**
选型主要看三个维度：运维成本、检索场景、与现有栈的契合度。第一，Milvus 是独立的分布式向量数据库，需要单独部署一套集群，对我们这个内嵌商城的 Agent 来说太重了，而 PGVector 是 PostgreSQL 的插件，商城已经有 PG 基础，启用扩展即可，运维成本几乎为零。第二，我们的数据量是商品知识库级别的（十万级切片），PGVector 的 HNSW 索引在百万级以内召回延迟完全够⽤，QPS 也能撑住商城导购的并发，不需要 Milvus 的分布式扩展能力。第三，关键收益是混合检索：我用 BM25 关键词检索复用 PG 的 `tsvector` 全文索引，和向量相似度检索在同一个库、同一次连接里完成，再用 RRF 重排，省去了跨库聚合的网络开销和数据一致性问题。如果换 Milvus，BM25 还得再接一个 ES，架构就复杂了。所以选 PGVector 是「够用 + 省运维 + 混合检索一体化」的最优解。

### Q2：你的混合检索是怎么实现的？为什么用 RRF 重排而不是直接加权？
**口述稿：**
混合检索是双路召回：一路是 PGVector 的向量相似度检索，走 HNSW 余弦距离，擅长语义匹配，比如用户说「拍照清晰的手机」能召回「影像旗舰」；另一路是 BM25，我在 PG 的 vector_store 表加了 content_tsv 列和 GIN 索引，用 `plainto_tsquery` + `ts_rank_cd` 打分，擅长精确关键词，比如型号、SKU。两路各自召回 Top12，合并后用 RRF（Reciprocal Rank Fusion）重排取 Top6。

为什么用 RRF 而不是直接把相似度和 BM25 分数加权相加？因为两路的分数尺度完全不一样：向量相似度是 0~1 的余弦值，BM25 的 ts_rank 是另一个量纲，直接加权要做归一化，调参很麻烦，而且权重换个数据集就失效。RRF 只看排名不看分数，对每个文档算 Σ 1/(k+rank)，k 取 60，天然规避了尺度问题，效果稳定、零调参，这是工业界混合检索的标准做法。另外我做了降级：向量检索抛异常就自动切纯 BM25，BM25 也挂了就返回空让 Agent 走兜底，保证检索这一层不拖垮对话。

### Q3：RAG 怎么降低大模型幻觉？你做了哪些溯源设计？
**口述稿：**
我从三个层面控幻觉。第一是检索质量：混合检索保证召回到真正相关的知识片段，并且每个切片都带溯源元数据（doc_code 来源编号、doc_type、title、chunk_index），这些元数据随检索结果一起进 Prompt。第二是 Prompt 约束：System Prompt 里明确要求「涉及商品事实优先调用工具获取实时数据，引用知识库必须标注来源编号，资料里没有的如实说不知道，不要编造」，从指令层面约束模型。第三是回答可验证：流式输出结束后，我会单独推一个 sources 事件，把本次回答参考的来源编号列表回显给前端，前端展示「参考来源：PROD-1001、RULE-001」标签，用户可以点进去核对，运营也能据此判断回答是否可信。这套「检索带元数据 + Prompt 约束 + 前端溯源展示」形成了反幻觉闭环。

### Q4：Function Calling 的工具是怎么定义的？大模型怎么知道什么时候调哪个工具？
**口述稿：**
用 Spring AI 的 `@Tool` 注解把方法封装成工具，注解的 description 描述工具用途，参数用 `@ToolParam` 加描述，大模型就是靠这些描述来判断调用时机和填参的。比如 `queryStock` 描述成「查询指定商品的当前实时库存数量，参数为商品ID」，模型遇到「这个手机还有货吗」就会自动调它。我一共封了 6 个工具：查库存、查实时价格、查活动优惠、比价、查我的订单、查售后政策，每个工具直连商城原有的 Service/Mapper，返回 JSON 字符串，由模型组织成自然语言回答。

这里有个关键的安全设计：查「我的订单」这类工具需要用户身份，但我没有把 memberId 作为工具参数暴露给模型，因为模型可能被诱导伪造别人的 ID 越权查单。我的做法是每次请求新建一个 MallTools 实例，把当前登录的 memberId 通过构造器注入进去，工具方法签名里根本没有用户 ID 参数，模型看不到也传不了，从机制上杜绝越权。另外每个工具内部都 try-catch，工具异常不会中断对话，会返回友好提示让模型降级回答。

### Q5：为什么还要引入 MCP？直接用 @Tool 不够吗？MCP 在这里解决了什么问题？
**口述稿：**
@Tool 是直连，适合高频、需要用户身份的核心工具；MCP 解决的是「标准化接入与解耦」问题。场景是这样的：商城后续可能接物流查询、积分查询、会员等级等新业务服务，如果都用 @Tool 直连，每加一个服务就要改 Agent 编排代码、重新注册工具，耦合很重。我用 MCP 把商品搜索、活动列表这类公开能力以 `/mcp/sse` 标准化暴露成 MCP Server，Agent 作为 MCP Client 去连接，启动时自动发现工具，后续新增业务服务只要在 Server 端注册一个 `@Tool` 并暴露成 ToolCallbackProvider，Client 下次连接就自动拿到，Agent 核心代码一行不用改，这就是解耦。

同时 MCP 是开放协议，别的系统或 IDE 也能接这个 MCP Server 复用商城能力。稳定性上我做了降级：MCP Client 用 ObjectProvider 注入，连接失败或未就绪时返回空，Agent 自动只用直连 @Tool，对话不受影响。所以两者是互补的：直连保稳定和安全，MCP 保扩展和解耦。

### Q6：SSE 流式输出你是怎么做的？前端怎么接收？JWT 怎么带过去？
**口述稿：**
后端用 Spring MVC 的 SseEmitter，接口返回 `text/event-stream`，Agent 在后台线程订阅大模型的 Flux 流，每来一个增量 token 就 `emitter.send(data)` 推给前端，实现打字机效果；流结束后再推一个 `event=sources` 的帧带参考来源，最后 complete。

前端这里有个坑：浏览器原生的 EventSource 只支持 GET 请求，而且不能自定义请求头，没法带 JWT。我没有用 EventSource，而是用 `fetch` 发 POST 请求，从 `response.body` 拿 ReadableStream，用 reader 按块读取，手动解析 SSE 帧（按 `\n\n` 分割事件，解析 `event:` 和 `data:` 行），这样既能带 JSON body 又能在 header 里放 Authorization，完美复用商城现有的 JwtAuthFilter，不用为 SSE 单独开白名单或改鉴权链路。超时控制我在 Flux 上加了 timeout，LLM 超时就走兜底话术。

### Q7：多轮对话的上下文怎么管理的？怎么防止 token 无限膨胀？
**口述稿：**
会话上下文存 Redis。每个会员有多个会话，key 是 `mall:ai:session:{memberId}:{sessionId}`，存的是消息列表的 JSON。每轮对话我会把 user 和 assistant 两条消息都追加进去，并且用 LTRIM 只保留最近 N 轮（配置项 historyMaxRounds，默认 10 轮 = 20 条），超出的最早消息自动裁掉，同时刷新 TTL（默认 30 分钟），这样 token 用量可控，过期会话自动清理。

除了对话历史，我还存了用户画像和浏览记录：画像是 `mall:ai:profile:{memberId}`，存预算区间和品类偏好，TTL 7 天跨会话复用，比如用户说「预算3000元」，我用正则提取出来写进画像，后续推荐就会贴合这个预算；浏览记录存最近 20 个商品 ID，推荐时可以加权。所有 Redis 操作都包了 try-catch，Redis 故障时降级为单轮无状态对话，不阻断主流程。

### Q8：你的意图识别是怎么做的？为什么闲聊要单独分流？
**口述稿：**
意图识别用的是关键词规则分类器，把用户输入分成商品推荐、库存查询、价格咨询、订单咨询、售后咨询、闲聊、通用咨询七类，毫秒级、零 token 开销、可解释。闲聊单独分流的核心目的是省成本和避免误触发工具：如果不分流，用户说「你好」「谢谢」也会走 RAG 检索（调一次 Embedding 花钱）、还可能错误触发工具调用。闲聊分支我直接不让它注册工具、也不做检索，大模型纯闲聊回答，又快又省。规则分类的好处是快和稳，缺点是精度上限，我留了扩展点：如果后续要提升精度，可以把 classify() 的实现换成轻量 LLM 分类（qwen-turbo）或训一个小模型，对外接口不变，Agent 编排不用改。

### Q9：降级容错具体有哪些链路？token 成本怎么控？
**口述稿：**
降级是分层的，任何单点故障都不阻断对话。第一层是检索：向量检索异常自动降级纯 BM25，BM25 也挂就返回空，Agent 走无 RAG 纯工具或兜底。第二层是 LLM：我做了一个轻量熔断器，连续失败 5 次就打开熔断 30 秒，期间直接返回按意图差异化的兜底话术，避免雪崩式无效调用；单次调用用 Flux timeout 控制超时，超时或异常都 catch 后给兜底。第三层是 MCP：Client 连不上就降级直连工具。第四层是 Redis：会话读写失败降级单轮。

成本控制主要靠配额和用量监控：每个会员每天有 token 配额（默认 20 万），超配额直接拒绝服务防刷量；同时累计全局日用量，达到配额的 80% 记 warn 日志预警。每次对话结束我从 ChatResponse 的 metadata 里拿真实的 prompt/completion token 数记录，拿不到就用「中文长度/2」估算兜底，保证统计不丢。

### Q10：Agent 模块怎么和商城现有登录体系打通的？权限怎么区分？
**口述稿：**
完全复用，没有另搞一套。Agent 的 Controller 不加 `@NoLogin` 注解，所以请求会走商城现有的 JwtAuthFilter，从 Authorization 头解析 JWT、验签、查 Redis 黑名单，通过后 `SecurityUtils.getMemberId()` 就能拿到当前会员 ID。权限区分靠 userType：C 端会员调 `/chat`、`/usage/me` 这些接口，我用 `SecurityUtils.getMemberId()` 判空做会员校验；运营管理知识库 `/knowledge/**` 和全局用量 `/usage/global` 仅 admin 可用，我在 Controller 里用 `SecurityUtils.getUserType()` 判 admin，不是就抛 403。MCP Server 的 `/mcp/sse` 端点是同进程 Client 内部调用，我加进了 JwtAuthFilter 的白名单，不需要登录态，因为它只暴露公开的商品搜索能力，不涉及用户隐私。

### Q11：如果让你优化这个 Agent，你下一步会做什么？
**口述稿：**
几个方向。第一是检索质量：现在 BM25 用的是 PG 的 simple 分词器，中文按单字切分效果一般，下一步接 pg_jieba 或中文分词插件提升关键词召回；重排可以引入 cross-encoder 精排模型对 TopK 二次打分，进一步提升相关性。第二是工具调用的稳定性：现在工具异常靠模型自己降级，可以加工具结果的结构化校验和重试。第三是成本：对高频相似问题做缓存（问题 Embedding 相似度命中阈值直接返回缓存答案），减少 LLM 调用。第四是可观测性：把 token 用量、工具调用次数、检索命中率接到 Prometheus + Grafana 做大盘，现在只做了 Redis 累计和日志预警。第五是评测：建一套导购问答评测集，量化召回率和回答准确率，驱动迭代。

### Q12：文档切片你是怎么做的？为什么不直接用 Spring AI 的 TokenTextSplitter？
**口述稿：**
我自研了一个按字符切分的切片器，每片最大 500 字符、相邻片重叠 100 字符，切片带 chunkIndex。没有直接用 Spring AI 的 TokenTextSplitter，主要是中文场景下按 token 切分依赖分词器，不同模型 tokenizer 行为不一致，可控性差；按字符切分对中文更直观，重叠字符保证关键信息不被切断，chunkIndex 用于溯源定位原文位置。切片粒度是个权衡点：太小会割裂语义、召回碎片化，太大会稀释相关性、推高单条 prompt 的 token，500 字 + 20% 重叠是我在商品知识库上调出来的经验值。入库前会先按 docCode 删旧切片再写新的，保证重复入库不产生脏数据。
