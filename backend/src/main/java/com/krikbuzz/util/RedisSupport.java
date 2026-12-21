package com.krikbuzz.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small helper over Redis used for rate limits, the JWT denylist and the simulator lock.
 * If Redis is disabled or down, it falls back to in-memory maps (single instance only),
 * so a Redis outage never takes the whole app down.
 */
@Component
public class RedisSupport {
    private static final Logger log = LoggerFactory.getLogger(RedisSupport.class);
    private final StringRedisTemplate redis;
    private final boolean enabled;
    private record Entry(String value, long expiresAt) { }
    private final ConcurrentHashMap<String, Entry> local = new ConcurrentHashMap<>();

    public RedisSupport(StringRedisTemplate redis, @Value("${app.redis-enabled}") boolean enabled) {
        this.redis = redis; this.enabled = enabled;
    }

    public boolean isEnabled() { return enabled; }

    private final ConcurrentHashMap<String, java.util.ArrayDeque<Long>>
        chatWindows = new ConcurrentHashMap<>();

    public boolean allowSlidingWindow(String key, int limit, int windowMs) {
        if (enabled) {
            try {
                String lua = """
                    local t = redis.call('TIME')
                    local now = tonumber(t[1]) * 1000
                        + math.floor(tonumber(t[2]) / 1000)
                    local window = tonumber(ARGV[1])
                    local limit = tonumber(ARGV[2])

                    redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now - window)

                    if redis.call('ZCARD', KEYS[1]) >= limit then
                        return 0
                    end

                    redis.call('ZADD', KEYS[1], now, ARGV[3])
                    redis.call('PEXPIRE', KEYS[1], window)
                    return 1
                    """;

                var script = new org.springframework.data.redis.core.script.DefaultRedisScript<>(
                    lua, Long.class);

                Long result = redis.execute(
                    script, java.util.List.of(key),
                    String.valueOf(windowMs),
                    String.valueOf(limit),
                    java.util.UUID.randomUUID().toString());

                return Long.valueOf(1L).equals(result);

            } catch (Exception e) {
                log.warn("Distributed rate limiter unavailable: {}", e.getMessage());
                throw new com.krikbuzz.exception.ApiException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Service temporarily unavailable. Please try again.");
            }
        }

        var queue = chatWindows.computeIfAbsent(
            key, k -> new java.util.ArrayDeque<>());

        synchronized (queue) {
            long now = System.currentTimeMillis();

            while (!queue.isEmpty() && queue.peekFirst() <= now - windowMs)
                queue.removeFirst();

            if (queue.size() >= limit) return false;

            queue.addLast(now);
            return true;
        }
    }


    /** Fixed-window counter: returns the count inside the current window. */
    public long incr(String key, int ttlSeconds) {
        if (enabled) {
            try {
                Long n = redis.opsForValue().increment(key);
                if (n != null && n == 1L) redis.expire(key, Duration.ofSeconds(ttlSeconds));
                if (n != null) return n;
            } catch (Exception e) { log.warn("Redis incr failed, using local fallback: {}", e.getMessage()); }
        }
        long now = System.currentTimeMillis();
        Entry e = local.compute(key, (k, old) -> old == null || old.expiresAt() < now
                ? new Entry("1", now + ttlSeconds * 1000L)
                : new Entry(String.valueOf(Long.parseLong(old.value()) + 1), old.expiresAt()));
        return Long.parseLong(e.value());
    }

    public void put(String key, String value, int ttlSeconds) {
        if (enabled) {
            try { redis.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds)); return; }
            catch (Exception e) {
                if (key.startsWith("denylist:")) {
                    throw new com.krikbuzz.exception.ApiException(
                        org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                        "Logout temporarily unavailable");
                }
                log.warn("Redis set failed: {}", e.getMessage());
            }
        }
        local.put(key, new Entry(value, System.currentTimeMillis() + ttlSeconds * 1000L));
    }

    public boolean exists(String key) {
        if (enabled) {
            try { return Boolean.TRUE.equals(redis.hasKey(key)); }
            catch (Exception e) {
                if (key.startsWith("denylist:")) return true;
                log.warn("Redis hasKey failed: {}", e.getMessage());
            }
        }
        Entry e = local.get(key);
        return e != null && e.expiresAt() > System.currentTimeMillis();
    }

    /** Distributed lock: true if this owner holds the lock (acquired or renewed). */
    public boolean acquireOrRenew(String key, String owner, int ttlSeconds) {
        if (!enabled) return true;

        try {
            String lua = """
                if redis.call('get', KEYS[1]) == ARGV[1] then
                    return redis.call('expire', KEYS[1], ARGV[2])
                end
                if redis.call('set', KEYS[1], ARGV[1], 'NX', 'EX', ARGV[2]) then
                    return 1
                end
                return 0
                """;

            var script = new org.springframework.data.redis.core.script.DefaultRedisScript<>(
                lua, Long.class);

            Long result = redis.execute(
                script, java.util.List.of(key),
                owner, String.valueOf(ttlSeconds));

            return Long.valueOf(1L).equals(result);
        } catch (Exception e) {
            log.warn("Redis lock unavailable; simulator paused: {}", e.getMessage());
            return false;
        }
    }
}
