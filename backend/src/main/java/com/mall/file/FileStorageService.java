package com.mall.file;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.mall.common.exception.BusinessException;
import com.mall.config.properties.StorageProperties;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Date;

/**
 * 文件存储服务
 * 优先上传 MinIO；当 MinIO 不可用时自动降级到本地磁盘（并返回可访问 URL），保证上传功能始终可用
 */
@Slf4j
@Service
public class FileStorageService {

    private final StorageProperties properties;
    private final MinioClient minioClient;

    public FileStorageService(StorageProperties properties) {
        this.properties = properties;
        this.minioClient = MinioClient.builder()
                .endpoint(properties.getMinio().getEndpoint())
                .credentials(properties.getMinio().getAccessKey(), properties.getMinio().getSecretKey())
                .build();
    }

    public String upload(MultipartFile file, String dir) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BusinessException("仅支持上传图片文件");
        }
        String original = file.getOriginalFilename();
        String ext = StringUtils.getFilenameExtension(original);
        if (!StringUtils.hasText(ext)) {
            ext = "png";
        }
        String objectName = (StringUtils.hasText(dir) ? dir : "common") + "/"
                + DateUtil.format(new Date(), "yyyyMMdd") + "/" + IdUtil.fastSimpleUUID() + "." + ext.toLowerCase();

        if ("minio".equalsIgnoreCase(properties.getType())) {
            try {
                ensureBucket();
                try (InputStream inputStream = file.getInputStream()) {
                    minioClient.putObject(PutObjectArgs.builder()
                            .bucket(properties.getMinio().getBucket())
                            .object(objectName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(contentType)
                            .build());
                }
                return properties.getMinio().getEndpoint() + "/" + properties.getMinio().getBucket() + "/" + objectName;
            } catch (Exception e) {
                log.warn("MinIO 上传失败，自动降级为本地存储：{}", e.getMessage());
            }
        }
        return uploadToLocal(file, objectName);
    }

    private String uploadToLocal(MultipartFile file, String objectName) {
        try {
            Path basePath = Paths.get(properties.getLocal().getPath()).toAbsolutePath().normalize();
            Path target = basePath.resolve(objectName).normalize();
            if (!target.startsWith(basePath)) {
                throw new BusinessException("非法的文件路径");
            }
            Files.createDirectories(target.getParent());
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return properties.getLocal().getBaseUrl() + "/" + objectName;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("本地文件保存失败", e);
            throw new BusinessException("文件上传失败，请稍后重试");
        }
    }

    private void ensureBucket() throws Exception {
        String bucket = properties.getMinio().getBucket();
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{\"AWS\":[\"*\"]},"
                    + "\"Action\":[\"s3:GetObject\"],\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
        }
    }

    public String getLocalBasePath() {
        return FileUtil.normalize(properties.getLocal().getPath());
    }
}
