package com.cdn.model;

import io.netty.buffer.ByteBuf;

public class CachedResponse {

    private final ByteBuf bodyData;
    private final String contentType;

    public CachedResponse(ByteBuf bodyData, String contentType) {
        // Retain the ByteBuf when stored in the cache entry so its reference 
        // count stays > 0 even after the initial request releases its reference.
        this.bodyData = bodyData.retainedDuplicate();
        this.contentType = contentType;
    }

    public ByteBuf getBodyData() {
        return bodyData;
    }

    public String getContentType() {
        return contentType;
    }

    /**
     * Called when an item is evicted from cache to safely free off-heap memory.
     */
    public void cleanup() {
        if (bodyData.refCnt() > 0) {
            bodyData.release();
        }
    }
}