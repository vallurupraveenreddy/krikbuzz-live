package com.krikbuzz.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps the local sockets of THIS instance, grouped by match, and fans events out to them. */
@Component
public class WebSocketHub {
    private static final Logger log = LoggerFactory.getLogger(WebSocketHub.class);
    private final ConcurrentHashMap<String, Set<ClientSession>> byMatch = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;

    public WebSocketHub(ObjectMapper mapper) { this.mapper = mapper; }

    public void register(String matchId, ClientSession s) {
        byMatch.computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet()).add(s);
    }
    public void unregister(String matchId, ClientSession s) {
        Set<ClientSession> set = byMatch.get(matchId);
        if (set != null) set.remove(s);
    }
    public java.util.Map<String, Long> recoveryCursors() {
        java.util.Map<String, Long> cursors = new java.util.HashMap<>();

        byMatch.forEach((matchId, sessions) -> {
            for (ClientSession s : sessions) {
                if (s.isLive()) {
                    cursors.merge(matchId, s.getLastSent(), Math::min);
                }
            }
        });

        return cursors;
    }

    public int connectionCount() { return byMatch.values().stream().mapToInt(Set::size).sum(); }

    /** Called for every event coming from Redis (or locally if Redis is off). */
    public void dispatch(String json) {
        try {
            JsonNode n = mapper.readTree(json);
            String matchId = n.path("matchId").asText("demo");
            long seq = "ball".equals(n.path("type").asText()) ? n.path("seq").asLong(-1) : -1;
            Set<ClientSession> set = byMatch.get(matchId);
            if (set == null) return;
            for (ClientSession s : set) {
                try {
                    s.onEvent(seq, json);
                } catch (Exception e) {
                    unregister(matchId, s);
                    log.debug("Client delivery failed: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            log.warn("Could not dispatch event: {}", e.getMessage());
        }
    }
}
