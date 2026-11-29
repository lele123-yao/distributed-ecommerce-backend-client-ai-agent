package com.mall.ai.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 对话请求
 * sessionId 为空时后端自动创建新会话
 */
@Data
public class ChatRequest {

    /** 会话 ID（可空，空则新建） */
    private String sessionId;

    @NotBlank(message = "请输入您的问题")
    private String query;
}
