package com.mall.common.constant;

/**
 * Redis Key 统一管理
 */
public final class RedisKeys {

    /** 登录态：mall:auth:token:{jti} -> userId，TTL 与 JWT 过期时间一致 */
    public static final String AUTH_TOKEN = "mall:auth:token:";

    /** 主动登出黑名单：mall:auth:blacklist:{jti} */
    public static final String AUTH_BLACKLIST = "mall:auth:blacklist:";

    /** 订单超时关单：mall:order:timeout:{orderNo}，依赖 Redis 过期事件 */
    public static final String ORDER_TIMEOUT = "mall:order:timeout:";

    /** 防重复提交锁：mall:lock:submit:{key} */
    public static final String REPEAT_SUBMIT = "mall:lock:submit:";

    /** 缓存重建互斥锁 */
    public static final String CACHE_REBUILD_LOCK = "mall:lock:cache:";

    /** 秒杀活动锁 */
    public static final String SECKILL_LOCK = "mall:lock:seckill:";

    /** Redis 过期事件监听频道 */
    public static final String EXPIRED_TOPIC = "__keyevent@0__:expired";

    // ==================== 智能导购 AI Agent ====================
    /** 会话对话历史：mall:ai:session:{memberId}:{sessionId} -> List<ChatMessage> JSON */
    public static final String AI_SESSION = "mall:ai:session:";
    /** 用户画像（预算偏好/品类偏好）：mall:ai:profile:{memberId} -> JSON */
    public static final String AI_PROFILE = "mall:ai:profile:";
    /** 用户浏览记录：mall:ai:browse:{memberId} -> List<Long> 商品ID */
    public static final String AI_BROWSE = "mall:ai:browse:";
    /** 每日 token 用量：mall:ai:usage:{memberId}:{yyyyMMdd} -> 累计 token 数 */
    public static final String AI_USAGE = "mall:ai:usage:";
    /** 全局 token 日累计（监控大盘）：mall:ai:usage:global:{yyyyMMdd} */
    public static final String AI_USAGE_GLOBAL = "mall:ai:usage:global:";
    /** 会话自增 ID 生成：mall:ai:session:seq:{memberId} */
    public static final String AI_SESSION_SEQ = "mall:ai:session:seq:";

    private RedisKeys() {
    }
}
