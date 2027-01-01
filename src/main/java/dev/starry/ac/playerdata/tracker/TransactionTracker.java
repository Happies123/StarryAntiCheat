package dev.starry.ac.playerdata.tracker;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPing;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowConfirmation;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class TransactionTracker {
    public enum Kind {
        SYNC, VELOCITY, TELEPORT
    }

    public static final class Pending {
        public final int id;
        public final Kind kind;
        public final long sentAt;
        public final double vx;
        public final double vy;
        public final double vz;

        Pending(int id, Kind kind, long sentAt, double vx, double vy, double vz) {
            this.id = id;
            this.kind = kind;
            this.sentAt = sentAt;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
        }
    }

    private final AtomicInteger nextId = new AtomicInteger(-1);
    private final ConcurrentHashMap<Integer, Pending> pending = new ConcurrentHashMap<>();
    private volatile int transactionPingMs;
    private volatile boolean confirmedOnce;
    private volatile long lastSyncSent;
    private volatile long lastClientMove = -1L;
    private volatile long burstRecoveryUntil;

    private int allocateId() {
        int id = nextId.getAndDecrement();
        if (id <= -32000) {
            nextId.set(-1);
            id = -1;
        }
        return id;
    }

    private PacketWrapper<?> buildPacket(User user, int id) {
        ClientVersion version = user.getClientVersion();
        if (version != null && version.isNewerThanOrEquals(ClientVersion.V_1_17)) {
            return new WrapperPlayServerPing(id);
        }
        return new WrapperPlayServerWindowConfirmation(0, (short) id, false);
    }

    private void prune(long now) {
        if (pending.size() < 32) {
            return;
        }
        Iterator<Map.Entry<Integer, Pending>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().sentAt > 15000L) {
                it.remove();
            }
        }
    }

    public PacketWrapper<?> prepareVelocity(User user, double vx, double vy, double vz, long now) {
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.VELOCITY, now, vx, vy, vz));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public PacketWrapper<?> prepareTeleport(User user, long now) {
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.TELEPORT, now, 0.0, 0.0, 0.0));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public PacketWrapper<?> preparePeriodicSync(User user, long now) {
        if (now - lastSyncSent < 250L) {
            return null;
        }
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.SYNC, now, 0.0, 0.0, 0.0));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public Pending onConfirm(int id, long now) {
        Pending entry = pending.remove(id);
        if (entry == null) {
            return null;
        }
        confirmedOnce = true;
        int rtt = (int) Math.max(0L, Math.min(2000L, now - entry.sentAt));
        if (rtt > transactionPingMs + 80) {
            burstRecoveryUntil = Math.max(burstRecoveryUntil, now + Math.min(1800L, rtt * 2L));
        }
        transactionPingMs = rtt;
        return entry;
    }

    public void onClientMove(long now) {
        long prev = lastClientMove;
        lastClientMove = now;
        if (prev > 0L) {
            long gap = now - prev;
            if (gap > 250L && gap < 10000L) {
                burstRecoveryUntil = Math.max(burstRecoveryUntil, now + Math.min(2500L, gap * 2L + 400L));
            }
        }
    }

    public long oldestPendingAgeMs(long now) {
        long oldest = 0L;
        for (Pending p : pending.values()) {
            long age = now - p.sentAt;
            if (age > oldest) {
                oldest = age;
            }
        }
        return oldest;
    }

    public boolean inBurstRecovery(long now) {
        return now < burstRecoveryUntil || oldestPendingAgeMs(now) > 500L;
    }

    public boolean hasConfirmedTransaction() {
        return confirmedOnce;
    }

    public int transactionPingMs() {
        return transactionPingMs;
    }

    public int effectivePing(int keepAlivePing, long now) {
        int pendingLag = (int) Math.min(1500L, oldestPendingAgeMs(now));
        return Math.max(Math.max(0, keepAlivePing), Math.max(transactionPingMs, pendingLag));
    }

    public void clear() {
        pending.clear();
        lastClientMove = -1L;
        burstRecoveryUntil = 0L;
    }
}
