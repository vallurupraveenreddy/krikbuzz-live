package com.krikbuzz.controller;

import com.krikbuzz.repository.*;
import com.krikbuzz.websocket.WebSocketHub;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/** ADMIN-only overview for the admin dashboard (enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository users;
    private final BallRepository balls;
    private final PredictionRepository predictions;
    private final ChatRepository chats;
    private final WebSocketHub hub;

    public AdminController(UserRepository users, BallRepository balls, PredictionRepository predictions, ChatRepository chats, WebSocketHub hub) {
        this.users = users; this.balls = balls; this.predictions = predictions; this.chats = chats; this.hub = hub;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        return Map.of("users", users.count(), "balls", balls.count(), "predictions", predictions.count(),
                "chatMessages", chats.count(), "wsConnectionsOnThisInstance", hub.connectionCount());
    }
}
