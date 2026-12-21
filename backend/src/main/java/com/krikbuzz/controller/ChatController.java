package com.krikbuzz.controller;

import com.krikbuzz.dto.Dtos.*;
import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {
    private final ChatService chat;
    public ChatController(ChatService chat) { this.chat = chat; }

    @PostMapping
    public ResponseEntity<ChatDto> send(@AuthenticationPrincipal AuthUser u, @PathVariable String id, @Valid @RequestBody ChatRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chat.send(u, id, r.message()));
    }

    @GetMapping
    public Map<String, Object> history(@PathVariable String id) { return Map.of("messages", chat.history(id)); }
}
