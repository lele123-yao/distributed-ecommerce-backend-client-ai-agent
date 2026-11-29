package com.mall.ai.rag;

import lombok.Getter;

/**
 * 知识库文档类型
 * 回答溯源时，来源编号前缀与该类型对应（如 PROD-1001、RULE-001）
 */
@Getter
public enum KnowledgeType {

    PRODUCT_DETAIL("商品详情"),
    PRODUCT_SPEC("规格参数"),
    PRODUCT_REVIEW("用户评价"),
    AFTER_SALE_RULE("售后规则"),
    PROMOTION_DOC("活动文档");

    private final String desc;

    KnowledgeType(String desc) {
        this.desc = desc;
    }
}
