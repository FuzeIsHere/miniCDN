package com.cdn;

import com.cdn.cache.CacheService;
import com.cdn.cache.CaffeineCache;
import com.cdn.config.CdnConfig;
import com.cdn.server.CdnServer;

public class MiniCdnApplication {

    public static void main(String[] args) {
        try {
            // 1. Load application configurations
            CdnConfig config = new CdnConfig();

            // 2. Initialize in-memory Caffeine Cache engine
            CacheService cacheService = new CaffeineCache(config);

            // 3. Initialize and start Netty Server
            CdnServer server = new CdnServer(config, cacheService);
            server.start();

        } catch (Exception e) {
            System.err.println("Fatal error starting MiniCDN application: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}