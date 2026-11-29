package com.mall.module.auth.service;

import cn.hutool.core.util.CharsetUtil;
import cn.hutool.crypto.asymmetric.KeyType;
import cn.hutool.crypto.asymmetric.RSA;
import com.mall.common.exception.BusinessException;
import com.mall.config.properties.RsaProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * RSA 加解密：前端 JSEncrypt 使用公钥加密密码，后端私钥解密
 */
@Slf4j
@Component
public class RsaService {

    private final RSA rsa;
    private final String publicKeyPem;

    public RsaService(RsaProperties rsaProperties) {
        this.rsa = new RSA(rsaProperties.getPrivateKey(), rsaProperties.getPublicKey());
        // 将 Base64 公钥按 64 字符换行，拼装成标准 PEM 格式返回给前端 JSEncrypt
        String key = rsaProperties.getPublicKey();
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < key.length(); i += 64) {
            body.append(key, i, Math.min(key.length(), i + 64)).append('\n');
        }
        this.publicKeyPem = "-----BEGIN PUBLIC KEY-----\n" + body.toString().trim() + "\n-----END PUBLIC KEY-----";
    }

    public String decrypt(String encrypted) {
        try {
            return rsa.decryptStr(encrypted, KeyType.PrivateKey, CharsetUtil.CHARSET_UTF_8);
        } catch (Exception e) {
            log.warn("RSA 解密失败: {}", e.getMessage());
            throw new BusinessException("密码解密失败，请刷新登录页后重试");
        }
    }

    public String getPublicKeyPem() {
        return publicKeyPem;
    }
}
