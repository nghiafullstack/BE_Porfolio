package org.example.be_porfolio.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Thông tin hiển thị của chủ trang. Bảng này chỉ có đúng một dòng. */
@Entity
@Table(name = "site_profile")
@Getter
@Setter
@NoArgsConstructor
public class SiteProfile {

    public static final Long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(name = "portrait_url", length = 500)
    private String portraitUrl;
}
