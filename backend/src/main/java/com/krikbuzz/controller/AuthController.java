package com.krikbuzz.controller;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.security.JwtService;
import com.krikbuzz.service.AuthService;
import com.krikbuzz.util.RedisSupport;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;
    private final JwtService jwt;
    private final RedisSupport store;

    public AuthController(AuthService auth, JwtService jwt, RedisSupport store) { this.auth = auth; this.jwt = jwt; this.store = store; }

    @PostMapping("/auth/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest r,
            jakarta.servlet.http.HttpServletRequest request) {
        checkLimit("signup", request.getRemoteAddr(), 5);
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.signup(r));
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest r,
            jakarta.servlet.http.HttpServletRequest request) {
        checkLimit("login", request.getRemoteAddr(), 10);
        return auth.login(r);
    }

    private void checkLimit(String action, String ip, int limit) {
        if (!store.allowSlidingWindow(
                "rl:auth:" + action + ":" + ip, limit, 60000)) {
            throw new com.krikbuzz.exception.ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many attempts. Please try again later.");
        }
    }

    /** Logout = put the token id on a denylist until it would have expired anyway. */
    @PostMapping("/auth/logout")
    public Map<String, String> logout(@AuthenticationPrincipal AuthUser u, @RequestHeader("Authorization") String header) {
        long ttl = jwt.remainingSeconds(header.substring(7));
        store.put("denylist:" + u.jti(), "1", (int) ttl);
        return Map.of("status", "logged out");
    }

    @GetMapping("/users/me")
    public UserDto me(@AuthenticationPrincipal AuthUser u) { return new UserDto(u.id(), u.name(), u.email(), u.role().name()); }
}
