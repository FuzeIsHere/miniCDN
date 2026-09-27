package com.cdn.server;

import com.cdn.cache.CacheService;
import com.cdn.config.CdnConfig;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;

public class CdnServer {

    private final CdnConfig config;
    private final CacheService cacheService;

    public CdnServer(CdnConfig config, CacheService cacheService) {
        this.config = config;
        this.cacheService = cacheService;
    }

    public void start() throws InterruptedException {
        // Boss group accepts incoming client connections (1 thread is enough)
        EventLoopGroup bossGroup = new NioEventLoopGroup(1);
        
        // Worker group handles I/O operations (defaults to CPU Cores * 2)
        EventLoopGroup workerGroup = new NioEventLoopGroup();

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                     .channel(NioServerSocketChannel.class)
                     .childHandler(new CdnInitializer(cacheService, config))
                     // SO_BACKLOG: Max length of queue for incoming connection requests
                     .option(ChannelOption.SO_BACKLOG, 1024)
                     // TCP_NODELAY: Disables Nagle's algorithm to lower latency for small packets
                     .childOption(ChannelOption.TCP_NODELAY, true)
                     // SO_KEEPALIVE: Enables TCP keep-alive probes at the OS layer
                     .childOption(ChannelOption.SO_KEEPALIVE, true);

            int port = config.getServerPort();
            System.out.println("==========================================");
            System.out.println(" Starting MiniCDN Edge Node on Port " + port);
            System.out.println(" Forwarding MISS traffic to Origin: " + config.getOriginHost() + ":" + config.getOriginPort());
            System.out.println("==========================================");

            // Bind to port asynchronously and wait for completion
            ChannelFuture future = bootstrap.bind(port).sync();

            // Wait until the server socket is closed
            future.channel().closeFuture().sync();

        } finally {
            // Gracefully release thread pool resources on shutdown
            System.out.println("Shutting down MiniCDN server gracefully...");
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
        }
    }
}