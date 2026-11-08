package org.cursillo.inscripciones.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;

import java.util.concurrent.Callable;

@Slf4j
@RequiredArgsConstructor
public class LoggingCache implements Cache {

    private final Cache delegate;

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public Object getNativeCache() {
        return delegate.getNativeCache();
    }

    @Override
    public ValueWrapper get(Object key) {
        ValueWrapper valor = delegate.get(key);
        log.debug("CACHE {} dominio={} clave={}", valor != null ? "HIT" : "MISS", getName(), key);
        return valor;
    }

    @Override
    public <T> T get(Object key, Class<T> type) {
        T valor = delegate.get(key, type);
        log.debug("CACHE {} dominio={} clave={}", valor != null ? "HIT" : "MISS", getName(), key);
        return valor;
    }

    @Override
    public <T> T get(Object key, Callable<T> valueLoader) {
        log.debug("CACHE GET (con loader) dominio={} clave={}", getName(), key);
        return delegate.get(key, valueLoader);
    }

    @Override
    public void put(Object key, Object value) {
        log.debug("CACHE PUT dominio={} clave={}", getName(), key);
        delegate.put(key, value);
    }

    @Override
    public ValueWrapper putIfAbsent(Object key, Object value) {
        log.debug("CACHE PUT_IF_ABSENT dominio={} clave={}", getName(), key);
        return delegate.putIfAbsent(key, value);
    }

    @Override
    public void evict(Object key) {
        log.debug("CACHE EVICT dominio={} clave={}", getName(), key);
        delegate.evict(key);
    }

    @Override
    public boolean evictIfPresent(Object key) {
        boolean existia = delegate.evictIfPresent(key);
        log.debug("CACHE EVICT dominio={} clave={} existia={}", getName(), key, existia);
        return existia;
    }

    @Override
    public void clear() {
        log.debug("CACHE CLEAR dominio={}", getName());
        delegate.clear();
    }

    @Override
    public boolean invalidate() {
        log.debug("CACHE INVALIDATE dominio={}", getName());
        return delegate.invalidate();
    }
}