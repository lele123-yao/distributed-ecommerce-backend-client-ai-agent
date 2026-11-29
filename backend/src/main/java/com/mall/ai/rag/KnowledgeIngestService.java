package com.mall.ai.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.ai.key.AiModelFactory;
import com.mall.common.exception.BusinessException;
import com.mall.module.product.entity.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RAG 知识库入库服务
 * <p>
 * 职责：把商品详情 / 规格参数 / 用户评价 / 售后规则 / 活动文档等非结构化文本，
 * 切片 → 打溯源元数据 → 用「操作人自己的 API Key」Embedding 向量化 → 写入 PGVector。
 * <p>
 * BYOK：Embedding 一律使用调用方传入的 Key，平台额度零消耗；未配置 Key 不允许入库。
 * 溯源设计：每个切片的 metadata 都带 doc_code（来源编号）、doc_type、title、chunk_index，
 * 检索命中后可据此回显「来源：商品详情 PROD-1001」，降低大模型幻觉。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeIngestService {

    /** metadata 字段名常量，检索与溯源共用，避免硬编码拼写不一致 */
    public static final String META_DOC_CODE = "doc_code";
    public static final String META_DOC_TYPE = "doc_type";
    public static final String META_TITLE = "title";
    public static final String META_SOURCE = "source";
    public static final String META_CHUNK_INDEX = "chunk_index";

    private static final String INSERT_SQL =
            "INSERT INTO vector_store(id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)";

    private final AiModelFactory modelFactory;
    @Qualifier("pgVectorJdbcTemplate")
    private final JdbcTemplate pgJdbcTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 通用文本入库：运营后台上传文档 / 录入规则时调用
     *
     * @param docCode   来源编号，唯一，如 PROD-1001、RULE-001
     * @param type      文档类型
     * @param title     标题
     * @param content   正文（可长文本，内部自动切片）
     * @param sourceUrl 来源链接（可空）
     * @param apiKey    操作人自己的 DashScope API Key（用于 Embedding）
     * @return 切片数量
     */
    public int ingestText(String docCode, KnowledgeType type, String title,
                          String content, String sourceUrl, String apiKey) {
        // 1. 先清理该来源旧切片，保证重复入库不产生脏数据
        deleteByDocCode(docCode);
        // 2. 登记来源（幂等：已存在则更新）
        upsertKnowledgeDoc(docCode, type, title, sourceUrl);

        // 3. 切片 + 逐片向量化入库（Embedding 用操作人自己的 Key）
        List<DocumentChunker.Chunk> chunks = DocumentChunker.split(content, 500, 100);
        EmbeddingModel embeddingModel = modelFactory.embeddingModel(apiKey);
        try {
            for (DocumentChunker.Chunk chunk : chunks) {
                float[] vector = embeddingModel.embed(chunk.content());
                if (vector == null || vector.length == 0) {
                    throw new BusinessException(400, "Embedding 返回空向量");
                }
                Map<String, Object> metadata = new HashMap<>(8);
                metadata.put(META_DOC_CODE, docCode);
                metadata.put(META_DOC_TYPE, type.name());
                metadata.put(META_TITLE, title);
                metadata.put(META_SOURCE, sourceUrl == null ? "" : sourceUrl);
                metadata.put(META_CHUNK_INDEX, chunk.index());
                pgJdbcTemplate.update(INSERT_SQL, UUID.randomUUID().toString(), chunk.content(),
                        objectMapper.writeValueAsString(metadata), toVectorLiteral(vector));
            }
            log.info("知识库入库成功：docCode={}, type={}, 切片数={}", docCode, type, chunks.size());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 把模型侧真实错误（如 403 AccessDenied.Unpurchased）透传给前端，便于定位
            log.error("知识库入库失败：docCode={}", docCode, e);
            throw new BusinessException(400, "入库失败：" + e.getMessage());
        }
        return chunks.size();
    }

    /**
     * 商品同步入库：把商品表数据转成结构化文本，供 RAG 召回
     * 运营可触发「全量商品向量化」，商品上下架时也可单条同步
     */
    public int ingestProduct(Product product, String apiKey) {
        String docCode = "PROD-" + product.getId();
        StringBuilder content = new StringBuilder();
        content.append("商品名称：").append(product.getName()).append("\n");
        content.append("商品ID：").append(product.getId()).append("\n");
        content.append("分类：").append(product.getCategoryName()).append("\n");
        content.append("品牌：").append(product.getBrandName()).append("\n");
        content.append("价格：").append(product.getPrice()).append("元\n");
        content.append("库存：").append(product.getStock()).append("件\n");
        content.append("销量：").append(product.getSales()).append("\n");
        if (product.getDescription() != null) {
            content.append("详情描述：").append(product.getDescription());
        }
        return ingestText(docCode, KnowledgeType.PRODUCT_DETAIL,
                product.getName(), content.toString(), "/product/" + product.getId(), apiKey);
    }

    /**
     * 按来源编号删除全部切片（文档更新 / 下架时调用）
     */
    public void deleteByDocCode(String docCode) {
        // PG JSON 字段按属性删除：metadata->>'doc_code' = ?
        pgJdbcTemplate.update("DELETE FROM vector_store WHERE metadata->>'doc_code' = ?", docCode);
        pgJdbcTemplate.update("DELETE FROM knowledge_doc WHERE doc_code = ?", docCode);
        log.info("知识库删除来源：docCode={}", docCode);
    }

    /**
     * 登记 / 更新知识来源（用于溯源展示来源列表）
     */
    private void upsertKnowledgeDoc(String docCode, KnowledgeType type, String title, String sourceUrl) {
        pgJdbcTemplate.update(
                "INSERT INTO knowledge_doc(doc_code, doc_type, title, source_url) VALUES (?,?,?,?) " +
                        "ON CONFLICT (doc_code) DO UPDATE SET doc_type=EXCLUDED.doc_type, " +
                        "title=EXCLUDED.title, source_url=EXCLUDED.source_url",
                docCode, type.name(), title, sourceUrl);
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
