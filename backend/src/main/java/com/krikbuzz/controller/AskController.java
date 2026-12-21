package com.krikbuzz.controller;

import com.krikbuzz.ai.AskService;
import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.util.RedisSupport;
import com.krikbuzz.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class AskController {
    private final AskService ask;
    private final RedisSupport limiter;

    public AskController(AskService ask, RedisSupport limiter) { this.ask = ask; this.limiter = limiter; }

    @PostMapping("/api/matches/{id}/ask")
    public AskResponse ask(@PathVariable String id, @Valid @RequestBody AskRequest r, HttpServletRequest http) {
        // Public endpoint, so protect the AI quota: 10 questions per minute per client address
        if (!limiter.allowSlidingWindow("rl:ask:" + http.getRemoteAddr(), 10, 60000))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many questions, try again in a minute");
        return new AskResponse(ask.ask(id, r.question().trim()));
    }
}
