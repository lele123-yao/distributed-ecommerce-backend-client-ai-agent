package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RSA 密钥配置（用于登录密码传输加密）
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.rsa")
public class RsaProperties {

    /** PKCS#8 私钥 Base64 */
    private String privateKey;

    /** X.509 公钥 Base64 */
    private String publicKey;
}
