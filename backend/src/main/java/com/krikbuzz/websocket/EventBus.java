package com.krikbuzz.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.config.RedisConfig;
import com.krikbuzz.util.RedisSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * ONE broadcast path: with Redis on, events go publisher -> Redis -> every instance's hub (including our own).
 * Only if Redis fails do we dispatch locally, so a Redis outage never stops local clients.
 */
@Component
public class EventBus {
    private static final Logger log = LoggerFactory.getLogger(EventBus.class);
    private final StringRedisTemplate redis;
    private final RedisSupport support;
    private final WebSocketHub hub;
    private final ObjectMapper mapper;

    public EventBus(StringRedisTemplate redis, RedisSupport support, WebSocketHub hub, ObjectMapper mapper) {
        this.redis = redis; this.support = support; this.hub = hub; this.mapper = mapper;
    }

    public void publish(Object event) {
        String json;
        try { json = event instanceof String s ? s : mapper.writeValueAsString(event); }
        catch (Exception e) { log.error("Cannot serialise event", e); return; }
        if (support.isEnabled()) {
            try { redis.convertAndSend(RedisConfig.CHANNEL, json); return; }
            catch (Exception e) { log.warn("Redis publish failed, broadcasting locally: {}", e.getMessage()); }
        }
        hub.dispatch(json);
    }

    /** Run only after the DB transaction commits, so clients never see a ball that is not stored. */
    public void afterCommit(Runnable r) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { r.run(); }
            });
        } else r.run();
    }
}
