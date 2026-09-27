package com.cdn.config;

import java.io.InputStream;
import java.util.Properties;

/**
 * Global configuration settings for the MiniCDN Edge Server.
 */
public class CdnConfig {

    private int serverPort;
    private String originHost;
    private int originPort;
    private long maxCacheEntries;
    private long cacheTtlSeconds;

    public CdnConfig() {
        loadProperties();
    }

    private void loadProperties() {
        Properties prop = new Properties();
        
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) {
                prop.load(input);
            } else {
                System.out.println("Warning: application.properties not found. Using default configurations.");
            }
        } catch (Exception e) {
            System.err.println("Failed to load application.properties: " + e.getMessage());
        }

        // Parse properties with fallbacks
        this.serverPort = Integer.parseInt(prop.getProperty("cdn.server.port", "8080"));
        this.originHost = prop.getProperty("cdn.origin.host", "localhost");
        this.originPort = Integer.parseInt(prop.getProperty("cdn.origin.port", "9090"));
        this.maxCacheEntries = Long.parseLong(prop.getProperty("cdn.cache.max-entries", "10000"));
        this.cacheTtlSeconds = Long.parseLong(prop.getProperty("cdn.cache.ttl-seconds", "300"));
    }

    // Getters
    public int getServerPort() {
        return serverPort;
    }

    public String getOriginHost() {
        return originHost;
    }

    public int getOriginPort() {
        return originPort;
    }

    public long getMaxCacheEntries() {
        return maxCacheEntries;
    }

    public long getCacheTtlSeconds() {
        return cacheTtlSeconds;
    }
}