package com.mall.ai.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Sentinel 规则配置
 * <p>
 * 两层防护：
 * 1. 接口层 aiChat：QPS 快速失败，防止对话接口被瞬时打爆；
 * 2. 模型层 llmChat：异常比例熔断，LLM 故障时 30 秒内直接短路走兜底话术。
 * <p>
 * 规则目前加载在内存中，重启即恢复默认；生产可接 Nacos / 本地文件持久化。
 */
@Slf4j
@Configuration
public class SentinelRulesConfig {

    /** 对话接口资源名 */
    public static final String RES_AI_CHAT = "aiChat";
    /** LLM 调用资源名 */
    public static final String RES_LLM_CHAT = "llmChat";

    /** 对话接口 QPS 上限，默认 10 */
    @Value("${mall.ai.chat-qps:10}")
    private double chatQps;

    /** 异常比例阈值，默认 0.5（50%） */
    @Value("${mall.ai.degrade-exception-ratio:0.5}")
    private double degradeExceptionRatio;

    @PostConstruct
    public void loadRules() {
        // 接口限流：超出 QPS 直接快速失败，由 Controller 返回友好提示
        FlowRule flow = new FlowRule(RES_AI_CHAT);
        flow.setGrade(RuleConstant.FLOW_GRADE_QPS);
        flow.setCount(chatQps);
        flow.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        FlowRuleManager.loadRules(List.of(flow));

        // 模型熔断：统计窗口 10s，最少 5 次调用，异常比例超阈值后熔断 30s
        DegradeRule degrade = new DegradeRule(RES_LLM_CHAT);
        degrade.setGrade(RuleConstant.DEGRADE_GRADE_EXCEPTION_RATIO);
        degrade.setCount(degradeExceptionRatio);
        degrade.setTimeWindow(30);
        degrade.setMinRequestAmount(5);
        degrade.setStatIntervalMs(10_000);
        DegradeRuleManager.loadRules(List.of(degrade));

        log.info("Sentinel 规则已加载：{} QPS={}，{} 异常比例阈值={} 熔断30s",
                RES_AI_CHAT, chatQps, RES_LLM_CHAT, degradeExceptionRatio);
    }
}
