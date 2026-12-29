package org.example.be_porfolio.Service.Storage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.be_porfolio.DTO.Media.MediaUploadResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** Nhận file từ admin, xác định loại theo nội dung thật (không tin Content-Type client gửi) rồi lưu S3. */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaStorageService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ObjectStorage storage;

    public MediaUploadResponse upload(MultipartFile file, String folder) {
        if (!folder.matches("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*") || folder.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tên thư mục không hợp lệ");
        }
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File trống");
        }
        if (!storage.enabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình kho S3");
        }
        byte[] input;
        try {
            input = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không đọc được file");
        }

        if (startsWith(input, 0, "%PDF-")) {
            return store(folder, input, "pdf", "application/pdf", "image", null, null);
        }
        if (isMp4(input)) {
            return store(folder, input, "mp4", "video/mp4", "video", null, null);
        }
        if (startsWith(input, 4, "ftypqt")) {
            return store(folder, input, "mov", "video/quicktime", "video", null, null);
        }
        if (startsWith(input, 0, "\u001A\u0045\u00DF\u00A3")) {
            return store(folder, input, "webm", "video/webm", "video", null, null);
        }
        ImageProcessor.Result webp = ImageProcessor.toWebp(input);
        if (startsWith(input, 0, "GIF8")) {
            // Chuyển WebP sẽ mất hoạt ảnh nên giữ nguyên GIF; bước trên vẫn kiểm đây là ảnh thật
            return store(folder, input, "gif", "image/gif", "image", null, null);
        }
        return store(folder, webp.bytes(), "webp", "image/webp", "image", webp.width(), webp.height());
    }

    private MediaUploadResponse store(String folder, byte[] bytes, String ext, String contentType,
                                      String resourceType, Integer width, Integer height) {
        LocalDate today = LocalDate.now(ZONE);
        String key = "%s%s/%d/%02d/%s.%s".formatted(storage.imagesPrefix(), folder,
                today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        try {
            String url = storage.put(key, bytes, contentType);
            return new MediaUploadResponse(url, url, key, resourceType, ext, bytes.length, width, height);
        } catch (SdkException e) {
            log.error("Không ghi được {} lên S3", key, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Upload thất bại!");
        }
    }

    // HEIC và AVIF cũng mở đầu bằng "ftyp" nên phải kiểm nhãn của MP4
    private static boolean isMp4(byte[] b) {
        return startsWith(b, 4, "ftypiso") || startsWith(b, 4, "ftypmp4") || startsWith(b, 4, "ftypavc1")
                || startsWith(b, 4, "ftypM4V") || startsWith(b, 4, "ftypdash");
    }

    private static boolean startsWith(byte[] b, int offset, String magic) {
        byte[] m = magic.getBytes(StandardCharsets.ISO_8859_1);
        return b.length >= offset + m.length
                && java.util.Arrays.equals(b, offset, offset + m.length, m, 0, m.length);
    }
}
