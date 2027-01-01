package dev.starry.ac.core;
 public final class Rate {
    private final long[] timestamps = new long[128];
    private int head;
    private int size;
    public int add(long now) {
        while (size > 0 && now - timestamps[head] >= 1000L) {
            head = (head + 1) % timestamps.length;
            size--;
        }
        if (size < timestamps.length) {
            timestamps[(head + size++) % timestamps.length] = now;
        }
        else {
            timestamps[head] = now;
            head = (head + 1) % timestamps.length;
        }
        return size;
    }
    public void reset() {
        head = 0;
        size = 0;
    }
}
