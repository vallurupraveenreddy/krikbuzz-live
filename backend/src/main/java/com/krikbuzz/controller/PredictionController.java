package com.krikbuzz.controller;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {
    private final PredictionService service;
    public PredictionController(PredictionService service) { this.service = service; }

    /** Any authenticated user can predict; the user id comes from the JWT. */
    @PostMapping("/predictions")
    public ResponseEntity<PredictionDto> predict(@AuthenticationPrincipal AuthUser u, @PathVariable String id,
                                                 @Valid @RequestBody PredictionRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submit(u, id, r));
    }

    @GetMapping("/predictions/mine")
    public List<PredictionDto> mine(@AuthenticationPrincipal AuthUser u, @PathVariable String id) { return service.mine(id, u.id()); }

    @GetMapping("/leaderboard")
    public Map<String, Object> leaderboard(@PathVariable String id) { return Map.of("leaderboard", service.leaderboard(id)); }
}
