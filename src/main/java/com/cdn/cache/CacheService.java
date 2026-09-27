package com.cdn.cache;

import com.cdn.model.CachedResponse;

public interface CacheService {
    
    CachedResponse get(String uri);

    void put(String uri, CachedResponse response);

    void invalidate(String uri);

    long size();
}

