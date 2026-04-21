package com.queuemanagement.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class CacheInspector {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Returns all current cache entries matching the pattern.
     * Pattern examples:
     *   "queue:*"                  → all queue cache entries
     *   "queue:*:waiting_count*"   → all waiting count entries
     */
    public Map<String, Object> inspect(String pattern) {
        Map<String, Object> result = new HashMap<>();

        Set<String> keys = redisTemplate.keys(pattern);
        if (keys == null || keys.isEmpty()) {
            return result;
        }

        for (String key : keys) {
            Object value = redisTemplate.opsForValue().get(key);
            Long   ttl   = redisTemplate.getExpire(key, TimeUnit.SECONDS);
            result.put(key, Map.of(
                    "value",      value != null ? value : "null",
                    "ttlSeconds", ttl   != null ? ttl   : -1
            ));
        }

        return result;
    }

    /** Manually evict a specific key — useful for testing. */
    public boolean evict(String key) {
        Boolean deleted = redisTemplate.delete(key);
        log.info("Manual cache evict: key={} deleted={}", key, deleted);
        return Boolean.TRUE.equals(deleted);
    }

    /** Log all current queue cache entries to the console. */
    public void logAll() {
        Map<String, Object> entries = inspect("queue:*");
        if (entries.isEmpty()) {
            log.info("Redis cache is empty (no queue:* keys)");
            return;
        }
        log.info("=== Redis Cache Contents ({} entries) ===", entries.size());
        entries.forEach((key, val) -> log.info("  {} → {}", key, val));
    }
}