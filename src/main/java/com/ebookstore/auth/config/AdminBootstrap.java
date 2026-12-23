package com.ebookstore.auth.config;

import com.ebookstore.auth.constant.RoleName;
import com.ebookstore.auth.entity.Role;
import com.ebookstore.auth.entity.User;
import com.ebookstore.auth.repository.RoleRepository;
import com.ebookstore.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:}")
    private String username;

    @Value("${app.admin.email:}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            return;
        }

        if (userRepository.existsByUsername(username.trim())
                || userRepository.existsByEmail(email.trim().toLowerCase())) {
            return;
        }

        Role adminRole = roleRepository.findByName(RoleName.ADMIN)
                .orElseThrow(() ->
                        new IllegalStateException("ADMIN role is not configured"));

        User admin = User.createAdmin(
                username,
                email,
                passwordEncoder.encode(password),
                adminRole
        );

        userRepository.save(admin);
    }
}
