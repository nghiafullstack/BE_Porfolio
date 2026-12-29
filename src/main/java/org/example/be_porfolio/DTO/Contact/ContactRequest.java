package org.example.be_porfolio.DTO.Contact;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ContactRequest {
    @NotBlank @Size(max = 255)
    private String fullName;
    @NotBlank @Email @Size(max = 255)
    private String email;
    @Size(max = 255)
    private String subject;
    @NotBlank @Size(max = 5000)
    private String message;
}
