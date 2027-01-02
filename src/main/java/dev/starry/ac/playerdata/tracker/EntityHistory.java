package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.core.Box;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class EntityHistory {
    private final Box[] poses = new Box[40];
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
        return discontinuityTime >= 0L && now - discontinuityTime < 250L + pingMs;
    }

    public List<Box> candidates(long now, int pingMs) {
        if (size == 0) {
            return Collections.emptyList();
        }
        long ping = Math.max(0L, Math.min(450L, pingMs));
        long latest = now - Math.max(0L, ping - 65L);
        long earliest = now - (ping + 185L);
        List<Box> raw = new ArrayList<>(8);
        for (int offset = 1; offset <= size; offset++) {
            int index = (writeIndex + poses.length - offset) % poses.length;
            long ts = timestamps[index];
            if (ts > now) {
                continue;
            }
            if (ts <= latest) {
                raw.add(poses[index]);
                if (ts <= earliest) {
                    break;
                }
            }
        }
        if (raw.isEmpty()) {
            int newest = (writeIndex + poses.length - 1) % poses.length;
            raw.add(poses[newest]);
            return raw;
        }
        List<Box> result = new ArrayList<>(raw.size() * 3);
        for (int i = 0; i < raw.size(); i++) {
            Box curr = raw.get(i);
            result.add(curr);
            if (i + 1 < raw.size()) {
                Box prev = raw.get(i + 1);
                result.add(lerpBox(prev, curr, 1.0 / 3.0));
                result.add(lerpBox(prev, curr, 2.0 / 3.0));
            }
        }
        return result;
    }

    public Box possible(long now, int pingMs) {
        List<Box> list = candidates(now, pingMs);
        if (list.isEmpty()) {
            return null;
        }
        Box merged = list.get(0);
        for (int i = 1; i < list.size(); i++) {
            merged = merged.union(list.get(i));
        }
        return merged;
    }

    private static Box lerpBox(Box a, Box b, double t) {
        return new Box(
                a.x0 + (b.x0 - a.x0) * t,
                a.y0 + (b.y0 - a.y0) * t,
                a.z0 + (b.z0 - a.z0) * t,
                a.x1 + (b.x1 - a.x1) * t,
                a.y1 + (b.y1 - a.y1) * t,
                a.z1 + (b.z1 - a.z1) * t
        );
    }
}
