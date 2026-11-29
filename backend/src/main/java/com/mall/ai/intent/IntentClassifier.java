package com.mall.ai.intent;

import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 意图识别器
 * <p>
 * 采用「关键词规则」快速分类，零额外 token 开销、毫秒级、可解释；
 * 未命中规则时默认 GENERAL（通用咨询，允许工具调用）。
 * <p>
 * 扩展点：若规则精度不足，可替换为轻量 LLM 分类（qwen-turbo）或训练小模型，
 * 对外接口 classify() 保持不变，Agent 编排无需改动。
 * <p>
 * 关键约束：CHITCHAT（闲聊）不触发工具调用，避免「你好」「谢谢」也去查库存。
 */
@Component
public class IntentClassifier {

    public Intent classify(String query) {
        if (query == null) {
            return Intent.GENERAL;
        }
        String q = query.toLowerCase(Locale.ROOT);

        // 1. 闲聊优先判断（避免误触发工具）
        if (isChitchat(q)) {
            return Intent.CHITCHAT;
        }
        // 2. 订单 / 物流
        if (containsAny(q, "订单", "物流", "发货", "收货", "快递", "支付", "取消订单", "我的单")) {
            return Intent.ORDER_INQUIRY;
        }
        // 3. 售后
        if (containsAny(q, "退货", "退款", "换货", "保修", "售后", "质量问题", "坏了", "破损")) {
            return Intent.AFTER_SALE;
        }
        // 4. 库存
        if (containsAny(q, "库存", "有没有货", "现货", "缺货", "断货", "还有吗")) {
            return Intent.STOCK_QUERY;
        }
        // 5. 价格 / 比价
        if (containsAny(q, "多少钱", "价格", "便宜", "比价", "优惠", "降价", "折扣")) {
            return Intent.PRICE_QUERY;
        }
        // 6. 商品推荐
        if (containsAny(q, "推荐", "买什么", "哪个好", "性价比", "选哪", "帮忙挑")) {
            return Intent.PRODUCT_RECOMMEND;
        }
        return Intent.GENERAL;
    }

    private boolean isChitchat(String q) {
        // 纯问候 / 感谢 / 身份 / 无关话题，且不含商品咨询意图词
        boolean greet = containsAny(q, "你好", "在吗", "在不在", "嗨", "哈喽", "hi", "hello");
        boolean thanks = containsAny(q, "谢谢", "感谢", "多谢", "thanks");
        boolean bye = containsAny(q, "再见", "拜拜", "bye", "退出");
        boolean identity = containsAny(q, "你是谁", "你叫什么", "介绍一下你", "你能做什么");
        boolean offTopic = containsAny(q, "天气", "讲个笑话", "几点了", "新闻")
                && !containsAny(q, "推荐", "商品", "买", "价格", "订单");
        return (greet || thanks || bye || identity || offTopic)
                && !containsAny(q, "推荐", "商品", "买", "价格", "订单", "库存", "优惠", "退货");
    }

    private boolean containsAny(String q, String... words) {
        for (String w : words) {
            if (q.contains(w)) {
                return true;
            }
        }
        return false;
    }
}
