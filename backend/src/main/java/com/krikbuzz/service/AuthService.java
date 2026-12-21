package com.krikbuzz.service;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users; this.encoder = encoder; this.jwt = jwt;
    }

    public AuthResponse signup(SignupRequest r) {
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmail(email)) throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        User u = new User();
        u.setName(r.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(Role.FAN);                       // public signup can NEVER create an admin
        try { users.saveAndFlush(u); }
        catch (DataIntegrityViolationException e) { throw new ApiException(HttpStatus.CONFLICT, "Email already registered"); }
        return new AuthResponse(jwt.create(u), toDto(u));
    }

    public AuthResponse login(LoginRequest r) {
        User u = users.findByEmail(r.email().trim().toLowerCase())
                .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return new AuthResponse(jwt.create(u), toDto(u));
    }

    public static UserDto toDto(User u) { return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name()); }
}
