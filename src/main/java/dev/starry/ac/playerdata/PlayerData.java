package dev.starry.ac.playerdata;

import dev.starry.ac.StarryPlugin;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.combat.backtrack.BacktrackA;
import dev.starry.ac.checks.combat.fakelag.FakeLagA;
import dev.starry.ac.checks.combat.killaura.KillAuraC;
import dev.starry.ac.checks.setback.Setbacks;
import dev.starry.ac.checks.packet.badpackets.BadPacketsA;
import dev.starry.ac.checks.packet.badpackets.BadPacketsB;
import dev.starry.ac.checks.packet.badpackets.BadPacketsC;
import dev.starry.ac.checks.packet.flood.PacketFloodA;
import dev.starry.ac.compat.Compatibility;
import dev.starry.ac.config.Settings;
import dev.starry.ac.core.Point;
import dev.starry.ac.core.Time;
import dev.starry.ac.packet.PacketBridge;
import dev.starry.ac.playerdata.tracker.*;
import dev.starry.ac.world.Terrain;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

public final class PlayerData {
    public final StarryPlugin plugin;
    public final Player player;
    public final PacketBridge.Inbox inbox = new PacketBridge.Inbox();
    public final EntityHistory trail = new EntityHistory();
    public final Ledger violations = new Ledger();
    public final Deque<String> history = new ArrayDeque<>();
    public final ActionTracker actions = new ActionTracker(this);
    public final MovementTracker motion = new MovementTracker(this);
    public final VelocityTracker knockback = new VelocityTracker(this);
    public final ProtocolTracker protocol = new ProtocolTracker(this);
    public final CombatTracker combat = new CombatTracker(this);
    public final AimTracker aim = new AimTracker(this);
    public final KillAuraC killAuraBot = new KillAuraC(this);
    public final BacktrackA backtrackCheck = new BacktrackA(this);
    public final FakeLagA fakeLagCheck = new FakeLagA(this);
    public Compatibility.Client client;
    private Point previousLook;
    private Point currentLook;
    private Point lastPosition;
    private float previousYaw;
    private float previousPitch;
    private float currentYaw;
    private float currentPitch;
    private boolean packetSprinting;
    private boolean packetSneaking;
    private Location safeSetback;
    private Location safeGroundSetback;
    private Location lastLocation;
    private Location lastLastLocation;
    private long lastLocationUpdate;
    public int totalTicks;
    private int validGroundTicks;
    private int lastMovementFlagTick;
    private boolean didFlagMovement;
    private int pendingSetbackTeleports;
    private long lastSetbackTime;
    private long graceUntil;
    private long moveGraceUntil;
    private long nextClientRefresh;
    private long nextPingRefresh;
    private long previousLookTime;
    private long lastAttackTime;
    private boolean paused;
    public int ping;
    public long packets;

    public int effectivePing(long now) {
        return inbox.transactions.effectivePing(ping, now);
    }

    public PlayerData(StarryPlugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        this.client = plugin.api.client(player);
        this.nextClientRefresh = Time.now() + 1000L;
        reset(Time.now(), 1800);
    }

    public void reset(long now, int delayMs) {
        graceUntil = now + delayMs;
        moveGraceUntil = 0L;
        safeSetback = null;
        safeGroundSetback = null;
        lastLocation = null;
        lastLastLocation = null;
        validGroundTicks = 0;
        didFlagMovement = false;
        pendingSetbackTeleports = 0;
        lastPosition = null;
        previousLook = null;
        currentLook = null;
        packetSprinting = false;
        packetSneaking = false;
        lastAttackTime = 0L;
        inbox.clear();
        motion.reset();
        protocol.reset();
        aim.reset();
        combat.reset();
        killAuraBot.reset();
        backtrackCheck.reset();
        fakeLagCheck.reset();
        trail.clear();
        actions.reset();
        knockback.reset();
        violations.clearBuffers();
    }

    public boolean consumeInternalSetback(long now) {
        if (pendingSetbackTeleports > 0 && now - lastSetbackTime <= 1500L) {
            pendingSetbackTeleports--;
            return true;
        }
        pendingSetbackTeleports = 0;
        return false;
    }

    public boolean relocated(long now) {
        return now < graceUntil;
    }

    public boolean isSneaking() {
        return packetSneaking || player.isSneaking();
    }

    public boolean isSprinting() {
        return packetSprinting || player.isSprinting();
    }

    public float previousYaw() {
        return previousYaw;
    }

    public float currentYaw() {
        return currentYaw;
    }

    public float currentPitch() {
        return currentPitch;
    }

    public Location safeSetback() {
        return safeSetback;
    }

    public Location safeGroundSetback() {
        return safeGroundSetback;
    }

    public Location lastLocation() {
        return lastLocation;
    }

    public Location lastLastLocation() {
        return lastLastLocation;
    }

    public int totalTicks() {
        return totalTicks;
    }

    public boolean didFlagMovement() {
        return didFlagMovement;
    }

    public float previousPitch() {
        return previousPitch;
    }

    public boolean ready(long now) {
        return !paused && now >= graceUntil && now >= plugin.lagUntil && !player.isDead()
                && !player.hasPermission("starryac.bypass")
                && !plugin.settings.excluded.contains(player.getWorld().getName())
                && !client.bedrock
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    @SuppressWarnings("deprecation")
    public void tick(long now) {
        Compatibility api = plugin.api;
        Settings settings = plugin.settings;
        if (now >= nextClientRefresh) {
            Compatibility.Client updated = api.client(player);
            if (updated.bedrock != client.bedrock || updated.protocol != client.protocol) {
                reset(now, 500);
            }
            client = updated;
            nextClientRefresh = now + 15000L;
        }
        if (now >= nextPingRefresh) {
            ping = api.ping(player);
            nextPingRefresh = now + 1000L;
        }
        boolean shouldSkip = ping > settings.maxPing || player.isDead()
                || player.hasPermission("starryac.bypass")
                || settings.excluded.contains(player.getWorld().getName())
                || now < plugin.lagUntil || client.bedrock
                || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE);
        if (shouldSkip != paused) {
            reset(now, 550);
            paused = shouldSkip;
        }
        if (paused || now < graceUntil) {
            inbox.clear();
            return;
        }
        trail.add(Terrain.body(player, api), now);
        World world = player.getWorld();
        int minHeight = api.minHeight(world);
        boolean specialMovement = api.special(player);
        if (specialMovement) {
            moveGraceUntil = now + 650L;
            safeSetback = null;
            safeGroundSetback = null;
            lastLocation = null;
            lastLastLocation = null;
            validGroundTicks = 0;
            didFlagMovement = false;
            knockback.cancel();
        }
        int dropped = inbox.dropped.getAndSet(0);
        if (PacketFloodA.overflow(dropped, PacketBridge.Inbox.CAPACITY, this)) {
            inbox.clear();
            motion.reset();
            protocol.reset();
            combat.reset();
            lastPosition = null;
            return;
        }
        for (int i = 0; i < PacketBridge.Inbox.CAPACITY; i++) {
            PacketBridge.Input input = inbox.queue.poll();
            if (input == null) {
                break;
            }
            packets++;
            switch (input.type) {
                case MOVE:
                    if (handleMove(input, now, world, minHeight, specialMovement)) {
                        return;
                    }
                    break;
                case ATTACK:
                    if (killAuraBot.onAttack(input.value, input.time)) {
                        break;
                    }
                    protocol.attack(input.time, input.value, player.getEntityId(), inbox.transactions.inBurstRecovery(input.time));
                    if (api.attackSwings) {
                        protocol.swing(input.time, settings.limits, inbox.transactions.inBurstRecovery(input.time));
                    }
                    aim.attack(input.time, input.value);
                    lastAttackTime = input.time;
                    knockback.onAttack(input.time);
                    combat.attack(input.value, input.time);
                    killAuraBot.onCombatAttack(input.time);
                    break;
                case TICK_END:
                    break;
                case SWING:
                    protocol.swing(input.time, settings.limits, inbox.transactions.inBurstRecovery(input.time));
                    break;
                case DIG:
                    protocol.dig(input.time);
                    break;
                case SLOT:
                    BadPacketsC.check(input.value, this);
                    motion.onSlotChange();
                    actions.stopUse();
                    break;
                case USE_ITEM:
                    ItemStack held = player.getItemInHand();
                    if (held != null) {
                        actions.startUse(player, held.getType(), input.time);
                    }
                    break;
                case RELEASE:
                    actions.stopUse();
                    break;
                case START_SPRINT:
                    packetSprinting = true;
                    break;
                case STOP_SPRINT:
                    packetSprinting = false;
                    break;
                case START_SNEAK:
                    packetSneaking = true;
                    break;
                case STOP_SNEAK:
                    packetSneaking = false;
                    break;
                case VELOCITY_CONFIRM:
                    handleConfirmedVelocity(input, now, world, minHeight, specialMovement);
                    break;
                case TELEPORT_CONFIRM:
                    motion.reset();
                    protocol.reset();
                    knockback.cancel();
                    if (now - lastSetbackTime > 1500L) {
                        moveGraceUntil = Math.max(moveGraceUntil, now + 250L);
                    }
                    break;
            }
        }
        combat.expire(now);
        killAuraBot.tick(now);
        backtrackCheck.tick(now);
        fakeLagCheck.tick(now, lastAttackTime);
    }

    private boolean standingOnSolidEntity() {
        for (Entity entity : player.getNearbyEntities(1.2, 1.5, 1.2)) {
            String typeName = entity.getType().name();
            if (typeName.contains("BOAT") || typeName.equals("SHULKER")) {
                return true;
            }
        }
        return false;
    }

    private boolean handleMove(PacketBridge.Input input, long now, World world, int minHeight, boolean special) {
        if (BadPacketsA.invalid(input.position, this)) {
            return false;
        }
        if (input.hasRotation) {
            if (BadPacketsB.invalid(input.yaw, input.pitch, this)) {
                return false;
            }
            Point eyePos = input.position != null
                    ? input.position.add(0.0, player.getEyeHeight(), 0.0)
                    : (lastPosition != null ? lastPosition.add(0.0, player.getEyeHeight(), 0.0) : Terrain.point(player.getEyeLocation()));
            Point targetFeet = null;
            int targetId = aim.lastTargetEntityId();
            if (targetId >= 0) {
                LivingEntity target = plugin.findLivingEntity(world, targetId);
                if (target != null && target.getWorld() == world && !target.isDead()) {
                    targetFeet = Terrain.point(target.getLocation());
                }
            }
            aim.rotate(input.yaw, input.pitch, input.time, eyePos, targetFeet);
            actions.onRotation(input.yaw, input.pitch, input.time, this);
            previousLook = currentLook;
            previousYaw = currentYaw;
            previousPitch = currentPitch;
            previousLookTime = input.time;
            currentYaw = input.yaw;
            currentPitch = input.pitch;
            currentLook = Point.direction(input.yaw, input.pitch);
        }
        combat.move(input.time, input.position, input.hasRotation, input.yaw, input.pitch);
        if (!special) {
            protocol.move(input.time, effectivePing(input.time), plugin.settings.limits, inbox.transactions.inBurstRecovery(input.time));
        } else {
            protocol.reset();
        }

        if (knockback.active() && !special && input.position != null) {
            MovementTracker.Frame kbFrame = new MovementTracker.Frame(input.position, input.time);
            boolean loaded = Terrain.inspect(world, kbFrame, minHeight);
            if (!loaded || kbFrame.liquid || kbFrame.climb || kbFrame.special || kbFrame.inside) {
                knockback.cancel();
            } else {
                boolean horizClear = !knockback.isHorizontalBlocked(world, input.position, minHeight);
                boolean vertClear = !kbFrame.ceiling;
                boolean kbUsing = plugin.api.using(player, actions.isUsingItem(player, input.time));
                if (knockback.onMove(input.position, currentYaw, horizClear, vertClear, (kbFrame.serverGround || input.onGround), isSneaking(), kbUsing)) {
                    return setback(now);
                }
            }
        }

        if (input.position != null) {
            lastPosition = input.position;
        }
        if (now < moveGraceUntil) {
            motion.reset();
            return false;
        }
        if (lastPosition == null) {
            lastPosition = Terrain.point(player.getLocation());
        }
        MovementTracker.Frame frame = new MovementTracker.Frame(lastPosition, input.time);
        frame.legacyClient = client.legacy();
        frame.clientGround = input.onGround;
        frame.hasPosition = input.position != null;
        frame.usingItem = plugin.api.using(player, actions.isUsingItem(player, input.time));
        frame.sprinting = isSprinting();
        frame.sneaking = isSneaking();
        frame.yaw = currentYaw;
        frame.prevYaw = previousYaw;
        frame.attackedRecently = lastAttackTime > 0L && (input.time - lastAttackTime) <= 130L;
        if (!Terrain.inspect(world, frame, minHeight)) {
            motion.reset();
            return false;
        }
        if (!frame.serverGround && standingOnSolidEntity()) {
            frame.special = true;
        }
        Terrain.physics(player, plugin.api, frame);
        totalTicks++;
        Location currentLoc = new Location(world, lastPosition.x, lastPosition.y, lastPosition.z, currentYaw, currentPitch);
        if (lastLocation == null) {
            lastLocation = currentLoc.clone();
            lastLastLocation = currentLoc.clone();
        }
        if (safeGroundSetback == null && frame.serverGround && !frame.inside) {
            safeGroundSetback = currentLoc.clone();
            safeSetback = currentLoc.clone();
        }

        MovementTracker.Outcome outcome = motion.move(frame, plugin.settings.limits);
        if (outcome == MovementTracker.Outcome.CORRECT) {
            boolean pulled = disallowMove(false);
            lastLastLocation = lastLocation;
            lastLocation = currentLoc;
            return pulled;
        }

        boolean mathGround = Setbacks.isMathGround(lastPosition.y);
        boolean ground = frame.serverGround && frame.clientGround && (mathGround || outcome == MovementTracker.Outcome.CLEAN_GROUND);
        double distSq = lastLocation.getWorld() == world ? lastLocation.distanceSquared(currentLoc) : 999.0;
        long sinceUpdate = now - lastLocationUpdate;
        if (ground && !frame.inside && !frame.special && !frame.liquid && !frame.climb
                && !relocated(now) && distSq <= 100.0 && sinceUpdate > 40L) {
            if (++validGroundTicks >= 2 || safeGroundSetback == null) {
                safeGroundSetback = currentLoc.clone();
                safeSetback = currentLoc.clone();
                if (validGroundTicks > 100) {
                    validGroundTicks = 2;
                }
            }
            lastLocationUpdate = now;
        } else if (!frame.serverGround) {
            validGroundTicks = 0;
        }

        lastLastLocation = lastLocation;
        lastLocation = currentLoc;
        didFlagMovement = false;
        return false;
    }

    public Point previousLookDirection(long now) {
        return now - previousLookTime <= 180L ? previousLook : null;
    }

    public void velocity(Vector velocityVector, long now) {
        if (!ready(now) || velocityVector.lengthSquared() < 0.015) {
            return;
        }
        moveGraceUntil = now + Math.min(3000L, 700L + (long) (velocityVector.length() * 750.0) + ping);
        if (ping > 185 || plugin.api.special(player) || plugin.api.attribute(player, "KNOCKBACK_RESISTANCE", 0.0) > 0.1) {
            knockback.cancel();
            return;
        }
        Location location = player.getLocation();
        Point feet = lastPosition != null ? lastPosition : Terrain.point(location);
        MovementTracker.Frame originFrame = new MovementTracker.Frame(feet, now);
        Terrain.inspect(player.getWorld(), originFrame, plugin.api.minHeight(player.getWorld()));
        boolean originOnGround = originFrame.serverGround || player.isOnGround();
        if (!inbox.transactions.hasConfirmedTransaction()) {
            if (knockback.onNewVelocity(feet, originOnGround, velocityVector.getX(), velocityVector.getY(), velocityVector.getZ(), effectivePing(now), now)) {
                setback(now);
            }
        }
    }

    private void handleConfirmedVelocity(PacketBridge.Input input, long now, World world, int minHeight, boolean special) {
        double lenSq = input.vx * input.vx + input.vy * input.vy + input.vz * input.vz;
        if (lenSq < 0.015 || special) {
            return;
        }
        int effPing = effectivePing(now);
        moveGraceUntil = Math.max(moveGraceUntil, now + Math.min(3000L, 650L + (long) (Math.sqrt(lenSq) * 750.0)));
        if (effPing > 350 || plugin.api.attribute(player, "KNOCKBACK_RESISTANCE", 0.0) > 0.1) {
            knockback.cancel();
            return;
        }
        Point feet = lastPosition != null ? lastPosition : Terrain.point(player.getLocation());
        MovementTracker.Frame originFrame = new MovementTracker.Frame(feet, now);
        Terrain.inspect(world, originFrame, minHeight);
        boolean originOnGround = originFrame.serverGround || player.isOnGround();
        if (knockback.onConfirmedVelocity(feet, originOnGround, input.vx, input.vy, input.vz, effPing, now)) {
            setback(now);
        }
    }

    public boolean disallowMove(boolean glide) {
        long now = Time.now();
        if (!Setbacks.canSetbackStrict(this, now)) {
            return false;
        }
        if (!glide && now - lastSetbackTime < 120L) {
            return false;
        }
        Location base = safeGroundSetback != null ? safeGroundSetback : safeSetback;
        if (base == null || base.getWorld() != player.getWorld()) {
            base = Setbacks.findGroundBelow(player.getLocation(), this);
        }
        if (base == null) {
            base = lastLocation != null ? lastLocation : player.getLocation();
        }
        Location teleport = Setbacks.resolveStrictTarget(base, this, now);
        if (teleport == null) {
            return false;
        }
        pendingSetbackTeleports++;
        lastSetbackTime = now;
        plugin.scheduler.teleportEntity(player, teleport);
        didFlagMovement = true;
        lastMovementFlagTick = totalTicks;
        lastPosition = Terrain.point(teleport);
        lastLocation = teleport.clone();
        inbox.queue.clear();
        moveGraceUntil = now + 60L;
        motion.reset();
        return true;
    }

    public boolean pullback() {
        return disallowMove(false);
    }

    private boolean setback(long now) {
        return disallowMove(false);
    }

    public boolean flag(Check check, double actual, double limit) {
        return report(check, true, actual, limit);
    }

    public void pass(Check check, double actual, double limit) {
        report(check, false, actual, limit);
    }

    public boolean report(Check check, boolean suspicious, double actual, double limit) {
        Settings cfg = plugin.settings;
        long now = Time.now();
        Ledger.Result result = violations.sample(
                check, cfg.rules.get(check), suspicious, now,
                cfg.decayMs, cfg.alertMs, cfg.cooldownMs, cfg.monitor
        );
        if (result == null) {
            return false;
        }
        if (result.announce) {
            String detail = String.format(Locale.ROOT, "%s %s VL %d | %.4f / %.4f | %dms | %s",
                    player.getName(), check.name(), result.vl, actual, limit, ping, client.describe());
            if (history.size() >= 32) {
                history.removeFirst();
            }
            history.addLast(String.format(Locale.ROOT, "%1$tT %2$s", System.currentTimeMillis(), detail));
            plugin.alert(this, check, result.vl, actual, limit);
        }
        if (!result.commands.isEmpty()) {
            plugin.commands(this, check, result.vl, result.commands);
        }
        if (result.prevent && check.isCombat()) {
            combat.armMitigate(now);
        }
        return result.prevent;
    }
}
