package com.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 文件存储配置：优先 MinIO，异常时降级到本地磁盘，保证上传功能可用
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.storage")
public class StorageProperties {

    /** minio | local */
    private String type = "minio";

    private Minio minio = new Minio();
    private Local local = new Local();

    @Data
    public static class Minio {
        private String endpoint = "http://127.0.0.1:9000";
        private String accessKey = "minioadmin";
        private String secretKey = "minioadmin";
        private String bucket = "mall-images";
    }

    @Data
    public static class Local {
        private String path = "./uploads";
        private String baseUrl = "/uploads";
    }
}
