package dev.starry.ac.core;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;

public final class Cadence {
    private final int windowSize;
    private final int minIntervalMs;
    private final int maxIntervalMs;
    private int sampleCount;
    private long lastTimestamp = -1L;
    private double sum;
    private double sumSquares;

    public Cadence(int windowSize, int minIntervalMs, int maxIntervalMs) {
        this.windowSize = windowSize;
        this.minIntervalMs = minIntervalMs;
        this.maxIntervalMs = maxIntervalMs;
    }

    public void reset() {
        lastTimestamp = -1L;
        sampleCount = 0;
        sum = 0.0;
        sumSquares = 0.0;
    }

    public boolean add(long now, double minDeviation, Check check, PlayerData data) {
        long delta = now - lastTimestamp;
        if (lastTimestamp == -1L || delta < minIntervalMs || delta > maxIntervalMs) {
            reset();
            lastTimestamp = now;
            return false;
        }
        lastTimestamp = now;
        sum += delta;
        sumSquares += delta * delta;
        if (++sampleCount < windowSize) {
            return false;
        }
        double mean = sum / sampleCount;
        double deviation = Math.sqrt(Math.max(0.0, sumSquares / sampleCount - mean * mean));
        sampleCount = 0;
        sum = 0.0;
        sumSquares = 0.0;
        if (deviation < minDeviation) {
            return data.flag(check, deviation, minDeviation);
        }
        data.pass(check, deviation, minDeviation);
        return false;
    }
}
