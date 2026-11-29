package com.mall.ai.prompt;

import com.mall.ai.intent.Intent;
import com.mall.ai.rag.RetrievalHit;
import com.mall.ai.session.UserProfile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * System Prompt 构建器
 * <p>
 * 把「角色设定 + RAG 检索上下文 + 用户画像 + 溯源/反幻觉约束」拼成 system prompt，
 * 引导大模型基于知识库与工具结果回答，降低幻觉。
 */
@Component
public class AgentPromptBuilder {

    /**
     * @param hits     混合检索命中的知识片段（带溯源）
     * @param profile  用户画像（预算/品类偏好）
     * @param intent   本次意图
     */
    public String buildSystem(List<RetrievalHit> hits, UserProfile profile, Intent intent) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是「苏三商城」的智能导购助手，专业、热情、简洁。").append("\n");
        sb.append("你的能力：商品推荐、查库存、查价格、查优惠、比价、查订单、售后咨询。").append("\n\n");

        // 1. RAG 上下文
        if (hits != null && !hits.isEmpty()) {
            sb.append("【知识库参考】以下是检索到的相关资料，请优先依据这些资料回答，不确定的内容不要编造：").append("\n");
            for (int i = 0; i < hits.size(); i++) {
                RetrievalHit h = hits.get(i);
                sb.append(i + 1).append(". [来源:").append(h.getDocCode())
                        .append(" 《").append(h.getTitle() == null ? "" : h.getTitle()).append("》] ")
                        .append(h.getContent()).append("\n");
            }
            sb.append("\n");
        }

        // 2. 用户画像（个性化）
        if (profile != null) {
            boolean hasBudget = profile.getBudgetMin() != null || profile.getBudgetMax() != null;
            boolean hasPref = profile.getPreferredCategories() != null && !profile.getPreferredCategories().isEmpty();
            if (hasBudget || hasPref) {
                sb.append("【当前用户画像】");
                if (hasBudget) {
                    sb.append("预算区间 ").append(n(profile.getBudgetMin())).append("~").append(n(profile.getBudgetMax())).append("元；");
                }
                if (hasPref) {
                    sb.append("偏好品类 ").append(String.join("、", profile.getPreferredCategories())).append("；");
                }
                sb.append("推荐商品时请尽量贴合该画像。").append("\n\n");
            }
        }

        // 3. 行为约束（反幻觉 + 溯源）
        sb.append("【回答规则】").append("\n");
        sb.append("1. 涉及商品事实（库存/价格/规则）时，优先调用工具获取实时数据，不要凭记忆回答；").append("\n");
        sb.append("2. 引用知识库内容时，在句子末尾标注来源编号，如「[来源:PROD-1001]」；").append("\n");
        sb.append("3. 资料中没有的信息，如实告知不知道，不要编造；").append("\n");
        sb.append("4. 回答简洁，控制在 200 字以内，推荐商品时给出商品名与价格。");
        return sb.toString();
    }

    private String n(BigDecimal v) {
        return v == null ? "不限" : v.toPlainString();
    }
}
