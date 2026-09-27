package com.cdn.handlers;

import com.cdn.cache.CacheService;
import com.cdn.config.CdnConfig;
import com.cdn.model.CachedResponse;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.*;

public class CdnCacheHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private final CacheService cacheService;
    private final CdnConfig config;

    public CdnCacheHandler(CacheService cacheService, CdnConfig config) {
        this.cacheService = cacheService;
        this.config = config;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        String uri = request.uri();
        boolean isKeepAlive = HttpUtil.isKeepAlive(request);

        CachedResponse cachedItem = cacheService.get(uri);

        if (cachedItem != null) {
            // ==========================================
            // CASE 1: CACHE HIT
            // ==========================================
            ByteBuf body = cachedItem.getBodyData().retainedDuplicate();
            FullHttpResponse response = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1,
                    HttpResponseStatus.OK,
                    body
            );

            response.headers().set(HttpHeaderNames.CONTENT_TYPE, cachedItem.getContentType());
            response.headers().set(HttpHeaderNames.CONTENT_LENGTH, body.readableBytes());
            response.headers().set("X-Cache-Status", "HIT");

            if (isKeepAlive) {
                response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
                ctx.writeAndFlush(response);
            } else {
                ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
            }

        } else {
            // ==========================================
            // CASE 2: CACHE MISS (Asynchronous Origin Fetch)
            // ==========================================
            fetchFromOrigin(ctx, request, uri, isKeepAlive);
        }
    }

    private void fetchFromOrigin(ChannelHandlerContext clientCtx, FullHttpRequest originalRequest, String uri, boolean isKeepAlive) {
        
        // Use the existing EventLoop thread from clientCtx to avoid thread context switches!
        Bootstrap b = new Bootstrap();
        b.group(clientCtx.channel().eventLoop())
         .channel(NioSocketChannel.class)
         .handler(new ChannelInitializer<SocketChannel>() {
             @Override
             protected void initChannel(SocketChannel ch) {
                 ChannelPipeline p = ch.pipeline();
                 p.addLast(new HttpClientCodec());
                 p.addLast(new HttpObjectAggregator(10 * 1024 * 1024)); // 10MB limit
                 p.addLast(new OriginResponseHandler(clientCtx, uri, cacheService, isKeepAlive));
             }
         });

        // Connect asynchronously to Origin Server (e.g., localhost:9090)
        ChannelFuture future = b.connect(config.getOriginHost(), config.getOriginPort());

        future.addListener((ChannelFutureListener) f -> {
            if (f.isSuccess()) {
                // Construct outgoing HTTP request to Origin Server
                HttpRequest originReq = new DefaultFullHttpRequest(
                        HttpVersion.HTTP_1_1,
                        HttpMethod.GET,
                        uri
                );
                originReq.headers().set(HttpHeaderNames.HOST, config.getOriginHost());
                originReq.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);

                // Send request to origin
                f.channel().writeAndFlush(originReq);
            } else {
                // If origin is down, return 504 Gateway Timeout
                FullHttpResponse error = new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1, 
                        HttpResponseStatus.GATEWAY_TIMEOUT
                );
                clientCtx.writeAndFlush(error);
            }
        });
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        cause.printStackTrace();
        ctx.close();
    }
}