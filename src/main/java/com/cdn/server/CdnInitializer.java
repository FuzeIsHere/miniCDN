package com.cdn.server;

import com.cdn.cache.CacheService;
import com.cdn.config.CdnConfig;
import com.cdn.handlers.CdnCacheHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;

/**
 * Initializes the ChannelPipeline for each newly accepted client connection.
 */
public class CdnInitializer extends ChannelInitializer<SocketChannel> {

    private final CacheService cacheService;
    private final CdnConfig config;

    public CdnInitializer(CacheService cacheService, CdnConfig config) {
        this.cacheService = cacheService;
        this.config = config;
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        ChannelPipeline pipeline = ch.pipeline();

        // 1. Decodes raw bytes to HTTP requests AND encodes HTTP responses back to bytes
        pipeline.addLast("httpCodec", new HttpServerCodec());

        // 2. Aggregates HTTP headers and content chunks into a single FullHttpRequest object
        // Max payload: 5 MB
        pipeline.addLast("aggregator", new HttpObjectAggregator(5 * 1024 * 1024));

        // 3. Custom CDN business logic (Cache HIT vs MISS processing)
        pipeline.addLast("cdnHandler", new CdnCacheHandler(cacheService, config));
    }
}