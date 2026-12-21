package com.krikbuzz.ai;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;
import java.util.UUID;

@Component
public class AiQuotaGuard {

    private final StringRedisTemplate redis;

    @Value("${app.ai.rpm:8}")
    private int rpm;

    @Value("${app.ai.rpd:80}")
    private int rpd;

    @Value("${app.ai.commentary-rpm:3}")
    private int commentaryRpm;

    @Value("${app.ai.commentary-rpd:30}")
    private int commentaryRpd;

    public AiQuotaGuard(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean allow(boolean commentary) {
        String lua = """
            if redis.call('EXISTS', KEYS[3]) == 1 then
                return 0
            end

            local t = redis.call('TIME')
            local now = tonumber(t[1]) * 1000
                + math.floor(tonumber(t[2]) / 1000)

            local minute = now - 60000
            local day = now - 86400000

            redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', day)
            redis.call('ZREMRANGEBYSCORE', KEYS[2], '-inf', day)

            if redis.call('ZCARD', KEYS[1]) >= tonumber(ARGV[2])
                or redis.call('ZCOUNT', KEYS[1], minute, '+inf')
                >= tonumber(ARGV[1]) then
                return 0
            end

            if ARGV[5] == '1' then
                if redis.call('ZCARD', KEYS[2]) >= tonumber(ARGV[4])
                    or redis.call('ZCOUNT', KEYS[2], minute, '+inf')
                    >= tonumber(ARGV[3]) then
                    return 0
                end

                redis.call('ZADD', KEYS[2], now, ARGV[6])
                redis.call('EXPIRE', KEYS[2], 86400)
            end

            redis.call('ZADD', KEYS[1], now, ARGV[6])
            redis.call('EXPIRE', KEYS[1], 86400)
            return 1
            """;

        try {
            Long result = redis.execute(
                new DefaultRedisScript<>(lua, Long.class),
                List.of("ai:quota:all",
                        "ai:quota:commentary",
                        "ai:cooldown"),
                String.valueOf(rpm),
                String.valueOf(rpd),
                String.valueOf(commentaryRpm),
                String.valueOf(commentaryRpd),
                commentary ? "1" : "0",
                UUID.randomUUID().toString());

            return Long.valueOf(1L).equals(result);

        } catch (Exception e) {
            return false;
        }
    }

    public void cooldown(long seconds) {
        String lua = """
            local ttl = redis.call('TTL', KEYS[1])
            local delay = tonumber(ARGV[1])

            if ttl < delay then
                redis.call('SET', KEYS[1], '1', 'EX', delay)
            end
            return 1
            """;

        try {
            redis.execute(
                new DefaultRedisScript<>(lua, Long.class),
                List.of("ai:cooldown"),
                String.valueOf(Math.max(1, seconds)));
        } catch (Exception ignored) {
        }
    }
}
