package org.example.be_porfolio.DTO.Project;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ProjectRequest {
    private String title;
    private String slug;
    private String shortDescription;
    private String content;
    private String githubUrl;
    private String demoUrl;

    private Boolean hasMobileApp; // null: client cũ không gửi, giữ nguyên thông tin app đang có

    @Size(max = 255)
    @Pattern(regexp = "^$|^https://\\S+$", message = "Link App Store phải bắt đầu bằng https://")
    private String appStoreUrl;

    @Size(max = 255)
    @Pattern(regexp = "^$|^https://\\S+$", message = "Link Google Play phải bắt đầu bằng https://")
    private String googlePlayUrl;

    private String thumbnail;
    private boolean isPublished;
    private int sortOrder;

    private List<Long> techStackIds; // Danh sách ID công nghệ

    private List<ProjectMediaRequest> mediaList; // Danh sách ảnh/video demo
}
