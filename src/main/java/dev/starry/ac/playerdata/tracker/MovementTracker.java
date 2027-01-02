package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.checks.move.fastclimb.FastClimbA;
import dev.starry.ac.checks.move.fly.FlyA;
import dev.starry.ac.checks.move.fly.FlyB;
import dev.starry.ac.checks.move.fly.FlyC;
import dev.starry.ac.checks.move.jesus.JesusA;
import dev.starry.ac.checks.move.jesus.JesusB;
import dev.starry.ac.checks.move.nofall.NoFallA;
import dev.starry.ac.checks.move.noslow.NoSlowA;
import dev.starry.ac.checks.move.noslow.NoSlowB;
import dev.starry.ac.checks.move.phase.PhaseA;
import dev.starry.ac.checks.move.speed.SpeedA;
import dev.starry.ac.checks.move.speed.SpeedB;
import dev.starry.ac.checks.move.speed.SpeedC;
import dev.starry.ac.checks.move.step.StepA;
import dev.starry.ac.checks.move.strafe.StrafeA;
import dev.starry.ac.config.Limits;
import dev.starry.ac.core.Point;

public final class MovementTracker {
    public static final class Frame {
        public final Point position;
        public final long timestamp;
        public boolean serverGround;
        public boolean nearGround;
        public boolean clientGround;
        public boolean hasPosition;
        public boolean ceiling;
        public boolean inside;
        public boolean liquid;
        public boolean flowingWater;
        public int depthStrider;
        public boolean surface;
        public boolean climb;
        public boolean special;
        public boolean usingItem;
        public boolean sprinting;
        public boolean sneaking;
        public boolean legacyClient;
        public float yaw;
        public float prevYaw;
        public boolean attackedRecently;
        public boolean entityCollision;
        public double speedFactor = 1.0;
        public double jumpVelocity = 0.42;
        public double stepHeight = 0.6;
        public double gravity = 0.08;

        public Frame(Point position, long timestamp) {
            this.position = position;
            this.timestamp = timestamp;
        }
    }

    public enum Outcome {
        CLEAN_GROUND, ACCEPT, CORRECT
    }

    private final PlayerData data;
    private final SpeedA speedA;
    private final SpeedB speedB;
    private final SpeedC speedC;
    private final StrafeA strafeA;
    private final FlyA flyA;
    private final FlyB flyB;
    private final FlyC flyC;
    private final StepA stepA;
    private final NoFallA noFallA;
    private final NoSlowA noSlowA;
    private final NoSlowB noSlowB;
    private final JesusA jesusA;
    private final JesusB jesusB;
    private final FastClimbA fastClimbA;
    private final PhaseA phaseA;

    public MovementTracker(PlayerData data) {
        this.data = data;
        this.speedA = new SpeedA(data);
        this.speedB = new SpeedB(data);
        this.speedC = new SpeedC(data);
        this.strafeA = new StrafeA(data);
        this.flyA = new FlyA(data);
        this.flyB = new FlyB(data);
        this.flyC = new FlyC(data);
        this.stepA = new StepA(data);
        this.noFallA = new NoFallA(data);
        this.noSlowA = new NoSlowA(data);
        this.noSlowB = new NoSlowB(data);
        this.jesusA = new JesusA(data);
        this.jesusB = new JesusB(data);
        this.fastClimbA = new FastClimbA(data);
        this.phaseA = new PhaseA(data);
    }

    private Frame previousFrame;
    private double lastDeltaX;
    private double lastDeltaZ;
    private double lastDeltaXZ;
    private double lastDeltaY;
    private double groundBaseY;
    private double lastSpeedScale = 1.0;
    private double lastJumpVelocity = 0.42;
    private int airTicks;
    private int blinkAirStreak;
    private long specialUntil;
    private boolean jumpedLastTick;
    private boolean lastLastGround = true;

    public double lastDeltaXZ() {
        return lastDeltaXZ;
    }

    public double lastDeltaY() {
        return lastDeltaY;
    }

    public int airTicks() {
        return airTicks;
    }

    public double lastSpeedScale() {
        return lastSpeedScale;
    }

    public double lastJumpVelocity() {
        return lastJumpVelocity;
    }

    public void onSlotChange() {
        noSlowA.onSlotChange();
    }

    private void clearPhysics(double baseY) {
        groundBaseY = baseY;
        lastDeltaX = 0.0;
        lastDeltaZ = 0.0;
        lastDeltaXZ = 0.0;
        lastDeltaY = 0.0;
        airTicks = 0;
        blinkAirStreak = 0;
        jumpedLastTick = false;
        lastLastGround = true;
        speedB.reset();
        noFallA.reset();
        noSlowA.reset();
        noSlowB.reset();
    }

    private void clearTransientOnly() {
        lastDeltaX = 0.0;
        lastDeltaZ = 0.0;
        lastDeltaXZ = 0.0;
        lastDeltaY = 0.0;
        jumpedLastTick = false;
        noSlowA.reset();
        noSlowB.reset();
    }

    public void reset() {
        previousFrame = null;
        specialUntil = 0L;
        clearPhysics(0.0);
        jesusA.reset();
        jesusB.reset();
        flyA.reset();
        flyB.reset();
        strafeA.reset();
    }

    public Outcome move(Frame currentFrame, Limits limits) {
        Frame previous = previousFrame;
        previousFrame = currentFrame;
        lastJumpVelocity = currentFrame.jumpVelocity;
        if (currentFrame.special || currentFrame.liquid || currentFrame.climb || currentFrame.surface) {
            specialUntil = currentFrame.timestamp + 600L;
        }
        if (previous == null) {
            groundBaseY = currentFrame.position.y;
            lastLastGround = currentFrame.serverGround;
            return Outcome.ACCEPT;
        }

        long dt = currentFrame.timestamp - previous.timestamp;
        boolean timeGap = dt > 145L;
        if (timeGap) {
            if (currentFrame.serverGround && previous.serverGround) {
                clearPhysics(previous.position.y);
            } else {
                clearTransientOnly();
            }
        }

        if (currentFrame.serverGround) {
            groundBaseY = currentFrame.position.y;
            airTicks = 0;
            blinkAirStreak = 0;
        } else {
            if (previous.serverGround) {
                groundBaseY = previous.position.y;
            }
            int addedTicks = timeGap ? Math.min(20, Math.max(1, (int) (dt / 50L))) : 1;
            airTicks += addedTicks;
        }

        MoveSample sample = new MoveSample(
                previous, currentFrame, lastDeltaX, lastDeltaZ, lastDeltaXZ, lastDeltaY, groundBaseY,
                airTicks, jumpedLastTick, lastLastGround, limits.speed, data
        );
        lastSpeedScale = sample.speedScale;
        jesusA.handle(sample);
        jesusB.handle(sample);
        fastClimbA.handle(sample);
        phaseA.handle(sample);
        if (currentFrame.timestamp < specialUntil) {
            if (currentFrame.liquid) {
                lastDeltaX = sample.deltaX;
                lastDeltaZ = sample.deltaZ;
                lastDeltaXZ = sample.deltaXZ;
                lastDeltaY = sample.deltaY;
                airTicks = 0;
                blinkAirStreak = 0;
                jumpedLastTick = false;
                lastLastGround = currentFrame.serverGround;
            } else {
                clearPhysics(currentFrame.position.y);
            }
            flyB.reset();
            return sample.shouldMitigate() ? Outcome.CORRECT : Outcome.ACCEPT;
        }

        if (dt > 180L && !currentFrame.serverGround && !previous.serverGround && !currentFrame.inside) {
            double expectedMinDrop = -0.05;
            if (sample.deltaY >= expectedMinDrop) {
                blinkAirStreak++;
                if (blinkAirStreak >= 1) {
                    sample.observe(Check.FlyB, true, dt, 180.0);
                }
            }
        }

        speedA.handle(sample);
        speedB.handle(sample);
        speedC.handle(sample);
        strafeA.handle(sample);
        flyA.handle(sample);
        flyB.handle(sample);
        flyC.handle(sample);
        stepA.handle(sample);
        noFallA.handle(sample);
        noSlowA.handle(sample);
        noSlowB.handle(sample);
        lastDeltaX = sample.deltaX;
        lastDeltaZ = sample.deltaZ;
        lastDeltaXZ = sample.deltaXZ;
        lastDeltaY = sample.deltaY;
        jumpedLastTick = sample.jumped;
        lastLastGround = previous.serverGround;
        if (sample.shouldMitigate()) {
            return Outcome.CORRECT;
        }
        return currentFrame.serverGround && !sample.isSuspicious() && !currentFrame.inside
                ? Outcome.CLEAN_GROUND : Outcome.ACCEPT;
    }
}
