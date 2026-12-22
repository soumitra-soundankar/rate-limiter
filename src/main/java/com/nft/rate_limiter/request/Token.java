package com.nft.rate_limiter.request;

import java.time.LocalDateTime;

public class Token {

    private final long tokenId;

    private final LocalDateTime timestamp;

    public Token(long tokenId, LocalDateTime timestamp) {
        this.tokenId = tokenId;
        this.timestamp = timestamp;
    }
}
