package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (G)", desc = "同帧双转头夹击与静默回正检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimG extends RotationCheck {
    private int lastSnapTargetId = -1;
    private int switchSnapStreak;
    private long lastSwitchSnapTime = -1L;

    public AimG(PlayerData data) {
        super(data, Check.AimG);
    }

    private boolean initialized;
    private float prevYaw;
    private float prevPitch;
    private long prevRotTime;

    private float preAttackBaseYaw;
    private float preAttackBasePitch;
    private float preAttackAimYaw;
    private float preAttackAimPitch;
    private long preAttackRotTime = -1L;
    private long lastAttackTime = -1L;
    private boolean waitingPostAttackSnap;

    private boolean pendingFreezeCheck;
    private double pendingSnapMagnitude;
    private int snapFreezeStreak;
    private long lastSnapFreezeTime = -1L;

    public void reset() {
        lastSnapTargetId = -1;
        switchSnapStreak = 0;
        lastSwitchSnapTime = -1L;
        initialized = false;
        prevRotTime = 0L;
        preAttackRotTime = -1L;
        lastAttackTime = -1L;
        waitingPostAttackSnap = false;
        pendingFreezeCheck = false;
        pendingSnapMagnitude = 0.0;
        snapFreezeStreak = 0;
        lastSnapFreezeTime = -1L;
    }

    public void onCombatSnapSwitch(AimContext ctx, long sinceAttack) {
        if (!ctx.hasTarget || ctx.inBurst || ctx.horizDist < 0.8 || ctx.horizDist > 5.0) {
            return;
        }
        if (lastSnapTargetId >= 0 && ctx.targetId != lastSnapTargetId) {
            boolean snappedOntoNewTarget = sinceAttack <= 120L
                    && ctx.stepLen >= 25.0
                    && Math.abs(ctx.errYawAfter) <= 2.8
                    && Math.abs(ctx.errPitchAfter) <= 3.5;
            if (snappedOntoNewTarget) {
                if (lastSwitchSnapTime > 0L && ctx.now - lastSwitchSnapTime <= 3500L) {
                    switchSnapStreak++;
                } else {
                    switchSnapStreak = 1;
                }
                lastSwitchSnapTime = ctx.now;
                int limit = ctx.stepLen >= 45.0 ? 2 : 3;
                if (switchSnapStreak >= limit) {
                    flag(ctx.stepLen, 25.0);
                    switchSnapStreak = 1;
                }
            } else if (lastSwitchSnapTime > 0L && ctx.now - lastSwitchSnapTime > 4000L) {
                switchSnapStreak = 0;
            }
        }
        lastSnapTargetId = ctx.targetId;
    }

    public void onNoRotationTick(long now) {
        if (!pendingFreezeCheck) {
            return;
        }
        pendingFreezeCheck = false;
        if (lastSnapFreezeTime > 0L && now - lastSnapFreezeTime <= 8000L) {
            snapFreezeStreak++;
        } else {
            snapFreezeStreak = 1;
        }
        lastSnapFreezeTime = now;
        boolean strongSingle = pendingSnapMagnitude >= 36.0;
        if (strongSingle || snapFreezeStreak >= 2) {
            flag(pendingSnapMagnitude, 20.0);
            snapFreezeStreak = Math.max(0, snapFreezeStreak - 1);
        }
    }

    public void onAttack(long now) {
        lastAttackTime = now;
        if (preAttackRotTime > 0L && now - preAttackRotTime <= 65L) {
            waitingPostAttackSnap = true;
        }
    }

    public void onRotate(float yaw, float pitch, long now) {
        if (!initialized) {
            initialized = true;
            prevYaw = yaw;
            prevPitch = pitch;
            prevRotTime = now;
            return;
        }

        double deltaYaw = wrapAngle(yaw - prevYaw);
        double deltaPitch = pitch - prevPitch;
        double absYaw = Math.abs(deltaYaw);
        double absPitch = Math.abs(deltaPitch);

        if (waitingPostAttackSnap) {
            long sinceAttack = now - lastAttackTime;
            long totalSpan = now - preAttackRotTime;
            waitingPostAttackSnap = false;
            if (sinceAttack >= 0L && sinceAttack <= 65L && totalSpan <= 95L) {
                double swingAwayYaw = Math.abs(wrapAngle(preAttackAimYaw - yaw));
                double swingAwayPitch = Math.abs(preAttackAimPitch - pitch);
                double returnErrYaw = Math.abs(wrapAngle(yaw - preAttackBaseYaw));
                double returnErrPitch = Math.abs(pitch - preAttackBasePitch);
                boolean bracketSnap = (swingAwayYaw > 5.0 || swingAwayPitch > 3.5)
                        && returnErrYaw < 3.5 && returnErrPitch < 2.5;
                if (bracketSnap) {
                    flag(swingAwayYaw, 5.0);
                }
            }
        }

        if (pendingFreezeCheck) {
            pendingFreezeCheck = false;
            if (absYaw < 1.2 && absPitch < 1.0) {
                if (lastSnapFreezeTime > 0L && now - lastSnapFreezeTime <= 8000L) {
                    snapFreezeStreak++;
                } else {
                    snapFreezeStreak = 1;
                }
                lastSnapFreezeTime = now;
                boolean strongSingle = pendingSnapMagnitude >= 36.0 && absYaw < 0.45 && absPitch < 0.45;
                if (strongSingle || snapFreezeStreak >= 2) {
                    flag(pendingSnapMagnitude, 24.0);
                    snapFreezeStreak = Math.max(0, snapFreezeStreak - 1);
                }
            } else {
                pass(absYaw, 1.2);
            }
        }

        if (lastAttackTime > 0L && now - lastAttackTime <= 400L && (absYaw >= 18.0 || absPitch >= 12.0)) {
            pendingFreezeCheck = true;
            pendingSnapMagnitude = Math.max(absYaw, absPitch);
        }

        if (absYaw >= 5.0 || absPitch >= 3.5) {
            preAttackBaseYaw = prevYaw;
            preAttackBasePitch = prevPitch;
            preAttackAimYaw = yaw;
            preAttackAimPitch = pitch;
            preAttackRotTime = now;
        }

        prevYaw = yaw;
        prevPitch = pitch;
        prevRotTime = now;
    }

    private static double wrapAngle(double angle) {
        return AimContext.wrap180(angle);
    }
}
