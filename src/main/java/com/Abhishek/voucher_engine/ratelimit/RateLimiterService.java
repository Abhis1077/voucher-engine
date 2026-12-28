package com.Abhishek.voucher_engine.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class RateLimiterService {

    private static final String TOKEN_BUCKET_LUA = """
            local key = KEYS[1]
            local capacity = tonumber(ARGV[1])
            local refill_rate = tonumber(ARGV[2])
            local now = tonumber(ARGV[3])
            local requested = tonumber(ARGV[4])

            local data = redis.call('HMGET', key, 'tokens', 'last_refill')
            local tokens = tonumber(data[1])
            local last_refill = tonumber(data[2])

            if tokens == nil then
                tokens = capacity
                last_refill = now
            end

            local elapsed = math.max(0, now - last_refill)
            tokens = math.min(capacity, tokens + (elapsed * refill_rate))

            local allowed = 0
            if tokens >= requested then
                tokens = tokens - requested
                allowed = 1
            end

            redis.call('HMSET', key, 'tokens', tokens, 'last_refill', now)
            redis.call('EXPIRE', key, math.ceil(capacity / refill_rate) * 2)
            return allowed
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> script;
    private final int capacity;
    private final int refillRate;

    public RateLimiterService(
            StringRedisTemplate redisTemplate,
            @Value("${app.rate-limit.capacity:10}") int capacity,
            @Value("${app.rate-limit.refill-rate:2}") int refillRate) {
        this.redisTemplate = redisTemplate;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.script = new DefaultRedisScript<>(TOKEN_BUCKET_LUA, Long.class);
    }

    public boolean isAllowed(String clientKey) {
        String key = "rl:" + clientKey;
        long nowSeconds = Instant.now().getEpochSecond();
        Long result = redisTemplate.execute(
                script,
                List.of(key),
                String.valueOf(capacity),
                String.valueOf(refillRate),
                String.valueOf(nowSeconds),
                "1"
        );
        return Long.valueOf(1L).equals(result);
    }
}