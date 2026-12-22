package token_bucket;

import com.nft.rate_limiter.request.Request;
import com.nft.rate_limiter.token_bucket.TokenBucket;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class TokenBucketTest {

    @Test
    void concurrentRequests_shouldNotExceedCapacityBeforeRefill() throws InterruptedException {
        int capacity = 5;
        long refillIntervalMillis = 10_000L;
        String context = "concurrent-user";
        int totalThreads = 20;

        TokenBucket bucket = new TokenBucket(capacity, refillIntervalMillis, context);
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
                    assertTrue(startLatch.await(5, TimeUnit.SECONDS), "Timed out waiting to start");
                    boolean allowed = bucket.tryConsume(new Request(context));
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

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "Threads failed to become ready");
        startLatch.countDown(); // Release all threads at once
        assertTrue(doneLatch.await(10, TimeUnit.SECONDS), "Test timed out waiting for threads");

        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(0, unexpectedExceptions.get(), "No exceptions should occur under concurrency");
        assertEquals(capacity, allowedCount.get(),
                "Allowed requests must equal initial bucket capacity before refill");
        assertEquals(totalThreads - capacity, rejectedCount.get(),
                "Excess requests must be rejected");
    }

    @Test
    void refill_restoresTokensAfterIntervalElapses() throws InterruptedException {
        int capacity = 2;
        long refillIntervalMillis = 150L;
        String context = "refill-user";
        TokenBucket bucket = new TokenBucket(capacity, refillIntervalMillis, context);

        assertTrue(bucket.tryConsume(new Request(context)));
        assertTrue(bucket.tryConsume(new Request(context)));

        assertFalse(bucket.tryConsume(new Request(context)));

        Thread.sleep(200L);

        assertTrue(bucket.tryConsume(new Request(context)));
        assertTrue(bucket.tryConsume(new Request(context)));

        assertFalse(bucket.tryConsume(new Request(context)));
    }

}
