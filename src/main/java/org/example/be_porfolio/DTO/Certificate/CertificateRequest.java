package org.example.be_porfolio.DTO.Certificate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CertificateRequest {
    @NotBlank(message = "Tên chứng chỉ không được để trống")
    @Size(max = 255)
    private String name;
    @Size(max = 255)
    private String organization;
    @Size(max = 255)
    private String issueDate;
    @Size(max = 255)
    private String expirationDate;
    @Size(max = 255)
    private String credentialUrl;
    @Size(max = 255)
    private String imageUrl;
}
