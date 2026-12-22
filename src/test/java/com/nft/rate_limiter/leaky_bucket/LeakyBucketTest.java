package com.nft.rate_limiter.leaky_bucket;

import com.nft.rate_limiter.request.Request;
import com.nft.rate_limiter.token_bucket.TokenBucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class LeakyBucketTest {

    private AtomicLong fakeNanoTime;
    private LeakyBucket bucket;

    private BucketContext bucketContext;

    private static final long ONE_SECOND_NANOS = 1_000_000_000L;
    private static final long CAPACITY = 10;
    private static final double LEAK_RATE_PER_SEC = 2.0; // Leaks 2 units per second

    @BeforeEach
    void setUp() {
        fakeNanoTime = new AtomicLong(1_000_000_000_000L);
        bucketContext = new BucketContext(CAPACITY, LEAK_RATE_PER_SEC, fakeNanoTime::get, "login");
        bucket = new LeakyBucket(bucketContext);
    }

    @Test
    void shouldAllowExactCapacityAndRejectOverflowWhenZeroTimeElapses() {
        // elapsedNanos == 0 -> leakedAmount == 0.0
        assertTrue(bucket.tryConsume(6));
        assertTrue(bucket.tryConsume(4)); // Water is now 10/10
        assertFalse(bucket.tryConsume(1), "Bucket is full; must return HTTP 429");
    }

    @Test
    void shouldLeakContinuouslyWithFractionalNanos() {
        assertTrue(bucket.tryConsume(10)); // Fill to 10/10

        // Advance 250ms (0.25s * 2.0/s = 0.5 units leaked -> water = 9.5)
        fakeNanoTime.addAndGet(ONE_SECOND_NANOS / 4);
        assertFalse(bucket.tryConsume(1), "9.5 + 1 = 10.5 > 10, should still reject");

        // Advance another 250ms (total 0.5s -> another 0.5 leaked -> water = 9.0)
        fakeNanoTime.addAndGet(ONE_SECOND_NANOS / 4);
        assertTrue(bucket.tryConsume(1), "9.0 + 1 = 10.0 <= 10, should accept");
    }

    @Test
    void shouldNeverDropBelowZeroWaterAfterLongIdleTime() {
        assertTrue(bucket.tryConsume(5)); // Water = 5

        // Advance 100 seconds (200 units would leak, must clamp at 0.0)
        fakeNanoTime.addAndGet(100 * ONE_SECOND_NANOS);

        assertTrue(bucket.tryConsume(10), "Full capacity of 10 should be available");
        assertFalse(bucket.tryConsume(1), "Should reject 11th unit");
    }

    @Test
    void shouldRejectInvalidRequestWeights() {
        assertThrows(IllegalArgumentException.class, () -> bucket.tryConsume(0));
        assertThrows(IllegalArgumentException.class, () -> bucket.tryConsume(-3));
    }

    @Test
    void shouldBeThreadSafeUnderConcurrentRequests() throws InterruptedException {
        int threads = 25;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threads);
        AtomicInteger accepted = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                try {
                    startGate.await();
                    if (bucket.tryConsume(1)) {
                        accepted.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        doneGate.await();
        executor.shutdown();

        assertEquals(CAPACITY, accepted.get(), "Exactly 10 requests should succeed");
    }
}