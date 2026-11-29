package com.mall.ai.key;

import com.mall.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 用户自带 API Key（BYOK）处理
 * <p>
 * 安全设计：服务端**不持久化**任何用户的 Key。
 * 1. Key 只保存在用户浏览器本地，每次请求通过请求头 {@link #HEADER} 临时传给后端；
 * 2. 后端仅在当前请求的内存中使用，用完即弃，不写 Redis、不落库、不记日志；
 * 3. 因此后续翻查服务器数据也无法还原用户 Key，管理员只能通过“主动改代码/抓包”才可能截获，
 *    这属于任何代调用架构都无法彻底消除的信任边界；配合受限额度 Key 可进一步降低风险。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserApiKeyService {

    /** 前端每次请求携带 Key 的请求头 */
    public static final String HEADER = "X-Api-Key";

    private final AiModelFactory modelFactory;

    /** 取用 Key，未携带时抛出业务异常，调用方无需再判空 */
    public String requireKey(String apiKey) {
        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(400, "请先在 AI 面板填写你自己的 DashScope API Key");
        }
        return apiKey.trim();
    }

    /** 试调一次 Embedding 校验 Key 是否可用（用用户自己的 Key，不消耗平台额度，也不保存） */
    public void verify(String apiKey) {
        String key = apiKey == null ? "" : apiKey.trim();
        if (!key.startsWith("sk-") || key.length() < 10) {
            throw new BusinessException(400, "API Key 格式不正确，应以 sk- 开头");
        }
        try {
            modelFactory.embeddingModel(key).embed("ping");
        } catch (Exception e) {
            throw new BusinessException(400, "API Key 校验失败，请确认 Key 有效：" + e.getMessage());
        }
    }

    /** 前端展示用掩码：sk-****abcd */
    public String mask(String rawKey) {
        if (!StringUtils.hasText(rawKey)) {
            return "";
        }
        String key = rawKey.trim();
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, Math.min(3, key.length())) + "****" + key.substring(key.length() - 4);
    }
}
