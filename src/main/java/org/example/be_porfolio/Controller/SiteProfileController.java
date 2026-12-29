package org.example.be_porfolio.Controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.be_porfolio.DTO.Profile.SiteProfileDTO;
import org.example.be_porfolio.Service.SiteProfileService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class SiteProfileController {

    private final SiteProfileService service;

    @GetMapping
    public SiteProfileDTO get() {
        return service.get();
    }

    // PUT không nằm trong danh sách mở của SecurityConfig nên chỉ admin gọi được
    @PutMapping
    public SiteProfileDTO save(@Valid @RequestBody SiteProfileDTO dto) {
        return service.save(dto);
    }
}
