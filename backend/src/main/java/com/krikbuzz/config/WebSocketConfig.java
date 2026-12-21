package com.krikbuzz.config;

import com.krikbuzz.websocket.MatchSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.*;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final MatchSocketHandler handler;
    private final String[] origins;

    public WebSocketConfig(MatchSocketHandler handler, @Value("${app.cors-origins}") String origins) {
        this.handler = handler;
        this.origins = java.util.Arrays.stream(origins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
    }

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r) {
        r.addHandler(handler, "/ws").setAllowedOrigins(origins);
    }
}
