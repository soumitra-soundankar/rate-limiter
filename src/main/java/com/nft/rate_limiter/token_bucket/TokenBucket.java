package com.nft.rate_limiter.token_bucket;

import com.nft.rate_limiter.request.Request;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

public class TokenBucket {

    public static void main(String[] args) throws InterruptedException {

        int parallelCalls = 10;
        Bucket loginBucket = new Bucket(5, 60000, "login");

        System.out.println(loginBucket.getCapacity());

        int capacity = 5;
        long refillIntervalMillis = 10_000L; // Long enough that no refill occurs during burst
        String context = "concurrent-user";
        int totalThreads = 20;

        Bucket bucket = new Bucket(capacity, refillIntervalMillis, context);
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);

        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(totalThreads);

        AtomicInteger allowedCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);
        AtomicInteger unexpectedExceptions = new AtomicInteger(0);

        for (int i = 0; i < totalThreads; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    boolean allowed = bucket.tokenAvailable(new Request(context));
                    if (allowed) {
                        allowedCount.incrementAndGet();
                    } else {
                        rejectedCount.incrementAndGet();
                    }
                } catch (Throwable ex) {
                    unexpectedExceptions.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Release all threads at once

        executor.shutdown();
    }

}
