package com.mall.ai.intent;

import lombok.Getter;

/**
 * 用户意图分类
 * CHITCHAT（闲聊）分支不触发任何工具调用，直接由大模型闲聊回答，节省 token 与工具开销
 */
@Getter
public enum Intent {

    PRODUCT_RECOMMEND("商品推荐", true),
    STOCK_QUERY("库存查询", true),
    PRICE_QUERY("价格咨询", true),
    ORDER_INQUIRY("订单咨询", true),
    AFTER_SALE("售后咨询", true),
    CHITCHAT("闲聊", false),
    GENERAL("通用咨询", true);

    private final String desc;
    /** 是否允许触发工具调用 */
    private final boolean toolAllowed;

    Intent(String desc, boolean toolAllowed) {
        this.desc = desc;
        this.toolAllowed = toolAllowed;
    }
}
