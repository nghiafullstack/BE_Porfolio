package org.example.be_porfolio.Service;

import lombok.RequiredArgsConstructor;
import org.example.be_porfolio.DTO.Profile.SiteProfileDTO;
import org.example.be_porfolio.Entity.SiteProfile;
import org.example.be_porfolio.Repository.SiteProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SiteProfileService {

    private final SiteProfileRepository repository;

    @Transactional(readOnly = true)
    public SiteProfileDTO get() {
        return new SiteProfileDTO(repository.findById(SiteProfile.SINGLETON_ID)
                .map(SiteProfile::getPortraitUrl)
                .orElse(null));
    }

    @Transactional
    public SiteProfileDTO save(SiteProfileDTO dto) {
        SiteProfile profile = repository.findById(SiteProfile.SINGLETON_ID).orElseGet(SiteProfile::new);
        String url = dto.portraitUrl();
        profile.setPortraitUrl(url == null || url.isBlank() ? null : url);
        return new SiteProfileDTO(repository.save(profile).getPortraitUrl());
    }
}
