package dev.starry.ac.core;
public final class Time {
    private static final long START_NANOS = System.nanoTime();
    private Time() {}
    public static long now() {
        return 1L + (System.nanoTime() - START_NANOS) / 1_000_000L;
    }
}
