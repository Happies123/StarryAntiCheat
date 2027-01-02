package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.move.velocity.VelocityA;
import dev.starry.ac.checks.move.velocity.VelocityB;
import dev.starry.ac.core.Point;
import dev.starry.ac.world.Terrain;
import org.bukkit.World;

public final class VelocityTracker {
    private final PlayerData data;
    private final VelocityA velocityA;

    public VelocityTracker(PlayerData data) {
        this.data = data;
        this.velocityA = new VelocityA(data);
    }

    private boolean active;
    private Point lastFeet;
    private boolean prevAnyGround;
    private float prevTickYaw;
    private int elapsedTicks;
    private int minEvalTicks;
    private int maxWindowTicks;

    private double appliedVX;
    private double appliedVZ;
    private double dirX;
    private double dirZ;
    private double appliedHorizontal;
    private double appliedVertical;

    private double maxProjectedStep;
    private double bestStepX;
    private double bestStepZ;
    private float bestStepPrevYaw;
    private float bestStepYaw;
    private boolean bestStepSneaking;
    private boolean bestStepUsing;
    private boolean bestStepTrulyAirborne;
    private boolean bestStepJumped;
    private double maxVerticalStep;
    private boolean horizontalObstructed;
    private boolean verticalObstructed;
    private boolean entityPushedDuringWindow;
    private boolean horizontalPassed;
    private boolean verticalPassed;
    private boolean initialEvaluated;
    private boolean deferredPass;
    private double prevProjectedStep;
    private boolean attackedDuringWindow;
    private int activePingMs;
    private long lastAttackTime = -1L;

    public boolean active() {
        return active;
    }

    public void reset() {
        cancel();
        lastAttackTime = -1L;
        velocityA.reset();
    }

    public void cancel() {
        active = false;
        lastFeet = null;
        deferredPass = false;
    }

    public void onAttack(long now) {
        lastAttackTime = now;
        if (active) {
            attackedDuringWindow = true;
        }
    }

    public boolean onConfirmedVelocity(Point origin, boolean originOnGround,
                                       double velocityX, double velocityY, double velocityZ,
                                       int pingMs, long now) {
        boolean setback = false;
        if (active && !initialEvaluated && elapsedTicks >= minEvalTicks) {
            setback = evaluate(false);
        } else if (active && deferredPass) {
            velocityA.passClean(maxProjectedStep == Double.NEGATIVE_INFINITY ? 0.0 : maxProjectedStep, appliedHorizontal);
        }
        start(origin, originOnGround, velocityX, velocityY, velocityZ, pingMs, now);
        this.minEvalTicks = 2;
        this.maxWindowTicks = 5;
        return setback;
    }

    public boolean onNewVelocity(Point origin, boolean originOnGround,
                                 double velocityX, double velocityY, double velocityZ,
                                 int pingMs, long now) {
        boolean setback = false;
        if (active && !initialEvaluated && elapsedTicks >= minEvalTicks) {
            setback = evaluate(false);
        } else if (active && deferredPass) {
            velocityA.passClean(maxProjectedStep == Double.NEGATIVE_INFINITY ? 0.0 : maxProjectedStep, appliedHorizontal);
        }
        start(origin, originOnGround, velocityX, velocityY, velocityZ, pingMs, now);
        return setback;
    }

    public void start(Point origin, boolean originOnGround,
                      double velocityX, double velocityY, double velocityZ, int pingMs, long now) {
        int pingTicks = Math.min(6, Math.max(0, pingMs) / 50);
        this.active = true;
        this.lastFeet = origin;
        this.prevAnyGround = originOnGround;
        this.prevTickYaw = 0.0F;
        this.elapsedTicks = 0;
        this.minEvalTicks = 3 + Math.min(4, pingTicks);
        this.maxWindowTicks = 6 + pingTicks;
        this.activePingMs = pingMs;

        this.appliedVX = velocityX;
        this.appliedVZ = velocityZ;
        this.appliedHorizontal = Math.sqrt(velocityX * velocityX + velocityZ * velocityZ);
        if (this.appliedHorizontal > 1e-4) {
            this.dirX = velocityX / this.appliedHorizontal;
            this.dirZ = velocityZ / this.appliedHorizontal;
        } else {
            this.dirX = 0.0;
            this.dirZ = 0.0;
        }
        this.appliedVertical = velocityY;

        this.maxProjectedStep = Double.NEGATIVE_INFINITY;
        this.bestStepX = 0.0;
        this.bestStepZ = 0.0;
        this.bestStepPrevYaw = 0.0F;
        this.bestStepYaw = 0.0F;
        this.bestStepSneaking = false;
        this.bestStepUsing = false;
        this.bestStepTrulyAirborne = false;
        this.bestStepJumped = false;
        this.maxVerticalStep = Double.NEGATIVE_INFINITY;
        this.horizontalObstructed = false;
        this.verticalObstructed = false;
        this.entityPushedDuringWindow = false;
        this.attackedDuringWindow = lastAttackTime > 0L && (now - lastAttackTime) <= 120L;
        this.horizontalPassed = this.appliedHorizontal < 0.25;
        this.verticalPassed = this.appliedVertical < 0.20;
        this.initialEvaluated = false;
        this.deferredPass = false;
        this.prevProjectedStep = Double.NEGATIVE_INFINITY;
    }

    public boolean isHorizontalBlocked(World world, Point feet, int minHeight) {
        if (appliedHorizontal < 0.25) {
            return false;
        }
        double[] probeDistances = {0.38, 0.68};
        double[] probeHeights = {0.2, 1.0, 1.65};
        for (double dist : probeDistances) {
            int bx = Terrain.floor(feet.x + dirX * dist);
            int bz = Terrain.floor(feet.z + dirZ * dist);
            if (!Terrain.loaded(world, bx, bz)) {
                return true;
            }
            for (double h : probeHeights) {
                int by = Terrain.floor(feet.y + h);
                if (by < minHeight || by >= world.getMaxHeight()) {
                    return true;
                }
                if (world.getBlockAt(bx, by, bz).getType().isSolid()) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean onMove(Point currentFeet, float yaw, boolean horizontalClear, boolean verticalClear,
                          boolean anyGround, boolean sneaking, boolean usingItem, boolean entityPushed) {
        if (!active || currentFeet == null) {
            return false;
        }
        if (lastFeet == null) {
            lastFeet = currentFeet;
            prevAnyGround = anyGround;
            prevTickYaw = yaw;
            return false;
        }

        if (!horizontalClear) {
            horizontalObstructed = true;
        }
        if (!verticalClear) {
            verticalObstructed = true;
        }
        if (entityPushed) {
            entityPushedDuringWindow = true;
        }

        double stepX = currentFeet.x - lastFeet.x;
        double stepY = currentFeet.y - lastFeet.y;
        double stepZ = currentFeet.z - lastFeet.z;
        boolean wasAirborne = !prevAnyGround;
        boolean tickTrulyAirborne = wasAirborne && !anyGround;
        float tickPrevYaw = elapsedTicks == 0 ? yaw : prevTickYaw;
        boolean jumpedOnTick = stepY >= 0.405 && Math.abs(stepY - appliedVertical) > 0.015;
        lastFeet = currentFeet;
        prevAnyGround = anyGround;
        prevTickYaw = yaw;
        elapsedTicks++;

        if (!horizontalObstructed && appliedHorizontal >= 0.25) {
            double projectedStep = stepX * dirX + stepZ * dirZ;
            if (tickTrulyAirborne && prevProjectedStep >= 0.10) {
                double expectedMin = (attackedDuringWindow || entityPushed)
                        ? (prevProjectedStep * 0.46 - 0.045)
                        : (prevProjectedStep * 0.78 - 0.045);
                if (projectedStep < expectedMin) {
                    boolean reversalSetback = velocityA.flagReversal(projectedStep, expectedMin);
                    if (projectedStep < -0.015 || projectedStep < expectedMin - 0.12) {
                        reversalSetback |= velocityA.flagReversal(projectedStep, expectedMin);
                    }
                    cancel();
                    return reversalSetback;
                }
            } else if (wasAirborne && anyGround && prevProjectedStep >= 0.25 && projectedStep < -0.10) {
                boolean reversalSetback = velocityA.flagReversal(projectedStep, -0.10);
                reversalSetback |= velocityA.flagReversal(projectedStep, -0.10);
                cancel();
                return reversalSetback;
            }
            if (projectedStep > maxProjectedStep) {
                maxProjectedStep = projectedStep;
                bestStepX = stepX;
                bestStepZ = stepZ;
                bestStepPrevYaw = tickPrevYaw;
                bestStepYaw = yaw;
                bestStepSneaking = sneaking;
                bestStepUsing = usingItem;
                bestStepTrulyAirborne = tickTrulyAirborne;
                bestStepJumped = jumpedOnTick;
            }
            if (maxProjectedStep >= appliedHorizontal * 0.996) {
                horizontalPassed = true;
            }
            prevProjectedStep = anyGround ? Double.NEGATIVE_INFINITY : projectedStep;
        } else {
            prevProjectedStep = Double.NEGATIVE_INFINITY;
        }

        if (!verticalObstructed && appliedVertical >= 0.20) {
            if (stepY > maxVerticalStep) {
                maxVerticalStep = stepY;
            }
            if (maxVerticalStep >= appliedVertical * 0.996) {
                verticalPassed = true;
            }
        }

        boolean setback = false;
        if (!initialEvaluated && (horizontalPassed || horizontalObstructed) && (verticalPassed || verticalObstructed)) {
            boolean keepTracking = !horizontalObstructed && appliedHorizontal >= 0.25 && !anyGround;
            setback = evaluate(keepTracking);
            initialEvaluated = true;
            deferredPass = keepTracking && !setback;
            if (!keepTracking) {
                cancel();
                return setback;
            }
        }

        int followLimit = Math.max(maxWindowTicks, 9);
        if (elapsedTicks < followLimit) {
            if (initialEvaluated && (anyGround || horizontalObstructed)) {
                if (deferredPass) {
                    velocityA.passClean(maxProjectedStep == Double.NEGATIVE_INFINITY ? 0.0 : maxProjectedStep, appliedHorizontal);
                }
                cancel();
            }
            return setback;
        }

        if (!initialEvaluated) {
            setback |= evaluate(false);
        } else if (deferredPass) {
            velocityA.passClean(maxProjectedStep == Double.NEGATIVE_INFINITY ? 0.0 : maxProjectedStep, appliedHorizontal);
        }
        cancel();
        return setback;
    }

    private boolean evaluate(boolean deferPass) {
        boolean shouldSetback = false;
        if (!horizontalObstructed && appliedHorizontal >= 0.25) {
            double measuredH = maxProjectedStep == Double.NEGATIVE_INFINITY ? 0.0 : maxProjectedStep;
            shouldSetback |= velocityA.evaluate(
                    appliedVX, appliedVZ, appliedHorizontal,
                    bestStepX, bestStepZ, measuredH,
                    bestStepPrevYaw, bestStepYaw,
                    bestStepTrulyAirborne, bestStepJumped, attackedDuringWindow,
                    bestStepSneaking, bestStepUsing, entityPushedDuringWindow,
                    deferPass, activePingMs
            );
        }
        if (!verticalObstructed && appliedVertical >= 0.20) {
            double measuredV = maxVerticalStep == Double.NEGATIVE_INFINITY ? 0.0 : maxVerticalStep;
            shouldSetback |= VelocityB.check(appliedVertical, measuredV, data);
        }
        return shouldSetback;
    }
}
