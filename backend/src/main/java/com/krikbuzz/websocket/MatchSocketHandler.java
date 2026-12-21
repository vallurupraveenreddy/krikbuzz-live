package com.krikbuzz.websocket;

import com.krikbuzz.service.BallService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.List;

/** Endpoint: /ws?matchId=demo&since=0 . See ClientSession for the replay algorithm. */
@Component
public class MatchSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(MatchSocketHandler.class);
    private final WebSocketHub hub;
    private final BallService balls;

    public MatchSocketHandler(WebSocketHub hub, BallService balls) { this.hub = hub; this.balls = balls; }

    @Override
    public void afterConnectionEstablished(WebSocketSession raw) {
        var params = UriComponentsBuilder.fromUri(raw.getUri()).build().getQueryParams();
        String matchId = params.getFirst("matchId") == null ? "demo" : params.getFirst("matchId");
        long since = 0;
        try { since = Long.parseLong(params.getFirst("since")); } catch (Exception ignored) { }

        // Decorator makes concurrent sends safe and drops slow clients instead of blocking everyone.
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(raw, 5000, 512 * 1024);
        ClientSession cs = new ClientSession(json -> {
            try { safe.sendMessage(new TextMessage(json)); }
            catch (Exception e) {
                closeQuietly(raw);
                throw new IllegalStateException("WebSocket send failed", e);
            }
        }, since);
        cs.setRecovery(() -> {
            try {
                cs.replay(balls.missedSince(matchId, cs.getLastSent()));
                if (cs.hasGap()) {
                    throw new IllegalStateException("Unresolved sequence gap");
                }
            } catch (Exception e) {
                closeQuietly(raw);
                throw new IllegalStateException("Replay recovery failed", e);
            }
        });

        raw.getAttributes().put("cs", cs);
        raw.getAttributes().put("matchId", matchId);

        hub.register(matchId, cs);                         // 1. start BUFFERING live events
        List<ClientSession.Pending> missed = balls.missedSince(matchId, since);   // 2. read DB
        cs.replay(missed);                                 //    send missed balls in order
        cs.goLive();                                       // 3. drain buffer (dedupe by seq), go live
    }

    @Override
    public void afterConnectionClosed(WebSocketSession s, CloseStatus status) {
        Object cs = s.getAttributes().get("cs");
        if (cs instanceof ClientSession c) hub.unregister((String) s.getAttributes().get("matchId"), c);
    }

    @Override
    public void handleTransportError(WebSocketSession s, Throwable t) {
        log.debug("WS transport error: {}", t.getMessage());
        closeQuietly(s);
    }

    private void closeQuietly(WebSocketSession s) { try { s.close(); } catch (Exception ignored) { } }
}
