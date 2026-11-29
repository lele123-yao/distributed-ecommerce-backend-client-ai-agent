package com.mall.ai.session;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户画像：从对话中提取的预算与品类偏好，用于个性化推荐
 * 持久化到 Redis，跨会话复用
 */
@Data
public class UserProfile implements Serializable {

    /** 预算下限（元） */
    private BigDecimal budgetMin;
    /** 预算上限（元） */
    private BigDecimal budgetMax;
    /** 偏好品类 */
    private List<String> preferredCategories = new ArrayList<>();
    /** 最近一次识别的意图 */
    private String lastIntent;
}
