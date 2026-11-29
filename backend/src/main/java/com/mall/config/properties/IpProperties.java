package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * IP 属地解析配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.ip")
public class IpProperties {

    /** 本地离线 IP 库路径 */
    private String xdbPath = "classpath:ip2region/ip2region.xdb";

    /** 淘宝公开 IP 接口 */
    private String taobaoUrl = "http://ip.taobao.com/service/getIpInfo.php";

    /** 外部接口超时时间（毫秒），超时直接降级，不阻塞主流程 */
    private int timeoutMs = 800;
}
