package org.example.be_porfolio.Service.Storage;

import java.net.URI;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Ghi đối tượng lên kho tương thích S3 (FPT Cloud dùng đường dẫn kiểu path-style). Chuyển từ fitcoach-be.
 * Chưa cấu hình thì {@link #enabled()} false và mọi lệnh ghi bị từ chối ở tầng trên.
 */
@Component
public class ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(ObjectStorage.class);

    private final StorageProperties props;
    private final S3Client client;

    public ObjectStorage(StorageProperties props) {
        this.props = props;
        this.client = props.configured() ? S3Client.builder()
                .endpointOverride(URI.create(props.endpoint()))
                .region(Region.of(props.region() == null || props.region().isBlank() ? "us-east-1" : props.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.accessKey(), props.secretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                // Kho tương thích S3 (FPT) không nhận checksum CRC kiểu mới của AWS SDK (trả 400): chỉ gửi khi bắt buộc.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .httpClient(UrlConnectionHttpClient.builder().connectionTimeout(Duration.ofSeconds(5))
                        .socketTimeout(Duration.ofSeconds(20)).build())
                .build() : null;
        if (client == null) {
            log.warn("Chưa cấu hình kho ảnh S3 (S3_ENDPOINT, S3_BUCKET, S3_ACCESS_KEY, S3_SECRET_KEY): /api/media/upload trả 503");
        }
    }

    public boolean enabled() {
        return client != null;
    }

    /** @return URL công khai của file */
    public String put(String key, byte[] bytes, String contentType) {
        requireOwned(key);
        client.putObject(PutObjectRequest.builder().bucket(props.bucket()).key(key).contentType(contentType)
                        .cacheControl("public, max-age=31536000, immutable").acl(ObjectCannedACL.PUBLIC_READ).build(),
                RequestBody.fromBytes(bytes));
        return props.urlOf(key);
    }

    public String imagesPrefix() {
        return props.imagesPrefix();
    }

    /** Bucket dùng chung nhiều dự án: chặn mọi lệnh ghi ra ngoài thư mục của dự án này. */
    private void requireOwned(String key) {
        if (!props.ownsKey(key)) {
            throw new IllegalArgumentException("Khóa " + key + " nằm ngoài thư mục của dự án");
        }
    }
}
