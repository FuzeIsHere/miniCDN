package com.cdn.cache;

import com.cdn.config.CdnConfig;
import com.cdn.model.CachedResponse;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.RemovalListener;

import java.util.concurrent.TimeUnit;

public class CaffeineCache implements CacheService {

    private final Cache<String, CachedResponse> cache;

    public CaffeineCache(CdnConfig config) {
        this.cache = Caffeine.newBuilder()
                // Maximum number of entries in the edge cache
                .maximumSize(config.getMaxCacheEntries()) 
                // Time-To-Live (TTL) eviction after last write
                .expireAfterWrite(config.getCacheTtlSeconds(), TimeUnit.SECONDS) 
                // CRITICAL: Off-Heap Memory Cleanup on Eviction
                .removalListener(new RemovalListener<String, CachedResponse>() {
                    @Override
                    public void onRemoval(String key, CachedResponse value, RemovalCause cause) {
                        if (value != null) {
                            // Free the off-heap ByteBuf when Caffeine evicts an entry (LRU/TTL/Explicit)
                            value.cleanup(); 
                        }
                    }
                })
                .build();
    }

    @Override
    public CachedResponse get(String uri) {
        return cache.getIfPresent(uri);
    }

    @Override
    public void put(String uri, CachedResponse response) {
        // If an entry already exists under this key, remove it first to invoke removalListener 
        // and release the old off-heap ByteBuf
        CachedResponse oldEntry = cache.getIfPresent(uri);
        if (oldEntry != null) {
            cache.invalidate(uri);
        }
        
        cache.put(uri, response);
    }

    @Override
    public void invalidate(String uri) {
        cache.invalidate(uri);
    }

    @Override
    public long size() {
        return cache.estimatedSize();
    }
}