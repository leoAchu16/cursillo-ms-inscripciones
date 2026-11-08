package org.cursillo.inscripciones.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Configuration
@EnableCaching
@RequiredArgsConstructor
public class CacheConfig {

    private final CacheProperties props;

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration base = configuracionBase().entryTtl(props.defaultTtl());

        Map<String, RedisCacheConfiguration> porDominio = new HashMap<>();
        props.domains().forEach((nombre, dominio) -> {
            porDominio.put(nombre, base.entryTtl(dominio.ttl()));
            log.info("Cache registrada: dominio={}, ttl={}", nombre, dominio.ttl());
        });

        RedisCacheManager redisManager = RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(base)
                .withInitialCacheConfigurations(porDominio)
                .disableCreateOnMissingCache()
                .transactionAware()
                .build();
        redisManager.afterPropertiesSet();

        return new LoggingCacheManager(redisManager);
    }

    private RedisCacheConfiguration configuracionBase() {
        return RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .computePrefixWith(dominio -> props.keyPrefix() + ":" + dominio + ":")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(serializadorJson()));
    }

    private RedisSerializer<Object> serializadorJson() {
        PolymorphicTypeValidator validador = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("org.cursillo.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .build();

        return GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(validador)
                .build();
    }
}