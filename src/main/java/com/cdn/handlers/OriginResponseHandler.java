package com.cdn.handlers;

import com.cdn.cache.CacheService;
import com.cdn.model.CachedResponse;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;

public class OriginResponseHandler extends SimpleChannelInboundHandler<FullHttpResponse> {

    private final ChannelHandlerContext clientCtx;
    private final String cacheKey;
    private final CacheService cacheService;
    private final boolean isKeepAlive;

    public OriginResponseHandler(ChannelHandlerContext clientCtx, 
                                 String cacheKey, 
                                 CacheService cacheService, 
                                 boolean isKeepAlive) {
        this.clientCtx = clientCtx;
        this.cacheKey = cacheKey;
        this.cacheService = cacheService;
        this.isKeepAlive = isKeepAlive;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext originCtx, FullHttpResponse originResponse) {
        if (originResponse.status().equals(HttpResponseStatus.OK)) {
            
            String contentType = originResponse.headers().get(HttpHeaderNames.CONTENT_TYPE, "application/octet-stream");
            ByteBuf body = originResponse.content();

            // 1. Save response to in-memory Caffeine Cache
            CachedResponse cachedEntry = new CachedResponse(body, contentType);
            cacheService.put(cacheKey, cachedEntry);

            // 2. Prepare client response payload
            ByteBuf clientBody = body.retainedDuplicate();
            FullHttpResponse clientResponse = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1,
                    HttpResponseStatus.OK,
                    clientBody
            );

            clientResponse.headers().set(HttpHeaderNames.CONTENT_TYPE, contentType);
            clientResponse.headers().set(HttpHeaderNames.CONTENT_LENGTH, clientBody.readableBytes());
            clientResponse.headers().set("X-Cache-Status", "MISS-FETCHED");

            if (isKeepAlive) {
                clientResponse.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
                clientCtx.writeAndFlush(clientResponse);
            } else {
                clientCtx.writeAndFlush(clientResponse).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
            }
        } else {
            // Forward non-200 responses directly without caching
            clientCtx.writeAndFlush(originResponse.retainedDuplicate());
        }

        // Close connection to Origin Server
        originCtx.close();
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext originCtx, Throwable cause) {
        cause.printStackTrace();
        originCtx.close();
        
        // Return 502 Bad Gateway to the original client
        FullHttpResponse errorResponse = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, 
                HttpResponseStatus.BAD_GATEWAY
        );
        clientCtx.writeAndFlush(errorResponse);
    }
}