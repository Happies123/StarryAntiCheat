package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.core.Box;

public final class EntityHistory {
    private final Box[] poses = new Box[32];
    private final long[] timestamps = new long[poses.length];
    private int writeIndex;
    private int size;
    private long discontinuityTime = -1L;

    public void clear() {
        writeIndex = 0;
        size = 0;
        discontinuityTime = -1L;
    }

    public void add(Box box, long now) {
        if (size > 0) {
            Box previous = poses[(writeIndex + poses.length - 1) % poses.length];
            if (previous.center().distanceSquared(box.center()) > 16.0) {
                clear();
                discontinuityTime = now;
            }
        }
        poses[writeIndex] = box;
        timestamps[writeIndex] = now;
        writeIndex = (writeIndex + 1) % poses.length;
        if (size < poses.length) {
            size++;
        }
    }

    public boolean unstable(long now, int pingMs) {
        return discontinuityTime >= 0L && now - discontinuityTime < 300L + pingMs;
    }

    public Box possible(long now, int pingMs) {

        long windowMs = Math.min(1100L, 350L + Math.max(50, pingMs) * 3L / 2L);
        long earliest = now - windowMs;
        Box merged = null;
        for (int offset = 1; offset <= size; offset++) {
            int index = (writeIndex + poses.length - offset) % poses.length;
            if (timestamps[index] > now) {
                continue;
            }
            merged = merged == null ? poses[index] : merged.union(poses[index]);
            if (timestamps[index] <= earliest) {
                break;
            }
        }
        return merged;
    }
}
