package com.krikbuzz.config;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Admin is created only from ADMIN_EMAIL / ADMIN_PASSWORD environment variables. */
@Component
public class AdminSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email, password;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder,
                       @Value("${app.admin-email}") String email, @Value("${app.admin-password}") String password) {
        this.users = users; this.encoder = encoder; this.email = email; this.password = password;
    }

    @Override public void run(ApplicationArguments args) {
        if (email.isBlank() || password.length() < 8) { log.info("No admin seeded (set ADMIN_EMAIL and ADMIN_PASSWORD)"); return; }
        if (users.existsByEmail(email.toLowerCase())) return;

        User a = new User();
        a.setName("Admin"); a.setEmail(email.toLowerCase()); a.setPasswordHash(encoder.encode(password)); a.setRole(Role.ADMIN);
        users.save(a);
        log.info("Admin account seeded: {}", email);
    }
}
