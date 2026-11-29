package com.mall.ai.session;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 会话中的单条消息
 * role: user / assistant / system
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMsg implements Serializable {

    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";
    public static final String ROLE_SYSTEM = "system";

    private String role;
    private String content;
}
