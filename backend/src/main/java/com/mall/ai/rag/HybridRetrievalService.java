package com.mall.ai.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.ai.config.AiProperties;
import com.mall.ai.key.AiModelFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 混合检索服务
 * <p>
 * 召回策略：向量相似度检索 + BM25 关键词检索双路并行召回，再用 RRF 重排取 TopK。
 * <p>
 * 1. 向量检索：用「当前用户自己的 API Key」调用 Embedding，再在 PGVector 做 HNSW 余弦相似度检索；
 * 2. BM25 检索：复用 PG 全文索引 content_tsv，ts_rank_cd 打分，擅长精确关键词（型号、SKU）；
 * 3. RRF 重排：Reciprocal Rank Fusion，1/(k+rank) 累加，避免两路分数尺度不一致；
 * 4. 降级容错：用户未配置 Key 时跳过向量路只走 BM25；向量检索异常/超时也自动降级纯 BM25。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HybridRetrievalService {

    /** RRF 常数，经验值 60 */
    private static final int RRF_K = 60;

    /** 向量检索专用线程池：Embedding 调用可能长时间重试，靠超时丢弃，避免阻塞 SSE 请求线程 */
    private static final ExecutorService VECTOR_EXECUTOR = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ai-vector-search");
        t.setDaemon(true);
        return t;
    });

    private final AiModelFactory modelFactory;
    @Qualifier("pgVectorJdbcTemplate")
    private final JdbcTemplate pgJdbcTemplate;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;

    /**
     * 混合检索入口
     *
     * @param query  用户原始问题
     * @param apiKey 当前用户自己的 DashScope API Key，为空则跳过向量检索
     * @return 重排后的 TopK 命中结果（带溯源），可能为空
     */
    public List<RetrievalHit> retrieve(String query, String apiKey) {
        int candidates = aiProperties.getRecallCandidates();

        // 两路召回：向量（需用户 Key） + BM25，各自捕获异常互不影响
        List<RetrievalHit> vectorHits = StringUtils.hasText(apiKey)
                ? safeVectorSearch(query, apiKey, candidates) : List.of();
        List<RetrievalHit> bm25Hits = safeBm25Search(query, candidates);

        // 都没召回 → 返回空
        if (vectorHits.isEmpty() && bm25Hits.isEmpty()) {
            return List.of();
        }

        // RRF 融合重排
        Map<String, RetrievalHit> merged = new LinkedHashMap<>();
        for (int i = 0; i < vectorHits.size(); i++) {
            RetrievalHit hit = vectorHits.get(i);
            String key = uniqueKey(hit);
            RetrievalHit exist = merged.get(key);
            if (exist != null) {
                exist.setScore(exist.getScore() + 1.0 / (RRF_K + i + 1));
            } else {
                hit.setScore(1.0 / (RRF_K + i + 1));
                merged.put(key, hit);
            }
        }
        for (int i = 0; i < bm25Hits.size(); i++) {
            RetrievalHit hit = bm25Hits.get(i);
            String key = uniqueKey(hit);
            RetrievalHit exist = merged.get(key);
            if (exist != null) {
                exist.setScore(exist.getScore() + 1.0 / (RRF_K + i + 1));
            } else {
                hit.setScore(1.0 / (RRF_K + i + 1));
                merged.put(key, hit);
            }
        }

        // 取 TopK
        List<RetrievalHit> result = new ArrayList<>(merged.values());
        result.sort(Comparator.comparingDouble(RetrievalHit::getScore).reversed());
        return result.stream().limit(aiProperties.getTopK()).toList();
    }

    /**
     * 向量相似度检索：用用户自己的 Key 生成 query 向量，再查 PGVector
     * <p>
     * Embedding 服务异常（如 Key 失效）时 SDK 会长时间重试，因此用 Future 限时等待：
     * 超过 mall.ai.embedding-timeout-ms 直接放弃本次向量召回，保证对话响应不被拖慢。
     */
    private List<RetrievalHit> safeVectorSearch(String query, String apiKey, int topK) {
        long timeoutMs = aiProperties.getEmbeddingTimeoutMs();
        Future<List<RetrievalHit>> future = VECTOR_EXECUTOR.submit(() -> {
            float[] vector = modelFactory.embeddingModel(apiKey).embed(query);
            if (vector == null || vector.length == 0) {
                return List.of();
            }
            String vectorLiteral = toVectorLiteral(vector);
            String sql = "SELECT content, metadata, 1 - (embedding <=> ?::vector) AS score " +
                    "FROM vector_store ORDER BY embedding <=> ?::vector LIMIT ?";
            return pgJdbcTemplate.query(sql, (rs, rowNum) -> {
                RetrievalHit hit = new RetrievalHit();
                hit.setContent(rs.getString("content"));
                hit.setScore(rs.getDouble("score"));
                parseMetadata(rs.getString("metadata"), hit);
                return hit;
            }, vectorLiteral, vectorLiteral, topK);
        });
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.warn("向量检索超时（>{}ms），降级为纯 BM25 检索", timeoutMs);
            return List.of();
        } catch (Exception e) {
            log.warn("向量检索异常，降级为纯 BM25 检索：{}", e.getMessage());
            return List.of();
        }
    }

    /**
     * BM25 关键词检索：PG 全文索引，ts_rank_cd 打分
     * plainto_tsquery 自动把用户输入转成 tsquery（词间 AND），适配自然语言
     */
    private List<RetrievalHit> safeBm25Search(String query, int limit) {
        try {
            String sql = "SELECT content, metadata, " +
                    "ts_rank_cd(content_tsv, plainto_tsquery('simple', ?)) AS rank " +
                    "FROM vector_store " +
                    "WHERE content_tsv @@ plainto_tsquery('simple', ?) " +
                    "ORDER BY rank DESC LIMIT ?";
            return pgJdbcTemplate.query(sql, (rs, rowNum) -> {
                RetrievalHit hit = new RetrievalHit();
                hit.setContent(rs.getString("content"));
                hit.setScore(rs.getDouble("rank"));
                parseMetadata(rs.getString("metadata"), hit);
                return hit;
            }, query, query, limit);
        } catch (Exception e) {
            log.warn("BM25 检索异常：{}", e.getMessage());
            return List.of();
        }
    }

    private void parseMetadata(String metadataJson, RetrievalHit hit) {
        if (metadataJson == null) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(metadataJson);
            hit.setDocCode(text(node, KnowledgeIngestService.META_DOC_CODE));
            hit.setDocType(text(node, KnowledgeIngestService.META_DOC_TYPE));
            hit.setTitle(text(node, KnowledgeIngestService.META_TITLE));
            hit.setSource(text(node, KnowledgeIngestService.META_SOURCE));
            JsonNode idx = node.get(KnowledgeIngestService.META_CHUNK_INDEX);
            hit.setChunkIndex(idx != null && idx.isNumber() ? idx.intValue() : null);
        } catch (Exception e) {
            log.warn("解析 metadata 失败：{}", metadataJson);
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null ? null : v.asText();
    }

    private String uniqueKey(RetrievalHit hit) {
        String code = hit.getDocCode();
        return (code == null ? String.valueOf(hit.hashCode()) : code) + "#" + hit.getChunkIndex();
    }

    /** float[] → PGVector 字面量 [0.1,0.2,...] */
    private String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 8).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }
}
