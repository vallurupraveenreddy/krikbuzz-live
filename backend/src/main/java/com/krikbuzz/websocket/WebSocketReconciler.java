package com.krikbuzz.websocket;

import com.krikbuzz.service.BallService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WebSocketReconciler {

    private static final Logger log =
            LoggerFactory.getLogger(WebSocketReconciler.class);

    private final WebSocketHub hub;
    private final BallService balls;
    private final ObjectMapper mapper;

    public WebSocketReconciler(
            WebSocketHub hub,
            BallService balls,
            ObjectMapper mapper) {
        this.hub = hub;
        this.balls = balls;
        this.mapper = mapper;
    }

    @Scheduled(fixedDelay = 500, initialDelay = 1000)
    public void reconcile() {
        hub.recoveryCursors().forEach((matchId, cursor) -> {
            try {
                var missed = balls.since(matchId, cursor, 500);

                for (var ball : missed) {
                    hub.dispatch(mapper.writeValueAsString(ball));
                }
            } catch (Exception e) {
                log.warn("Reconciliation failed for {}: {}",
                        matchId, e.getMessage());
            }
        });
    }
}
