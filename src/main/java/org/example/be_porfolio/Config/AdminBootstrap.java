package org.example.be_porfolio.Config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.be_porfolio.Entity.User;
import org.example.be_porfolio.Entity.UserRole;
import org.example.be_porfolio.Repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Tạo admin đầu tiên khi DB trống, vì /api/auth/register chỉ dành cho admin đã đăng nhập. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:}")
    private String username;
    @Value("${app.admin.email:}")
    private String email;
    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        if (!StringUtils.hasText(username) || !StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("Chưa có tài khoản admin. Đặt ADMIN_USERNAME, ADMIN_EMAIL, ADMIN_PASSWORD rồi khởi động lại.");
            return;
        }
        if (password.length() < 12) {
            throw new IllegalStateException("ADMIN_PASSWORD phải có ít nhất 12 ký tự");
        }
        userRepository.save(User.builder()
                .username(username)
                .email(email)
                .fullName(username)
                .password(passwordEncoder.encode(password))
                .role(UserRole.ADMIN)
                .build());
        log.info("Đã tạo tài khoản admin đầu tiên. Nên xoá ADMIN_PASSWORD khỏi biến môi trường.");
    }
}
