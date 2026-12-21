package com.krikbuzz.config;

import com.krikbuzz.websocket.WebSocketHub;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import java.nio.charset.StandardCharsets;

/** Every instance subscribes to one channel; messages are handed to its local WebSocket hub. */
@Configuration
@ConditionalOnProperty(name = "app.redis-enabled", havingValue = "true")
public class RedisConfig {
    public static final String CHANNEL = "krikbuzz:events";

    @Bean
    RedisMessageListenerContainer redisListener(RedisConnectionFactory cf, WebSocketHub hub) {
        RedisMessageListenerContainer c = new RedisMessageListenerContainer();
        c.setConnectionFactory(cf);
        c.setRecoveryInterval(3000L);          // keeps retrying if Redis drops
        c.addMessageListener(
                (msg, pattern) -> hub.dispatch(
                        new String(msg.getBody(), StandardCharsets.UTF_8)),
                new ChannelTopic(CHANNEL));
        return c;
    }
}
