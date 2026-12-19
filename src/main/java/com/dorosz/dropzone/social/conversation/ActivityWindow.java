package com.dorosz.dropzone.social.conversation;

import java.util.Arrays;

public final class ActivityWindow {
    private final long bucketTicks;
    private final int[] counts;
    private final long[] bucketIndexes;

    public ActivityWindow(long bucketTicks, int bucketCount) {
        this.bucketTicks = bucketTicks;
        this.counts = new int[bucketCount];
        this.bucketIndexes = new long[bucketCount];
        Arrays.fill(this.bucketIndexes, Long.MIN_VALUE);
    }

    public synchronized void add(long now) {
        long bucket = Math.floorDiv(now, this.bucketTicks);
        int slot = (int) Math.floorMod(bucket, (long) this.counts.length);
        if (this.bucketIndexes[slot] != bucket) {
            this.bucketIndexes[slot] = bucket;
            this.counts[slot] = 0;
        }
        this.counts[slot]++;
    }

    public synchronized int total(long now) {
        long current = Math.floorDiv(now, this.bucketTicks);
        long oldest = current - this.counts.length + 1;
        int total = 0;
        for (int slot = 0; slot < this.counts.length; slot++) {
            long bucket = this.bucketIndexes[slot];
            if (bucket != Long.MIN_VALUE && bucket >= oldest && bucket <= current) {
                total += this.counts[slot];
            }
        }
        return total;
    }
}
