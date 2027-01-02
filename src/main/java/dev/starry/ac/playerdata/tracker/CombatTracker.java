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
    private static final double REACH_BUFFER = 1.2;
    private static final double REACH_DECAY = 0.05;
    private static final double HITBOX_DECAY = 0.215;
    private static final long MITIGATE_WINDOW_MS = 550L;

    private static final class PendingTarget {
        final int entityId;
        final long timestamp;

        PendingTarget(int entityId, long timestamp) {
            this.entityId = entityId;
            this.timestamp = timestamp;
        }
    }

    private final ArrayDeque<PendingTarget> lastTargets = new ArrayDeque<>();
    private final PlayerData playerData;
    private double attackerX;
    private double attackerY;
    private double attackerZ;
    private float attackerYaw;
    private float attackerPitch;
    private boolean hasAttackerPos;
    private boolean hasAttackerRot;
    private int moveTicks;
    private int lastAttackTick = 10;
    private double reachViolations;
    private double hitboxViolations;
    private int preventedEntityId = -1;
    private long preventedTimestamp;
    private long mitigateUntil;
    private String lastSummary = "暂无有效攻击样本";

    public CombatTracker(PlayerData playerData) {
        this.playerData = playerData;
    }

    public void reset() {
        lastTargets.clear();
        hasAttackerPos = false;
        hasAttackerRot = false;
        moveTicks = 0;
        lastAttackTick = 10;
        reachViolations = 0.0;
        hitboxViolations = 0.0;
        preventedEntityId = -1;
        mitigateUntil = 0L;
        lastSummary = "暂无有效攻击样本";
    }

    public String describe() {
        return lastSummary;
    }

    public void attack(int entityId, long now) {
        if (lastTargets.size() >= 8) {
            return;
        }
        lastTargets.add(new PendingTarget(entityId, now));
        lastAttackTick = 0;
    }

    public void expire(long now) {
        while (!lastTargets.isEmpty() && now - lastTargets.peek().timestamp >= 120L) {
            lastTargets.removeFirst();
        }
    }

    public void move(long now, Point position, boolean rotationChanged, float newYaw, float newPitch) {
        if (!lastTargets.isEmpty() && lastAttackTick <= 1) {
            handleReachAndHitbox(now, rotationChanged, newYaw, newPitch);
        }
        lastTargets.clear();
        lastAttackTick++;

        playerData.inbox.viewerTracker.interpolateAll();

        if (position != null) {
            moveTicks = 0;
            attackerX = position.x;
            attackerY = position.y;
            attackerZ = position.z;
            hasAttackerPos = true;
        } else {
            moveTicks++;
        }
        if (rotationChanged) {
            attackerYaw = newYaw;
            attackerPitch = newPitch;
            hasAttackerRot = true;
        }
    }

    private void handleReachAndHitbox(long now, boolean look, float yaw, float pitch) {
        Player attacker = playerData.player;
        Compatibility api = playerData.plugin.api;
        if (attacker.isInsideVehicle() || api.special(attacker) || playerData.relocated(now)) {
            return;
        }
        Compatibility.Range range = api.range(attacker);
        if (range == null || range.reach <= 0.0) {
            return;
        }
        Location loc = attacker.getLocation();
        double ax = hasAttackerPos ? attackerX : loc.getX();
        double ay = hasAttackerPos ? attackerY : loc.getY();
        double az = hasAttackerPos ? attackerZ : loc.getZ();
        float prevYaw = hasAttackerRot ? attackerYaw : loc.getYaw();
        float prevPitch = hasAttackerRot ? attackerPitch : loc.getPitch();
        boolean legacy = playerData.client.legacy();
        boolean newerThan8 = !legacy;
        double attackerScale = api.attribute(attacker, "SCALE", 1.0);
        double crouchEye = (playerData.client.protocol < 477 ? 1.54 : 1.27) * attackerScale;
        Point[] eyes = new Point[]{
                new Point(ax, ay + 1.62 * attackerScale, az),
                new Point(ax, ay + crouchEye, az),
                new Point(ax, ay + attacker.getEyeHeight(), az)
        };

        List<Point> directions = new ArrayList<>(4);
        if (look) {
            directions.add(Point.direction(yaw, pitch));
            directions.add(Point.directionVanilla(yaw, pitch, legacy));
            if (playerData.client.protocol >= 47) {
                directions.add(Point.direction(prevYaw, pitch));
                directions.add(Point.directionVanilla(prevYaw, pitch, legacy));
            }
        } else {
            directions.add(Point.direction(prevYaw, prevPitch));
            directions.add(Point.directionVanilla(prevYaw, prevPitch, legacy));
        }
        Point[] dirArray = directions.toArray(new Point[0]);

        for (PendingTarget pending : lastTargets) {
            PlayerData targetPlayer = playerData.plugin.targetPlayer(pending.entityId);
            LivingEntity victim = targetPlayer != null
                    ? targetPlayer.player
                    : playerData.plugin.findLivingEntity(attacker, pending.entityId);
            if (victim == null || victim == attacker
                    || !playerData.plugin.scheduler.isOwnedByCurrentRegion(victim)
                    || victim.getWorld() != attacker.getWorld()
                    || victim.isDead() || victim.isInsideVehicle()) {
                continue;
            }
            if (victim instanceof Player && (!((Player) victim).isOnline() || ((Player) victim).isSleeping())) {
                continue;
            }
            if (targetPlayer != null && targetPlayer.relocated(now)) {
                continue;
            }

            ViewerTracker.EntityData edata = playerData.inbox.viewerTracker.ensureTracked(pending.entityId, victim.getUniqueId(), Terrain.point(victim.getLocation()), now);
            if (edata == null) {
                continue;
            }

            double[] dims = Terrain.entityDimensions(victim, api);
            Box baseBox = edata.boundingBox(dims[0], dims[1]);
            Box reachBox;
            Box lenientBox;
            if (!edata.uncertainBox) {
                reachBox = ReachA.expandHitbox(baseBox, newerThan8, moveTicks);
                lenientBox = ReachA.expandHitboxLenient(baseBox, newerThan8, moveTicks);
            } else {
                Box lastBase = edata.lastBoundingBox(dims[0], dims[1]);
                reachBox = ReachA.expandHitbox(baseBox, newerThan8, moveTicks)
                        .union(ReachA.expandHitbox(lastBase, newerThan8, moveTicks))
                        .expand(0.1);
                lenientBox = ReachA.expandHitboxLenient(baseBox, newerThan8, moveTicks)
                        .union(ReachA.expandHitboxLenient(lastBase, newerThan8, moveTicks));
            }

            double minReach = range.reach + range.margin + playerData.plugin.settings.limits.reachMargin;
            double expInfo = newerThan8 ? 0.0305 : (moveTicks <= 2 ? 0.1305 : 0.105);
            ReachA.Result result = ReachA.trace(eyes, dirArray, reachBox, lenientBox, minReach, expInfo);

            Point center = baseBox.center();
            double angle = yawAngleTo(ax, az, look ? yaw : prevYaw, center.x, center.z);
            double dist = result.nearest;
            double cosPitch = Math.cos(Math.toRadians(look ? pitch : prevPitch));
            if (Math.abs(cosPitch) > 1e-4) {
                dist = dist / Math.abs(cosPitch);
            }

            boolean shouldPrevent = false;
            boolean checkReach = true;
            if (!result.intersects) {
                checkReach = false;
                if (!result.lenientIntersects) {
                    double addition = dist > 2.5 ? 1.0 : 0.75;
                    hitboxViolations += addition;
                    double hbThreshold = (angle > 20.0 ? 2.0 : 4.0) + (dist > 8.0 ? 1.0 : 2.0) + (angle < 6.0 ? 2.0 : 0.0);
                    if (hitboxViolations > hbThreshold) {
                        shouldPrevent |= HitBoxA.check(true, angle, dist, playerData);
                    }
                } else {
                    hitboxViolations = Math.max(0.0, hitboxViolations - HITBOX_DECAY);
                }
            } else {
                hitboxViolations = Math.max(0.0, hitboxViolations - HITBOX_DECAY);
            }

            if (checkReach) {
                if (result.distance >= minReach) {
                    reachViolations += (result.distance - minReach) + 0.4;
                    if (reachViolations >= REACH_BUFFER) {
                        shouldPrevent |= ReachA.check(result, true, playerData);
                    }
                } else {
                    reachViolations = Math.max(0.0, reachViolations - REACH_DECAY);
                    ReachA.check(result, false, playerData);
                }
            }

            String label = victim instanceof Player ? victim.getName() : victim.getType().name();
            lastSummary = String.format(Locale.ROOT,
                    "ReachA %.4f / %.4f | 目标 %s | %s | 扩展 %.4f",
                    result.intersects ? result.distance : result.nearest,
                    minReach, label, result.intersects ? "命中" : "脱靶", expInfo);

            if (shouldPrevent) {
                preventedEntityId = pending.entityId;
                preventedTimestamp = pending.timestamp;
            } else if (preventedEntityId == pending.entityId) {
                preventedEntityId = -1;
            }
        }
    }

    private static double yawAngleTo(double ax, double az, float yaw, double tx, double tz) {
        double dx = tx - ax;
        double dz = tz - az;
        double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double diff = ((yaw - targetYaw) % 360.0 + 540.0) % 360.0 - 180.0;
        return Math.abs(diff);
    }

    public void armMitigate(long now) {
        mitigateUntil = Math.max(mitigateUntil, now + MITIGATE_WINDOW_MS);
    }

    public boolean preventDamage(LivingEntity victim, PlayerData targetPlayerData, long now) {
        if (playerData.plugin.settings.monitor || victim == null) {
            return false;
        }
        if (now <= mitigateUntil) {
            return true;
        }
        PacketBridge.Input input = playerData.inbox.recentAttack(victim.getEntityId(), now);
        if (input == null) {
            return false;
        }
        if (preventedEntityId == input.value && input.time == preventedTimestamp) {
            preventedEntityId = -1;
            return true;
        }
        return false;
    }
}
