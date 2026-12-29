package org.example.be_porfolio.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.be_porfolio.DTO.Media.MediaUploadResponse;
import org.example.be_porfolio.Service.Storage.MediaStorageService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
@Tag(name = "Media", description = "Quản lý Upload ảnh/video cho dự án ERP")
public class MediaController {

    private final MediaStorageService mediaStorageService;

    // Thêm consumes để Swagger hiện nút chọn file
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload file lên S3 FPT Cloud", description = "Dùng để upload ảnh screenshot hoặc video demo dự án")
    public ResponseEntity<MediaUploadResponse> uploadFile(
            @RequestPart("file") MultipartFile file, // Dùng @RequestPart cho file nhị phân
            @RequestParam(value = "folder", defaultValue = "projects") String folder) {

        return ResponseEntity.ok(mediaStorageService.upload(file, folder));
    }
}