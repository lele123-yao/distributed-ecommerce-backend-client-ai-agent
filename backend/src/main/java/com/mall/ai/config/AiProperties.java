package com.mall.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 智能导购 AI Agent 配置
 * 所有调优项集中在此，便于面试讲解与线上调参
 */
@Data
@ConfigurationProperties(prefix = "mall.ai")
public class AiProperties {

    /** Agent 总开关：关闭后所有对话接口返回兜底话术，便于故障隔离 */
    private boolean enabled = true;

    /** 对话模型（通义千问） */
    private String chatModel = "qwen3.7-plus";

    /** Embedding 模型 */
    private String embeddingModel = "text-embedding-v3";

    /** Embedding 维度，须与 PGVector 表字段维度一致 */
    private int embeddingDimensions = 1024;

    /**
     * DashScope 服务地址（仅域名，不含 /api/v1）
     * <p>
     * sk-ws- 开头的业务空间级 Key 必须走空间专属域名，否则调用会返回
     * AccessDenied.Unpurchased（模型已授权但被判定无权限）。留空则用官方默认域名。
     */
    private String dashscopeBaseUrl;

    /** 混合检索召回条数（向量 + BM25 各自召回后合并重排取 TopK） */
    private int topK = 6;

    /** 单次召回路数：向量召回 / BM25 召回各取的候选数 */
    private int recallCandidates = 12;

    /** 向量相似度权重（与 bm25Weight 配合，重排时融合打分） */
    private double vectorWeight = 0.6;

    /** BM25 关键词权重 */
    private double bm25Weight = 0.4;

    /** 会话上下文在 Redis 的 TTL（分钟） */
    private int sessionTtlMinutes = 30;

    /** 单会话最多保留的对话轮数（用户+助手算一轮），超出截断最早的，控制 token */
    private int historyMaxRounds = 10;

    /** LLM 调用超时（毫秒），超时触发降级 */
    private long llmTimeoutMs = 15000;

    /** Embedding 调用超时（毫秒） */
    private long embeddingTimeoutMs = 8000;

    /** 单会员每日 token 配额，超出后拒绝并提示 */
    private long dailyTokenQuota = 200000;

    /** 配额预警阈值比例（0~1），达到后记录预警日志 */
    private double quotaWarnRatio = 0.8;

    /** 大模型不可用时的兜底话术 */
    private String fallbackMsg = "抱歉，AI 导购暂时开小差了，您可以稍后再问，或直接浏览商品列表~";

    /** 向量库 PG 独立数据源配置 */
    private Pg pg = new Pg();

    @Data
    public static class Pg {
        private String url = "jdbc:postgresql://127.0.0.1:5432/mall_vector";
        private String username = "postgres";
        private String password = "postgres";
        /** 启动时是否自动建表 / 建扩展 */
        private boolean initializeSchema = true;
        private int maximumPoolSize = 8;
    }
}
