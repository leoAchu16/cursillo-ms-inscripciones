package org.cursillo.inscripciones.config;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RequiredArgsConstructor
public class LoggingCacheManager implements CacheManager {

    private final CacheManager delegate;
    private final Map<String, Cache> envueltas = new ConcurrentHashMap<>();

    @Override
    public Cache getCache(String name) {
        Cache cache = delegate.getCache(name);
        if (cache == null) {
            return null;
        }
        return envueltas.computeIfAbsent(name, n -> new LoggingCache(cache));
    }

    @Override
    public Collection<String> getCacheNames() {
        return delegate.getCacheNames();
    }
}