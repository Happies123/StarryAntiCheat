package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.combat.hitbox.HitBoxA;
import dev.starry.ac.checks.combat.reach.ReachA;
import dev.starry.ac.compat.Compatibility;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import dev.starry.ac.packet.PacketBridge;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.world.Terrain;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CombatTracker {
    private static final double KARHU_REACH_BUFFER_THRESHOLD = 1.25;

    private static final class PendingAttack {
        final int entityId;
        final String targetLabel;
        final long timestamp;
        final Box targetBox;
        final Point origin;
        final Point serverFeet;
        final double eyeHeight;
        final double attackerScale;
        final Point[] eyePositions;
        final float yaw;
        final float pitch;
        final double baseRange;
        final double extraMargin;
        final boolean fromPacketHistory;
        final boolean sprintingAtAttack;

        PendingAttack(int entityId, String targetLabel, long timestamp, Box targetBox,
                      Point origin, Point serverFeet, double eyeHeight, double attackerScale,
                      Point[] eyePositions, float yaw, float pitch, double baseRange,
                      double extraMargin, boolean fromPacketHistory, boolean sprintingAtAttack) {
            this.entityId = entityId;
            this.targetLabel = targetLabel;
            this.timestamp = timestamp;
            this.targetBox = targetBox;
            this.origin = origin;
            this.serverFeet = serverFeet;
            this.eyeHeight = eyeHeight;
            this.attackerScale = attackerScale;
            this.eyePositions = eyePositions;
            this.yaw = yaw;
            this.pitch = pitch;
            this.baseRange = baseRange;
            this.extraMargin = extraMargin;
            this.fromPacketHistory = fromPacketHistory;
            this.sprintingAtAttack = sprintingAtAttack;
        }
    }

    private final ArrayDeque<PendingAttack> pendingAttacks = new ArrayDeque<>();
    private final PlayerData playerData;
    private Point lastFeet;
    private float lastYaw;
    private float lastPitch;
    private boolean hasRotation;
    private boolean hasPrecisePosition;
    private long lastMoveTime;
    private double reachBuffer;
    private int preventedEntityId = -1;
    private long preventedTimestamp;
    private String lastSummary = "暂无有效攻击样本";

    public CombatTracker(PlayerData playerData) {
        this.playerData = playerData;
    }

    public void reset() {
        pendingAttacks.clear();
        lastFeet = null;
        hasRotation = false;
        hasPrecisePosition = false;
        reachBuffer = 0.0;
        preventedEntityId = -1;
        lastSummary = "暂无有效攻击样本";
    }

    public String describe() {
        return lastSummary;
    }

    public void move(long now, Point position, boolean rotationChanged, float newYaw, float newPitch) {

        boolean deferForSprintPosition = position == null
                && !pendingAttacks.isEmpty()
                && pendingAttacks.peek().sprintingAtAttack
                && now - pendingAttacks.peek().timestamp < 75L;
        if (!deferForSprintPosition) {
            flush(now, position, rotationChanged, newYaw, newPitch);
        }
        if (position != null) {
            lastFeet = position;
        }
        hasPrecisePosition = position != null;
        lastMoveTime = now;
        if (rotationChanged) {
            lastYaw = newYaw;
            lastPitch = newPitch;
            hasRotation = true;
        }
    }

    public void expire(long now) {
        if (!pendingAttacks.isEmpty() && now - pendingAttacks.peek().timestamp >= 110L) {
            flush(now, null, false, 0.0F, 0.0F);
        }
    }

    public void attack(int entityId, long now) {
        if (pendingAttacks.size() >= 12) {
            return;
        }
        PlayerData targetPlayerData = playerData.plugin.targetPlayer(entityId);
        LivingEntity victim = targetPlayerData != null
                ? targetPlayerData.player
                : playerData.plugin.findLivingEntity(playerData.player.getWorld(), entityId);
        if (victim == null || victim == playerData.player) {
            return;
        }
        if (victim instanceof Player && !((Player) victim).isOnline()) {
            return;
        }
        PendingAttack sampled = createSample(victim, targetPlayerData, now, null);
        if (sampled != null) {
            pendingAttacks.add(sampled);
        }
    }

    private PendingAttack createSample(LivingEntity victim, PlayerData targetPlayerData, long now, PacketBridge.Input eventAttack) {
        Player attacker = playerData.player;
        Compatibility api = playerData.plugin.api;
        if (victim.getWorld() != attacker.getWorld() || victim.isDead() || victim.isInsideVehicle() || api.special(attacker)) {
            return null;
        }
        if (victim instanceof Player && ((Player) victim).isSleeping()) {
            return null;
        }
        if (targetPlayerData != null && targetPlayerData.relocated(now)) {
            return null;
        }
        Compatibility.Range range = api.range(attacker);
        if (range == null || range.reach <= 0.0) {
            return null;
        }

        int entityId = victim.getEntityId();
        ViewerTracker.Snapshot observed = playerData.inbox.viewerTracker.snapshot(
                entityId, victim.getUniqueId(), now, playerData.effectivePing(now));
        boolean fromPacketHistory = observed != null;
        boolean legacyClient = playerData.client.legacy();
        double extraMargin = range.margin;
        double[] dimensions = Terrain.entityDimensions(victim, api);
        Box currentServerBox = Terrain.body(victim, api);
        Box targetBox;

        if (fromPacketHistory) {
            if (observed.unstable) {
                return null;
            }
            targetBox = observed.boundingBox(dimensions[0], dimensions[1]);

            if (targetBox.center().distanceSquared(currentServerBox.center()) <= 6.25) {
                targetBox = targetBox.union(currentServerBox);
            }
            if (legacyClient && (!isOnLegacyGrid(observed.feet.x0) || !isOnLegacyGrid(observed.feet.y0)
                    || !isOnLegacyGrid(observed.feet.z0) || !isOnLegacyGrid(observed.feet.x1)
                    || !isOnLegacyGrid(observed.feet.y1) || !isOnLegacyGrid(observed.feet.z1))) {
                extraMargin += 1.0 / 32.0;
            }
            extraMargin += legacyClient ? 0.04 : 0.08;
        } else if (targetPlayerData != null) {
            if (targetPlayerData.trail.unstable(now, playerData.effectivePing(now))) {
                return null;
            }
            Box historical = targetPlayerData.trail.possible(now, playerData.effectivePing(now));
            targetBox = historical == null ? currentServerBox : historical.union(currentServerBox);
            extraMargin += legacyClient ? (1.0 / 32.0 + 0.04) : 0.08;
        } else {
            targetBox = currentServerBox;
            extraMargin += (legacyClient ? 1.0 / 32.0 : 0.03) + 0.18;
        }

        Location attackerLocation = attacker.getLocation();
        boolean hasRecentPacketMove = eventAttack == null && lastFeet != null && now - lastMoveTime <= 150L;
        Point serverFeet = Terrain.point(attackerLocation);
        Point origin = hasRecentPacketMove ? lastFeet : serverFeet;
        if (origin.distanceSquared(serverFeet) > 4.0) {
            return null;
        }
        boolean positionKnown = hasRecentPacketMove && hasPrecisePosition;
        if (eventAttack != null && eventAttack.position != null) {
            positionKnown = eventAttack.position.distanceSquared(serverFeet) < 1e-9;
        }
        extraMargin += ReachA.movementMargin(playerData.client.protocol, positionKnown);

        double attackerScale = api.attribute(attacker, "SCALE", 1.0);
        double eyeHeight = attacker.getEyeHeight();
        double crouchEye = (playerData.client.protocol < 477 ? 1.54 : 1.27) * attackerScale;
        List<Point> initialEyes = new ArrayList<>(6);
        addEyeHeights(initialEyes, origin, eyeHeight, attackerScale, crouchEye);

        if (origin != serverFeet && serverFeet.distanceSquared(origin) <= 2.25) {
            addEyeHeights(initialEyes, serverFeet, eyeHeight, attackerScale, crouchEye);
        }

        boolean usePacketRotation = eventAttack == null && hasRotation && now - lastMoveTime <= 150L;
        String label = victim instanceof Player ? victim.getName() : victim.getType().name();
        return new PendingAttack(
                entityId, label, now, targetBox, origin, serverFeet, eyeHeight, attackerScale,
                initialEyes.toArray(new Point[0]),
                usePacketRotation ? lastYaw : attackerLocation.getYaw(),
                usePacketRotation ? lastPitch : attackerLocation.getPitch(),
                range.reach, extraMargin, fromPacketHistory, playerData.isSprinting()
        );
    }

    private static void addEyeHeights(List<Point> list, Point feet, double eyeHeight, double scale, double crouchEye) {
        list.add(feet.add(0.0, eyeHeight, 0.0));
        list.add(feet.add(0.0, 1.62 * scale, 0.0));
        list.add(feet.add(0.0, crouchEye, 0.0));
    }

    private static boolean isOnLegacyGrid(double value) {
        return Math.abs(value * 32.0 - Math.rint(value * 32.0)) < 1e-6;
    }

    public void flush(long now, boolean rotationChanged, float newYaw, float newPitch) {
        flush(now, null, rotationChanged, newYaw, newPitch);
    }

    public void flush(long now, Point newPosition, boolean rotationChanged, float newYaw, float newPitch) {
        boolean legacy = playerData.client.legacy();
        while (!pendingAttacks.isEmpty()) {
            PendingAttack attack = pendingAttacks.removeFirst();

            List<Point> eyeList = new ArrayList<>(12);
            for (Point p : attack.eyePositions) {
                eyeList.add(p);
            }
            Point flushPos = newPosition;
            if (flushPos == null && now - attack.timestamp <= 130L) {
                Point liveFeet = Terrain.point(playerData.player.getLocation());
                if (liveFeet.distanceSquared(attack.origin) <= 2.25) {
                    flushPos = liveFeet;
                }
            }
            if (flushPos != null && now - attack.timestamp <= 130L
                    && flushPos.distanceSquared(attack.origin) <= 2.25) {
                double crouchEye = (playerData.client.protocol < 477 ? 1.54 : 1.27) * attack.attackerScale;
                addEyeHeights(eyeList, flushPos, attack.eyeHeight, attack.attackerScale, crouchEye);
                Point midPos = new Point(
                        (attack.origin.x + flushPos.x) * 0.5,
                        (attack.origin.y + flushPos.y) * 0.5,
                        (attack.origin.z + flushPos.z) * 0.5
                );
                eyeList.add(midPos.add(0.0, attack.eyeHeight, 0.0));
            }
            Point[] eyes = eyeList.toArray(new Point[0]);

            Box evalTargetBox = attack.targetBox;
            PlayerData targetPlayer = playerData.plugin.targetPlayer(attack.entityId);
            LivingEntity victim = targetPlayer != null
                    ? targetPlayer.player
                    : playerData.plugin.findLivingEntity(playerData.player.getWorld(), attack.entityId);
            if (victim != null && victim.getWorld() == playerData.player.getWorld() && !victim.isDead()) {
                Box latestBox = Terrain.body(victim, playerData.plugin.api);
                if (evalTargetBox.center().distanceSquared(latestBox.center()) <= 6.25) {
                    evalTargetBox = evalTargetBox.union(latestBox);
                }
            }

            Point beforeLook = Point.direction(attack.yaw, attack.pitch);
            Point beforeVanilla = Point.directionVanilla(attack.yaw, attack.pitch, legacy);
            Point[] directions;
            if (rotationChanged && now - attack.timestamp <= 130L) {
                float midYaw = (float) (attack.yaw + Math.IEEEremainder(newYaw - attack.yaw, 360.0) * 0.5);
                float midPitch = (attack.pitch + newPitch) * 0.5F;
                directions = new Point[]{
                        beforeLook,
                        beforeVanilla,
                        Point.direction(newYaw, newPitch),
                        Point.directionVanilla(newYaw, newPitch, legacy),
                        Point.direction(midYaw, midPitch),
                        Point.direction(attack.yaw, newPitch),
                        Point.direction(newYaw, attack.pitch)
                };
            } else {
                directions = new Point[]{beforeLook, beforeVanilla};
            }

            ReachA.Result result = ReachA.trace(
                    eyes, directions, evalTargetBox, legacy,
                    attack.extraMargin, attack.baseRange, playerData.plugin.settings.limits.reachMargin
            );

            boolean reachTriggered = false;
            if (result.excessive()) {
                double excess = Math.max(0.0, result.distance - result.limit);
                reachBuffer = Math.min(4.0, reachBuffer + Math.min(1.0, excess + 0.30));
                if (reachBuffer >= KARHU_REACH_BUFFER_THRESHOLD) {
                    reachTriggered = true;
                }
            } else if (result.intersects) {
                reachBuffer = Math.max(0.0, reachBuffer - 0.15);
            }

            boolean shouldPrevent = ReachA.check(result, reachTriggered, playerData);
            shouldPrevent |= HitBoxA.check(result, playerData);
            lastSummary = String.format(Locale.ROOT,
                    "ReachA %.4f / %.4f | 目标 %s | %s | %s | 碰撞箱扩展 %.4f",
                    result.distance, result.limit, attack.targetLabel,
                    result.hitboxIntersects ? "射线" : "最近点",
                    attack.fromPacketHistory ? "发包历史" : "服务端历史", result.expansion);

            if (shouldPrevent) {
                preventedEntityId = attack.entityId;
                preventedTimestamp = attack.timestamp;
            } else if (preventedEntityId == attack.entityId) {
                preventedEntityId = -1;
            }
        }
    }

    public boolean preventDamage(LivingEntity victim, PlayerData targetPlayerData, long now) {
        if (playerData.plugin.settings.monitor || victim == null) {
            return false;
        }
        PacketBridge.Input input = playerData.inbox.recentAttack(victim.getEntityId(), now);
        if (input == null) {
            return false;
        }
        if (preventedEntityId == input.value && input.time == preventedTimestamp) {
            preventedEntityId = -1;
            return true;
        }
        if (!playerData.violations.wouldPrevent(Check.ReachA, playerData.plugin.settings.rules.get(Check.ReachA), now)) {
            return false;
        }
        PendingAttack sampled = createSample(victim, targetPlayerData, input.time, input);
        if (sampled == null) {
            return false;
        }
        Box expanded = sampled.targetBox.expand(sampled.extraMargin + (playerData.client.legacy() ? 0.1F : 0.0) + 0.008);
        double maxLimit = sampled.baseRange + playerData.plugin.settings.limits.reachMargin;
        for (Point eye : sampled.eyePositions) {
            if (expanded.distance(eye) <= maxLimit) {
                return false;
            }
        }
        return true;
    }
}
