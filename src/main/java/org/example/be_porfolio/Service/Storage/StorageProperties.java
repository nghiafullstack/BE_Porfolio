package org.example.be_porfolio.Service.Storage;

import java.util.regex.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình kho S3 ({@code app.storage.*}, đọc từ biến S3_* trong .env, cùng tên biến với fitcoach-be).
 * Bucket dùng chung nhiều dự án: mỗi dự án một thư mục riêng ({@code project_folder}, mặc định {@code portfolio}),
 * ảnh của dự án này nằm dưới {@code images/portfolio/...}.
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String endpoint, String region, String bucket, String accessKey, String secretKey,
                                String publicBaseUrl, String projectFolder) {

    public static final String DEFAULT_PROJECT_FOLDER = "portfolio";
    private static final Pattern FOLDER = Pattern.compile("^[a-z0-9][a-z0-9-]{0,62}$");

    public StorageProperties {
        projectFolder = projectFolder == null || projectFolder.isBlank() ? DEFAULT_PROJECT_FOLDER : projectFolder.trim();
        if (!FOLDER.matcher(projectFolder).matches()) {
            throw new IllegalArgumentException("S3_FOLDER chỉ gồm chữ thường, số, gạch ngang (tối đa 63 ký tự)");
        }
    }

    /** Thư mục ảnh của dự án: {@code images/<project>/}. */
    public String imagesPrefix() {
        return "images/" + projectFolder + "/";
    }

    /** Khóa có nằm trong thư mục của dự án này không; ngoài thư mục thì không bao giờ ghi, xóa. */
    public boolean ownsKey(String key) {
        return key != null && !key.contains("..") && key.startsWith(imagesPrefix());
    }

    public boolean configured() {
        return notBlank(endpoint) && notBlank(bucket) && notBlank(accessKey) && notBlank(secretKey);
    }

    /** URL công khai của một đối tượng: theo {@code public_base_url} nếu có, không thì endpoint/bucket/key. */
    public String urlOf(String key) {
        String base = notBlank(publicBaseUrl) ? publicBaseUrl : trimSlash(endpoint) + "/" + bucket;
        return trimSlash(base) + "/" + key;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
