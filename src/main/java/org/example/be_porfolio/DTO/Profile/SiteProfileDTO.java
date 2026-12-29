package org.example.be_porfolio.DTO.Profile;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** portraitUrl null hoặc rỗng nghĩa là trang chủ không hiện ảnh chân dung. */
public record SiteProfileDTO(
        @Size(max = 500, message = "Đường dẫn ảnh quá dài")
        @Pattern(regexp = "^$|^https://\\S+$", message = "Đường dẫn ảnh phải bắt đầu bằng https://")
        String portraitUrl
) {
}
