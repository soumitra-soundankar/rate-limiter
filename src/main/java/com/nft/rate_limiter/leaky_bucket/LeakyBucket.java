package com.nft.rate_limiter.leaky_bucket;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class LeakyBucket {

    private BucketContext bucketContext;

    public LeakyBucket(BucketContext bucketContext) {
        this.bucketContext = bucketContext;
    }
    public synchronized boolean tryConsume(int requestWeight) {
        if (requestWeight <= 0) {
            throw new IllegalArgumentException("Request weight must be positive");
        }

        leak();
        double currentWater = bucketContext.getCurrentWater();

        if (currentWater + requestWeight <= bucketContext.getCapacity()) {
            bucketContext.setCurrentWater(currentWater += requestWeight);
            return true;
        }
        return false;
    }

    private void leak() {
        long now = bucketContext.getNanoTimeSource().getAsLong();
        long elapsedNanos = now - bucketContext.getLastLeakTimestamp();
        double leakedAmount = elapsedNanos * bucketContext.getLeakRatePerNano();

        double currentWater = bucketContext.getCurrentWater();
        if (leakedAmount > 0) {
            bucketContext.setCurrentWater(Math.max(0.0, currentWater - leakedAmount));
            bucketContext.setLastLeakTimestamp(now);
        }
    }

}

class BucketContext {

    private final long capacity;
    private final double leakRatePerNano;
    private final LongSupplier nanoTimeSource;
    private final String context;
    private double currentWater;
    private long lastLeakTimestamp;

    BucketContext(long capacity, double leakRatePerSecond, LongSupplier nanoTimeSource, String context) {
        if (capacity <= 0 || leakRatePerSecond <= 0) {
            throw new IllegalArgumentException("Capacity and leak rate must be positive");
        }
        this.capacity = capacity;
        this.leakRatePerNano = leakRatePerSecond / 1_000_000_000.0;
        this.nanoTimeSource = nanoTimeSource;
        this.currentWater = 0.0;
        this.lastLeakTimestamp = nanoTimeSource.getAsLong();
        this.context = context;
    }

    public long getCapacity() {
        return capacity;
    }

    public double getLeakRatePerNano() {
        return leakRatePerNano;
    }

    public LongSupplier getNanoTimeSource() {
        return nanoTimeSource;
    }

    public String getContext() {
        return context;
    }

    public double getCurrentWater() {
        return currentWater;
    }

    public long getLastLeakTimestamp() {
        return lastLeakTimestamp;
    }

    public void setCurrentWater(double currentWater) {
        this.currentWater = currentWater;
    }

    public void setLastLeakTimestamp(long lastLeakTimestamp) {
        this.lastLeakTimestamp = lastLeakTimestamp;
    }
}
