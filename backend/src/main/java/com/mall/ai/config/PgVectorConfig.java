package com.mall.ai.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * PGVector 向量库配置
 * <p>
 * 关键点：商城主数据源是 MySQL（运营库 + ShardingSphere 订单分库），
 * 向量库必须使用独立的 PostgreSQL 数据源，因此：
 * 1. 启动类排除了 PgVectorStoreAutoConfiguration，避免它误用 MySQL 主库；
 * 2. 这里手动声明一个 @Primary 之外的独立 DataSource + JdbcTemplate；
 * 3. 用 PgVectorStore.builder 手动构建 VectorStore，注入给 RAG 检索模块。
 * <p>
 * BM25 关键词检索同样复用该 JdbcTemplate（vector_store.content_tsv 全文索引），
 * 使向量召回与关键词召回在同一 PG 库内完成，降低网络开销。
 */
@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class PgVectorConfig {

    /**
     * 向量库独立数据源（HikariCP），不标注 @Primary，避免影响业务 MySQL 数据源
     */
    @Bean("pgVectorDataSource")
    public DataSource pgVectorDataSource(AiProperties aiProperties) {
        AiProperties.Pg pg = aiProperties.getPg();
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(pg.getUrl());
        ds.setUsername(pg.getUsername());
        ds.setPassword(pg.getPassword());
        ds.setMaximumPoolSize(pg.getMaximumPoolSize());
        ds.setDriverClassName("org.postgresql.Driver");
        // 向量库连接失败不影响商城主流程，由降级容错兜底
        ds.setConnectionTimeout(5000);
        return ds;
    }

    /**
     * 向量库专用 JdbcTemplate：PgVectorStore 写入 / 相似度检索 + BM25 全文检索共用
     */
    @Bean("pgVectorJdbcTemplate")
    public JdbcTemplate pgVectorJdbcTemplate(@Qualifier("pgVectorDataSource") DataSource pgVectorDataSource) {
        return new JdbcTemplate(pgVectorDataSource);
    }

    /**
     * 构建 PgVectorStore
     * - dimensions 与 text-embedding-v3 的 1024 维对齐
     * - distanceType 余弦距离（embedding 未归一化时余弦更稳定）
     * - indexType HNSW（近似最近邻，查询性能优于 IVFFlat，无需训练）
     * - initializeSchema 自动建表 / 建扩展（首次启动），生产可关闭改手动执行 SQL
     */
    @Bean
    public VectorStore vectorStore(@Qualifier("pgVectorJdbcTemplate") JdbcTemplate pgVectorJdbcTemplate,
                                   EmbeddingModel embeddingModel,
                                   AiProperties aiProperties) {
        return PgVectorStore.builder(pgVectorJdbcTemplate, embeddingModel)
                .dimensions(aiProperties.getEmbeddingDimensions())
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(aiProperties.getPg().isInitializeSchema())
                .schemaName("public")
                .vectorTableName("vector_store")
                .build();
    }
}
