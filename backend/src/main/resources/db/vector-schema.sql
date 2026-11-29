-- =====================================================================
-- 智能导购 AI Agent 向量库初始化脚本（PostgreSQL + PGVector）
-- 独立数据库 mall_vector，与业务 MySQL 库完全隔离
-- 执行：psql -U postgres -d mall_vector -f vector-schema.sql
-- 也可由 PgVectorStore.initializeSchema=true 自动建 vector_store 表，
-- 本脚本额外创建 BM25 全文检索所需的 tsvector 列与索引。
-- =====================================================================

-- 1. 启用扩展：vector（向量）、hstore、uuid-ossp（PgVectorStore 依赖）
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. 向量存储主表（Spring AI PgVectorStore 默认表结构）
--    embedding 维度 1024 对应通义 text-embedding-v3，调整模型需重建该字段
CREATE TABLE IF NOT EXISTS vector_store (
    id          uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
    content     text,
    metadata    json,
    embedding   vector(1024)
);

-- HNSW 余弦距离索引，加速向量相似度检索
CREATE INDEX IF NOT EXISTS vector_store_embedding_idx
    ON vector_store USING hnsw (embedding vector_cosine_ops);

-- 3. BM25 关键词检索：在 content 上维护 tsvector 列 + GIN 索引
--    用 simple 分词器适配中文（中文按单字切分，可替换为 pg_jieba 等中文插件）
ALTER TABLE vector_store ADD COLUMN IF NOT EXISTS content_tsv tsvector;

CREATE INDEX IF NOT EXISTS vector_store_tsv_idx
    ON vector_store USING gin (content_tsv);

-- 写入/更新 content 时自动同步 tsvector（触发器）
CREATE OR REPLACE FUNCTION vector_store_tsv_update() RETURNS trigger AS $$
BEGIN
    NEW.content_tsv := to_tsvector('simple', coalesce(NEW.content, ''));
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_vector_store_tsv ON vector_store;
CREATE TRIGGER trg_vector_store_tsv
    BEFORE INSERT OR UPDATE OF content ON vector_store
    FOR EACH ROW EXECUTE FUNCTION vector_store_tsv_update();

-- 4. 知识库文档源表：记录文档来源，用于回答溯源（来源编号 doc_id）
CREATE TABLE IF NOT EXISTS knowledge_doc (
    id          bigserial PRIMARY KEY,
    doc_code    varchar(64) NOT NULL UNIQUE,   -- 来源编号，如 PROD-1001 / RULE-001
    doc_type    varchar(32) NOT NULL,           -- 商品详情/规格参数/用户评价/售后规则/活动文档
    title       varchar(255),
    source_url  varchar(512),
    create_time timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_knowledge_doc_type ON knowledge_doc(doc_type);
