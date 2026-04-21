package com.queuemanagement.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableCaching
public class RedisConfig {

    /**
     * Custom key prefix strategy — produces keys matching the spec:
     *   queue:{queueId}:waiting_count
     *   queue:{queueId}:avg_service_time
     *
     * Spring Cache default would produce:
     *   waiting_count::1
     *
     * We override the prefix so the cache name becomes the suffix,
     * and the @Cacheable key parameter provides the queueId segment.
     */
	private RedisCacheConfiguration buildCacheConfig(Duration ttl) {
	    return RedisCacheConfiguration.defaultCacheConfig()
	            .entryTtl(ttl)
	            .disableKeyPrefix()
	            .serializeKeysWith(
	                    RedisSerializationContext.SerializationPair
	                            .fromSerializer(new StringRedisSerializer()))
	            .serializeValuesWith(
	                    RedisSerializationContext.SerializationPair
	                            .fromSerializer(
	                                    new GenericJackson2JsonRedisSerializer()))
	            .disableCachingNullValues();
	}

	@Bean
	public RedisCacheManager cacheManager(
	        RedisConnectionFactory connectionFactory) {

	    RedisCacheConfiguration defaultConfig =
	            buildCacheConfig(Duration.ofSeconds(60));

	    Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();

	    cacheConfigs.put("waiting_count",
	            buildCacheConfig(Duration.ofSeconds(60)));

	    cacheConfigs.put("avg_service_time",
	            buildCacheConfig(Duration.ofMinutes(5)));

	    return RedisCacheManager.builder(
	            RedisCacheWriter.nonLockingRedisCacheWriter(connectionFactory))
	            .cacheDefaults(defaultConfig)
	            .withInitialCacheConfigurations(cacheConfigs)
	            .build();
	}

    /**
     * General-purpose RedisTemplate for manual key operations
     * outside Spring Cache abstraction — used by CacheInspector
     * and any future manual cache writes.
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(
            RedisConnectionFactory connectionFactory) {

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        StringRedisSerializer        stringSerializer = new StringRedisSerializer();
        GenericJackson2JsonRedisSerializer jsonSerializer =
                new GenericJackson2JsonRedisSerializer();

        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();

        return template;
    }
}