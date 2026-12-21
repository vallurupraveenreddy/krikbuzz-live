package com.krikbuzz.config;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.util.Locale;

@Component
public class AdminSeeder implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email, password;
    private final boolean rotate;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder,
        @Value("${app.admin-email}") String email,
        @Value("${app.admin-password}") String password,
        @Value("${ADMIN_ROTATE_PASSWORD:false}") boolean rotate) {
        this.users = users;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
        this.rotate = rotate;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.length() < 8) return;

        String address = email.trim().toLowerCase(Locale.ROOT);
        var existing = users.findByEmail(address);

        if (existing.isPresent()) {
            User admin = existing.get();
            if (rotate && admin.getRole() == Role.ADMIN
                && !encoder.matches(password, admin.getPasswordHash())) {
                admin.setPasswordHash(encoder.encode(password));
                users.saveAndFlush(admin);
                System.out.println("Administrator password rotated successfully");
            }
            return;
        }

        User admin = new User();
        admin.setName("Admin");
        admin.setEmail(address);
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole(Role.ADMIN);
        users.saveAndFlush(admin);
    }
}
