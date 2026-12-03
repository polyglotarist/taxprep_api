package com.taxprep.api.config;

import com.taxprep.api.entity.AppUser;
import com.taxprep.api.enums.Role;
import com.taxprep.api.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("local")
@Order(1)
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        for (Role role : Role.values()) {
            String email = role.name().toLowerCase() + "@taxprep.test";
            if (!userRepository.existsByEmail(email)) {
                AppUser user = new AppUser();
                user.setEmail(email);
                user.setPasswordHash(passwordEncoder.encode("Admin123!"));
                user.setRole(role);
                userRepository.save(user);
                log.info("Seeded user {}", email);
            }
        }
    }
}