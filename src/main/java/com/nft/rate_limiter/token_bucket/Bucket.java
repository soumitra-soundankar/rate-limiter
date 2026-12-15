package com.nft.rate_limiter.token_bucket;

import com.nft.rate_limiter.request.Request;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public class Bucket {

    final private int capacity;

    final private long refillIntervalMillis;

    private final Map<String, ContextBucket> TOKENS = new ConcurrentHashMap<>();

    public Bucket(int capacity, long refillIntervalMillis, String context) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than 0");
        }
        if (refillIntervalMillis <= 0) {
            throw new IllegalArgumentException("Refill interval must be greater than 0");
        }
        this.capacity = capacity;
        this.refillIntervalMillis = refillIntervalMillis;
        init(context);
    }

    private void init(String context) {
        if (context == null || context.isBlank()) {
            return;
        }
        TOKENS.computeIfAbsent(context, _ -> new ContextBucket(capacity, refillIntervalMillis));
    }

    public boolean isContextTokenExists(String context) {
        if (context == null) {
            return false;
        }
        ContextBucket contextBucket = TOKENS.get(context);
        return contextBucket != null && !contextBucket.isEmpty();
    }

    public int getCapacity() {
        return capacity;
    }

    public int getTokenCount(String context) {
        if (context == null) {
            return 0;
        }
        ContextBucket contextBucket = TOKENS.get(context);
        return contextBucket != null ? contextBucket.size() : 0;
    }

    public synchronized boolean tokenAvailable(Request request) {
        String context = request.getContext();
        ContextBucket contextBucket = TOKENS.getOrDefault(context, new ContextBucket(capacity, refillIntervalMillis));
        synchronized (contextBucket) {
            if(contextBucket.isRefillRequired()) {
                contextBucket.refill();
            }
            return useToken(contextBucket);
        }
    }

    private boolean useToken( ContextBucket contextBucket) {
        synchronized (contextBucket) {
            if (!contextBucket.isEmpty()) {
                contextBucket.useToken();
                System.out.println(" 🚀 Hurray !! I got the access !!!! " + LocalDateTime.now()
                        + " Thread " + Thread.currentThread().getName());
                return true;
            }
            System.out.println(" ❌ No token exists !! Wait for the refresh !! ");
            return false;
        }
    }
}

class Token {

    private final long tokenId;

    private final LocalDateTime timestamp;

    Token(long tokenId, LocalDateTime timestamp) {
        this.tokenId = tokenId;
        this.timestamp = timestamp;
    }
}

class ContextBucket {

    private final Deque<Token> tokens;

    private long lastRefillNanos;

    private final long refillIntervalMillis;

    private final int capacity;

    ContextBucket(int capacity, long refillIntervalMillis) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than 0");
        }
        if (refillIntervalMillis <= 0) {
            throw new IllegalArgumentException("Refill interval must be greater than 0");
        }
        this.capacity = capacity;
        this.tokens = new ArrayDeque<>(capacity);
        this.refillIntervalMillis = refillIntervalMillis;
        refill();
    }

    protected synchronized void refill() {
        for (int i = 0; i < capacity; i++) {
            tokens.addLast(new Token(ThreadLocalRandom.current().nextLong(), LocalDateTime.now()));
        }
        lastRefillNanos = System.nanoTime();
    }

    protected synchronized boolean isRefillRequired() {
        long elapsedNanos = System.nanoTime() - lastRefillNanos;
        long intervalNanos = TimeUnit.MILLISECONDS.toNanos(this.refillIntervalMillis);
        return elapsedNanos >= intervalNanos;
    }

    protected synchronized boolean useToken() {
        if(!tokens.isEmpty()) {
            tokens.pollFirst();
            return true;
        }
        return false;
    }

    public synchronized boolean isEmpty() {
        return tokens.isEmpty();
    }

    public synchronized int size() {
        return tokens.size();
    }
}