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

import java.util.Map;

@Slf4j
@Component
@Profile({"local", "demo"})
@Order(1)
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        for (Role role : Role.values()) {
            String email = role.name().toLowerCase() + "@taxprep.test";
            AppUser user = userRepository.findByEmail(email).orElseGet(() -> {
                AppUser created = new AppUser();
                created.setEmail(email);
                created.setPasswordHash(passwordEncoder.encode("Admin123!"));
                created.setRole(role);
                log.info("Seeded user {}", email);
                return created;
            });
            userRepository.save(user);
        }
        // Give the dev logins (and the demo's second preparer) a name if they were created before names existed
        NAMES.forEach((email, name) -> userRepository.findByEmail(email)
            .filter(u -> u.getFullName() == null)
            .ifPresent(u -> {
                u.setFullName(name);
                if (u.getRole() == Role.PREPARER && u.getCapacity() == null) {
                    u.setCapacity(25);
                }
                userRepository.save(u);
            }));
    }

    /** Made-up names for the dev logins (client logins have none). */
    private static final Map<String, String> NAMES = Map.of(
        "admin@taxprep.test", "Olivia Grant",
        "preparer@taxprep.test", "Sam Rivera",
        "preparer2@taxprep.test", "Jordan Lee",
        "reviewer@taxprep.test", "Priya Shah",
        "front_desk@taxprep.test", "Marcus Bell");
}