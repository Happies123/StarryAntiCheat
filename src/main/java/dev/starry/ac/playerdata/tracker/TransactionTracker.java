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
        SYNC, VELOCITY, TELEPORT, ENTITY_MOVE
    }

    public static final class Pending {
        public final int id;
        public final Kind kind;
        public final long sentAt;
        public final double vx;
        public final double vy;
        public final double vz;
        public final int entityId;

        Pending(int id, Kind kind, long sentAt, double vx, double vy, double vz, int entityId) {
            this.id = id;
            this.kind = kind;
            this.sentAt = sentAt;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.entityId = entityId;
        }
    }

    private final AtomicInteger nextId = new AtomicInteger(-1);
    private final ConcurrentHashMap<Integer, Pending> pending = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Long> pendingKeepAlives = new ConcurrentHashMap<>();
    private volatile int transactionPingMs;
    private volatile int keepAlivePingMs = -1;
    private volatile boolean confirmedOnce;
    private volatile long lastSyncSent;
    private volatile long lastClientMove = -1L;
    private volatile long burstRecoveryUntil;
    private volatile long lastCombatTime;
    private volatile double baseRttMs = -1.0;
    private volatile double baseJitterMs = 12.0;
    private volatile int baselineSamples;
    private volatile long pendingSilenceGapMs;
    private volatile int postSilenceFastMoves;
    private volatile int combatPulseSeq;
    private volatile long lastCombatPulseTime;
    private volatile long lastCombatPulseGapMs;
    private volatile int lastCombatPulseBurst;
    private volatile int nonCombatMoveCount;
    private volatile int nonCombatBurstCount;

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
        if (pending.size() >= 64) {
            Iterator<Map.Entry<Integer, Pending>> it = pending.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue().sentAt > 15000L) {
                    it.remove();
                }
            }
        }
        if (pendingKeepAlives.size() >= 16) {
            Iterator<Map.Entry<Long, Long>> it = pendingKeepAlives.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue() > 30000L) {
                    it.remove();
                }
            }
        }
    }

    public void markCombat(long now) {
        lastCombatTime = now;
    }

    public boolean inCombatWindow(long now, long windowMs) {
        return lastCombatTime > 0L && now - lastCombatTime <= windowMs;
    }

    public void onKeepAliveSent(long id, long now) {
        prune(now);
        pendingKeepAlives.put(id, now);
    }

    public void onKeepAliveConfirm(long id, long now) {
        Long sentAt = pendingKeepAlives.remove(id);
        if (sentAt != null) {
            keepAlivePingMs = (int) Math.max(0L, Math.min(2000L, now - sentAt));
        }
    }

    public PacketWrapper<?> prepareVelocity(User user, double vx, double vy, double vz, long now) {
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.VELOCITY, now, vx, vy, vz, -1));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public PacketWrapper<?> prepareTeleport(User user, long now) {
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.TELEPORT, now, 0.0, 0.0, 0.0, -1));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public PacketWrapper<?> prepareEntityMove(User user, int entityId, long now) {
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.ENTITY_MOVE, now, 0.0, 0.0, 0.0, entityId));
        lastSyncSent = now;
        return buildPacket(user, id);
    }

    public PacketWrapper<?> preparePeriodicSync(User user, long now) {
        if (now - lastSyncSent < 250L) {
            return null;
        }
        prune(now);
        int id = allocateId();
        pending.put(id, new Pending(id, Kind.SYNC, now, 0.0, 0.0, 0.0, -1));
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
        if (!inCombatWindow(now, 6000L) && rtt < 900) {
            if (baseRttMs < 0.0) {
                baseRttMs = rtt;
            } else {
                double diff = Math.abs(rtt - baseRttMs);
                baseJitterMs = Math.max(5.0, Math.min(120.0, baseJitterMs * 0.90 + diff * 0.10));
                baseRttMs = baseRttMs * 0.92 + rtt * 0.08;
            }
            baselineSamples++;
        }
        return entry;
    }

    public void onClientMove(long now) {
        long prev = lastClientMove;
        lastClientMove = now;
        if (prev <= 0L) {
            return;
        }
        long gap = now - prev;
        if (gap > 250L && gap < 10000L) {
            burstRecoveryUntil = Math.max(burstRecoveryUntil, now + Math.min(2500L, gap * 2L + 400L));
        }
        boolean combat = inCombatWindow(now, 2600L);
        if (!combat && gap < 2000L) {
            nonCombatMoveCount = Math.min(2000, nonCombatMoveCount + 1);
        }
        if (gap >= 140L && gap <= 1200L) {
            pendingSilenceGapMs = gap;
            postSilenceFastMoves = 0;
        } else if (pendingSilenceGapMs > 0L) {
            if (gap <= 24L) {
                postSilenceFastMoves++;
                if (postSilenceFastMoves == 3) {
                    if (combat) {
                        combatPulseSeq++;
                        lastCombatPulseTime = now;
                        lastCombatPulseGapMs = pendingSilenceGapMs;
                        lastCombatPulseBurst = postSilenceFastMoves;
                    } else {
                        nonCombatBurstCount = Math.min(500, nonCombatBurstCount + 1);
                    }
                } else if (postSilenceFastMoves > 3 && combat) {
                    lastCombatPulseBurst = postSilenceFastMoves;
                }
            } else {
                pendingSilenceGapMs = 0L;
                postSilenceFastMoves = 0;
            }
        }
    }

    public boolean hasBaseline() {
        return confirmedOnce && baselineSamples >= 12 && baseRttMs >= 0.0;
    }

    public double baseRtt() {
        return baseRttMs < 0.0 ? transactionPingMs : baseRttMs;
    }

    public double baseJitter() {
        return baseJitterMs;
    }

    public boolean isNoisyNetwork() {
        if (baseJitterMs > 45.0) {
            return true;
        }
        if (nonCombatMoveCount >= 80) {
            double burstRate = (double) nonCombatBurstCount / (double) nonCombatMoveCount;
            if (burstRate > 0.03) {
                return true;
            }
        }
        return false;
    }

    public int transactionPing() {
        return transactionPingMs;
    }

    public int keepAlivePing() {
        return keepAlivePingMs;
    }

    public int combatPulseSeq() {
        return combatPulseSeq;
    }

    public long lastCombatPulseTime() {
        return lastCombatPulseTime;
    }

    public long lastCombatPulseGapMs() {
        return lastCombatPulseGapMs;
    }

    public int lastCombatPulseBurst() {
        return lastCombatPulseBurst;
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
        return now < burstRecoveryUntil;
    }

    public int effectivePing(int bukkitPingFallback, long now) {
        int base = confirmedOnce ? transactionPingMs : Math.max(0, bukkitPingFallback);
        long pendingAge = oldestPendingAgeMs(now);
        return (int) Math.min(2000L, Math.max(base, pendingAge));
    }

    public boolean hasConfirmedTransaction() {
        return confirmedOnce;
    }

    public void clear() {
        pending.clear();
        pendingKeepAlives.clear();
        burstRecoveryUntil = 0L;
        pendingSilenceGapMs = 0L;
        postSilenceFastMoves = 0;
    }
}
