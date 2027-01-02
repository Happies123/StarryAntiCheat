package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.combat.aim.*;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

public final class AimTracker {
    private final AimA aimA;
    private final AimB aimB;
    private final AimC aimC;
    private final AimD aimD;
    private final AimE aimE;
    private final AimF aimF;
    private final AimG aimG;
    private final AimH aimH;
    private final AimI aimI;
    private final AimJ aimJ;
    private final AimK aimK;
    private final AimL aimL;
    private final AimM aimM;
    private final AimN aimN;
    private final AimContext ctx = new AimContext();
    private final PlayerData data;

    public AimTracker(PlayerData data) {
        this.aimA = new AimA(data);
        this.aimB = new AimB(data);
        this.aimC = new AimC(data);
        this.aimD = new AimD(data);
        this.aimE = new AimE(data);
        this.aimF = new AimF(data);
        this.aimG = new AimG(data);
        this.aimH = new AimH(data);
        this.aimI = new AimI(data);
        this.aimJ = new AimJ(data);
        this.aimK = new AimK(data);
        this.aimL = new AimL(data);
        this.aimM = new AimM(data);
        this.aimN = new AimN(data);
        this.data = data;
    }

    private boolean initialized;
    private float lastYaw;
    private float lastPitch;
    private double lastDeltaYaw;
    private double lastDeltaPitch;
    private long lastAttackTime = -1L;
    private int lastTargetEntityId = -1;

    private boolean enabled(Check check) {
        return data.plugin.settings.rules.get(check).enabled;
    }

    public void reset() {
        initialized = false;
        lastDeltaYaw = 0.0;
        lastDeltaPitch = 0.0;
        lastAttackTime = -1L;
        lastTargetEntityId = -1;
        aimA.reset();
        aimB.reset();
        aimC.reset();
        aimD.reset();
        aimE.reset();
        aimF.reset();
        aimG.reset();
        aimH.reset();
        aimI.reset();
        aimJ.reset();
        aimK.reset();
        aimL.reset();
        aimM.reset();
        aimN.reset();
    }

    public int lastTargetEntityId() {
        return lastTargetEntityId;
    }

    public void attack(long now, int targetEntityId) {
        lastAttackTime = now;
        lastTargetEntityId = targetEntityId;
        if (enabled(Check.AimA)) {
            aimA.attack(now);
        }
        if (enabled(Check.AimC)) {
            aimC.onAttack(now);
        }
        if (enabled(Check.AimG)) {
            aimG.onAttack(now);
        }
    }

    public void onNoRotationTick(long now) {
        if (lastAttackTime >= 0L && now - lastAttackTime <= 1500L && enabled(Check.AimG)) {
            aimG.onNoRotationTick(now);
        }
    }

    public void rotate(float yaw, float pitch, long now, Point eyePos, Point targetFeet, double targetHalfHeight) {
        long sinceAttack = lastAttackTime >= 0L ? (now - lastAttackTime) : Long.MAX_VALUE;
        boolean inCombat = sinceAttack <= 1500L;

        if (enabled(Check.AimA)) {
            aimA.rotate(yaw, pitch, now);
        }
        if (enabled(Check.AimG)) {
            aimG.onRotate(yaw, pitch, now);
        }
        if (enabled(Check.AimM)) {
            aimM.check(yaw, pitch, now, inCombat);
        }

        if (!initialized) {
            initialized = true;
            lastYaw = yaw;
            lastPitch = pitch;
            return;
        }

        boolean inBurst = inCombat && data.inbox.transactions.inBurstRecovery(now);
        ctx.populate(now, lastTargetEntityId, inCombat, inBurst, lastYaw, yaw, lastPitch, pitch, eyePos, targetFeet, targetHalfHeight);
        double absLastDeltaPitch = Math.abs(lastDeltaPitch);
        boolean rotated = ctx.absDeltaYaw > 0.0 || ctx.absDeltaPitch > 0.0;

        if (inCombat) {
            if (rotated && enabled(Check.AimB)) {
                aimB.check(pitch, ctx.absDeltaYaw, ctx.absDeltaPitch, absLastDeltaPitch);
            }
            if (enabled(Check.AimF)) {
                aimF.checkCombat(yaw, pitch, ctx.absDeltaYaw, ctx.absDeltaPitch);
            }
            if (enabled(Check.AimH)) {
                aimH.check(ctx);
            }
            if (rotated && enabled(Check.AimI)) {
                aimI.check(ctx.deltaYaw, lastDeltaYaw);
            }
            if (sinceAttack <= 1200L) {
                if (enabled(Check.AimC)) {
                    aimC.check(lastTargetEntityId, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
                }
                if (rotated && enabled(Check.AimD)) {
                    aimD.check(pitch, ctx.absDeltaYaw, ctx.absDeltaPitch);
                }
            }
            if (sinceAttack <= 1000L) {
                if (enabled(Check.AimE)) {
                    aimE.check(ctx, targetFeet);
                }
                if (enabled(Check.AimJ)) {
                    aimJ.check(lastTargetEntityId, data.totalTicks, now, eyePos, targetFeet, targetHalfHeight, lastYaw, yaw, lastPitch, pitch);
                }
                if (enabled(Check.AimK)) {
                    aimK.check(lastTargetEntityId, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
                }
                if (enabled(Check.AimL)) {
                    aimL.check(ctx);
                }
                if (enabled(Check.AimN)) {
                    aimN.check(lastTargetEntityId, now, ctx.horizDist, ctx.idealYaw, lastYaw, yaw, ctx.deltaYaw);
                }
                if (enabled(Check.AimG)) {
                    aimG.onCombatSnapSwitch(ctx, sinceAttack);
                }
            }
        } else if (enabled(Check.AimF)) {
            aimF.observeNonCombat(yaw, pitch, ctx.absDeltaYaw, ctx.absDeltaPitch);
        }

        lastYaw = yaw;
        lastPitch = pitch;
        lastDeltaYaw = ctx.deltaYaw;
        lastDeltaPitch = ctx.deltaPitch;
    }
}
