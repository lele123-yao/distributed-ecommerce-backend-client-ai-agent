package com.mall.ai.dto;

import com.mall.ai.rag.KnowledgeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 知识库文档入库请求（运营后台调用）
 */
@Data
public class KnowledgeIngestRequest {

    @NotBlank(message = "来源编号不能为空")
    private String docCode;

    @NotNull(message = "文档类型不能为空")
    private KnowledgeType type;

    private String title;

    @NotBlank(message = "文档内容不能为空")
    private String content;

    private String sourceUrl;
}
