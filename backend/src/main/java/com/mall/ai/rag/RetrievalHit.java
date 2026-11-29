package com.mall.ai.rag;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 检索命中结果（带溯源）
 * 供 Agent 拼进 Prompt，并把来源编号回显给用户
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetrievalHit {

    /** 切片文本内容 */
    private String content;
    /** 来源编号，如 PROD-1001 / RULE-001 */
    private String docCode;
    /** 文档类型：商品详情 / 售后规则 ... */
    private String docType;
    /** 标题 */
    private String title;
    /** 来源链接 */
    private String source;
    /** 切片序号 */
    private Integer chunkIndex;
    /** 重排后的融合得分（越高越相关） */
    private double score;
}
