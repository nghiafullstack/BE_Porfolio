package org.example.be_porfolio.DTO.Media;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Giữ tên field của Cloudinary (secure_url, public_id...) để web portfolio và trang admin không phải sửa. */
public record MediaUploadResponse(
        String url,
        @JsonProperty("secure_url") String secureUrl,
        @JsonProperty("public_id") String publicId,
        @JsonProperty("resource_type") String resourceType,
        String format,
        long bytes,
        Integer width,
        Integer height) {
}
