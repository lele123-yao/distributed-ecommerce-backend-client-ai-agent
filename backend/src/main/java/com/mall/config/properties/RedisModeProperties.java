package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Redis 部署模式配置：支持单机与哨兵模式切换
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.redis")
public class RedisModeProperties {

    /** standalone 单机 | sentinel 哨兵 */
    private String mode = "standalone";

    private Sentinel sentinel = new Sentinel();

    @Data
    public static class Sentinel {
        private String master = "mymaster";
        private List<String> nodes = new ArrayList<>();
    }
}
