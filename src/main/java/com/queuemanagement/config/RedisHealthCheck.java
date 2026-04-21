package com.queuemanagement.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisHealthCheck {

    private final RedisConnectionFactory redisConnectionFactory;

    @PostConstruct
    public void checkRedisConnection() {
        try {
            redisConnectionFactory.getConnection().ping();
            log.info("Redis connection established successfully");
        } catch (Exception e) {
            log.error("Cannot connect to Redis: {}", e.getMessage());
            log.error("Start Redis with: docker run -d -p 6379:6379 redis:7-alpine");
            throw new IllegalStateException(
                    "Redis is required but unreachable. " + e.getMessage(), e);
        }
    }
}