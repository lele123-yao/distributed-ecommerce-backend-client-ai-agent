package com.mall.ai.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档切片器
 * <p>
 * 不直接依赖 Spring AI 的 TokenTextSplitter，自研按字符切分：
 * 1. 中文场景按字符切分比按 token 更可控（避免分词器差异）；
 * 2. 相邻切片保留 overlap 重叠字符，防止关键信息被切断；
 * 3. 切片结果携带 chunkIndex，供溯源定位原文位置。
 * <p>
 * 面试点：切片粒度直接影响召回质量——太小会割裂语义，太大会稀释相关性并推高 token。
 */
public final class DocumentChunker {

    private DocumentChunker() {
    }

    /**
     * @param text     原始文本
     * @param maxSize  每片最大字符数
     * @param overlap  相邻片重叠字符数
     */
    public static List<Chunk> split(String text, int maxSize, int overlap) {
        List<Chunk> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return chunks;
        }
        if (maxSize <= 0) {
            maxSize = 500;
        }
        if (overlap < 0 || overlap >= maxSize) {
            overlap = Math.max(0, maxSize / 5);
        }
        int len = text.length();
        int start = 0;
        int index = 0;
        while (start < len) {
            int end = Math.min(start + maxSize, len);
            chunks.add(new Chunk(text.substring(start, end), index++));
            if (end >= len) {
                break;
            }
            // 下一片起点回退 overlap，保留上下文衔接
            start = end - overlap;
        }
        return chunks;
    }

    /**
     * 切片结果：内容 + 片序号（溯源用）
     */
    public record Chunk(String content, int index) {
    }
}
