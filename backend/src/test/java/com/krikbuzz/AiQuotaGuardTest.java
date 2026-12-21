package com.krikbuzz;

import com.krikbuzz.ai.AiQuotaGuard;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiQuotaGuardTest {

    @Test
    void distributedQuotaAndCooldown() throws Exception {
        var factory = new LettuceConnectionFactory("localhost", 6379);
        factory.afterPropertiesSet();

        var real = new StringRedisTemplate(factory);
        var redis = mock(StringRedisTemplate.class);

        String prefix = "test:ai:" + UUID.randomUUID() + ":";

        when(redis.execute(
                any(org.springframework.data.redis.core.script.RedisScript.class),
                anyList(), any(Object[].class)))
            .thenAnswer(inv -> {
                var script = inv.getArgument(0,
                    org.springframework.data.redis.core.script.RedisScript.class);

                List<String> keys = inv.getArgument(1);

                Object[] args = java.util.Arrays.copyOfRange(
                    inv.getArguments(), 2, inv.getArguments().length);

                return real.execute(script,
                    keys.stream().map(k -> prefix + k).toList(),
                    args);
            });

        var a = new AiQuotaGuard(redis);
        var b = new AiQuotaGuard(redis);

        for (var guard : List.of(a, b)) {
            ReflectionTestUtils.setField(guard, "rpm", 8);
            ReflectionTestUtils.setField(guard, "rpd", 40);
            ReflectionTestUtils.setField(guard, "commentaryRpm", 3);
            ReflectionTestUtils.setField(guard, "commentaryRpd", 15);
        }

        var pool = Executors.newFixedThreadPool(10);

        try {
            List<Callable<Boolean>> jobs = IntStream.range(0, 20)
                .mapToObj(i -> (Callable<Boolean>)
                    () -> (i % 2 == 0 ? a : b).allow(true))
                .toList();

            int accepted = 0;

            for (var result : pool.invokeAll(jobs))
                if (result.get()) accepted++;

            assertEquals(3, accepted);
            System.out.println("PASS: Commentary limit 3/20");

            accepted = 0;

            for (int i = 0; i < 20; i++)
                if ((i % 2 == 0 ? a : b).allow(false))
                    accepted++;

            assertEquals(5, accepted);
            System.out.println("PASS: Total limit 8 requests");

            a.cooldown(10);

            assertFalse(b.allow(false));

            assertTrue(real.getExpire(
                prefix + "ai:cooldown") > 0);

            System.out.println("PASS: Shared cooldown");

        } finally {
            pool.shutdownNow();

            real.delete(List.of(
                prefix + "ai:quota:all",
                prefix + "ai:quota:commentary",
                prefix + "ai:cooldown"));

            factory.destroy();
        }
    }
}
