package com.krikbuzz.simulator;

import com.krikbuzz.util.RedisSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.UUID;

/**
 * Always-on demo match. Starts with the app, needs no browser.
 * A Redis lock makes only one instance the "leader" (cheap, avoids useless contention).
 * Correctness does NOT depend on it: SimulatorService locks the match row in MySQL anyway.
 */
@Component
public class MatchSimulator {
    private static final Logger log = LoggerFactory.getLogger(MatchSimulator.class);
    private final SimulatorService service;
    private final RedisSupport lock;
    private final boolean enabled;
    private final String instanceId = UUID.randomUUID().toString();

    public MatchSimulator(SimulatorService service, RedisSupport lock, @Value("${app.simulator.enabled}") boolean enabled) {
        this.service = service; this.lock = lock; this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.simulator.tick-ms}", initialDelay = 5000)
    public void tick() {
        if (!enabled) return;
        try {
            if (!lock.acquireOrRenew("lock:simulator:" + SimulatorService.MATCH_ID, instanceId, 15)) return;
            service.step();
        } catch (Exception e) {
            log.error("Simulator tick failed (will retry): {}", e.getMessage());
        }
    }
}
