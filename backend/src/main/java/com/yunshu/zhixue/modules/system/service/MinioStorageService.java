package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * MinIO 对象存储（A-F01 图片上传，04 §2.10）：
 * 类型按文件头魔数判定 + 大小 ≤5MB + 宽高 ≤1024×1024（软校验，服务端不裁剪）；
 * 对象键按天分目录、文件名 UUID，用户不可控路径；直链含桶名段 {@code /files/{bucket}/{key}}。
 */
@Slf4j
@Service
public class MinioStorageService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION = 1024;
    private static final ZoneId STORAGE_ZONE = ZoneId.of("Asia/Shanghai");

    private final String endpoint;
    private final String accessKey;
    private final String secretKey;
    private final String bucket;
    private MinioClient minioClient;

    public MinioStorageService(@Value("${minio.endpoint}") String endpoint,
                               @Value("${minio.access-key}") String accessKey,
                               @Value("${minio.secret-key}") String secretKey,
                               @Value("${minio.bucket}") String bucket) {
        this.endpoint = endpoint;
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.bucket = bucket;
    }

    @PostConstruct
    void init() {
        minioClient = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }

    /** A-F01 上传图片，返回直链 {@code /files/{bucket}/{yyyy/MM/dd}/{uuid}.{ext}} */
    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BizException(ErrorCode.INVALID_FILE, "文件大小不能超过 5MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "文件读取失败");
        }

        String extension = detectImageExtension(bytes);
        validateDimensions(bytes);

        String datePath = LocalDate.now(STORAGE_ZONE).toString().replace("-", "/");
        String objectKey = datePath + "/" + UUID.randomUUID() + "." + extension;
        String contentType = "image/png".equals(extension) ? "image/png" : "image/jpeg";

        try {
            ensureBucketExists();
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception e) {
            log.error("MinIO 上传失败：bucket={} key={}", bucket, objectKey, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件上传失败，请稍后重试");
        }
        return "/files/" + bucket + "/" + objectKey;
    }

    /** 魔数判定：PNG(89504E47) / JPG(FFD8FF)，其余 10008 */
    private String detectImageExtension(byte[] bytes) {
        if (bytes.length >= 4
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
            return "png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        throw new BizException(ErrorCode.INVALID_FILE, "仅支持 JPG/PNG 图片");
    }

    /** 宽高上限软校验（04 §2.10：≤1024×1024，不做等尺寸校验） */
    private void validateDimensions(byte[] bytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                throw new BizException(ErrorCode.INVALID_FILE, "图片解析失败，请更换文件");
            }
            if (image.getWidth() > MAX_DIMENSION || image.getHeight() > MAX_DIMENSION) {
                throw new BizException(ErrorCode.INVALID_FILE, "图片尺寸不能超过 1024×1024");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INVALID_FILE, "图片解析失败，请更换文件");
        }
    }

    /** 桶不存在则创建并开放匿名只读（与 deploy minio-init 口径一致，幂等） */
    private void ensureBucketExists() throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        try {
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                    .bucket(bucket)
                    .config("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
                            + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
                            + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}")
                    .build());
        } catch (Exception e) {
            // 桶策略已存在或权限受限时不影响上传（deploy minio-init 已配置）
            log.warn("桶匿名读策略设置失败（可忽略）：{}", e.getMessage());
        }
    }
}
