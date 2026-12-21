
package com.krikbuzz.controller;

import com.krikbuzz.security.AuthUser;
import com.krikbuzz.service.WicketPushService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/push")
public class PushController {
    private final WicketPushService push;

    public PushController(WicketPushService push) { this.push = push; }

    public record Subscription(String endpoint, Map<String,String> keys) {}

    @GetMapping("/key")
    public Map<String,Object> key() {
        return Map.of("enabled", push.configured(), "publicKey", push.publicKey());
    }

    @PostMapping("/subscribe")
    public Map<String,String> subscribe(@AuthenticationPrincipal AuthUser user,
        @RequestBody Subscription s) {
        push.subscribe(user.id(), s.endpoint(),
            s.keys() == null ? null : s.keys().get("p256dh"),
            s.keys() == null ? null : s.keys().get("auth"));
        return Map.of("status", "subscribed");
    }

    @DeleteMapping("/subscribe")
    public Map<String,String> unsubscribe(@AuthenticationPrincipal AuthUser user,
        @RequestBody Map<String,String> body) {
        push.unsubscribe(user.id(), body.get("endpoint"));
        return Map.of("status", "unsubscribed");
    }
}
