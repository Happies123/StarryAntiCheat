package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.combat.aim.*;
import dev.starry.ac.core.Point;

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
        this.data = data;
    }

    private boolean initialized;
    private float lastYaw;
    private float lastPitch;
    private double lastDeltaYaw;
    private double lastDeltaPitch;
    private long lastAttackTime = -1L;
    private int lastTargetEntityId = -1;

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
    }

    public int lastTargetEntityId() {
        return lastTargetEntityId;
    }

    public void attack(long now, int targetEntityId) {
        lastAttackTime = now;
        lastTargetEntityId = targetEntityId;
        aimA.attack(now);
        aimC.onAttack(now);
        aimG.onAttack(now);
    }

    public void rotate(float yaw, float pitch, long now, Point eyePos, Point targetFeet) {
        aimA.rotate(yaw, pitch, now);
        aimG.onRotate(yaw, pitch, now);

        if (!initialized) {
            initialized = true;
            lastYaw = yaw;
            lastPitch = pitch;
            return;
        }

        double deltaYaw = Math.IEEEremainder(yaw - lastYaw, 360.0);
        double deltaPitch = pitch - lastPitch;
        double absDeltaYaw = Math.abs(deltaYaw);
        double absDeltaPitch = Math.abs(deltaPitch);
        double absLastDeltaPitch = Math.abs(lastDeltaPitch);

        boolean inCombat = lastAttackTime >= 0L && now - lastAttackTime <= 1500L;
        if (inCombat) {
            aimB.check(pitch, absDeltaYaw, absDeltaPitch, absLastDeltaPitch);
            aimF.checkCombat(yaw, pitch, absDeltaYaw, absDeltaPitch);
            aimH.check(now, lastYaw, yaw, deltaYaw, deltaPitch, eyePos, targetFeet);
            aimI.check(deltaYaw, lastDeltaYaw);
            if (now - lastAttackTime <= 1200L) {
                aimC.check(lastTargetEntityId, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
                aimD.check(pitch, absDeltaYaw, absDeltaPitch);
            }
            if (now - lastAttackTime <= 1000L) {
                aimE.check(lastTargetEntityId, eyePos, targetFeet, yaw, absDeltaYaw);
                aimJ.check(lastTargetEntityId, data.totalTicks, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
                aimK.check(lastTargetEntityId, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
                aimL.check(lastTargetEntityId, now, eyePos, targetFeet, lastYaw, yaw, lastPitch, pitch);
            }
        } else {
            aimF.observeNonCombat(yaw, pitch, absDeltaYaw, absDeltaPitch);
        }

        lastYaw = yaw;
        lastPitch = pitch;
        lastDeltaYaw = deltaYaw;
        lastDeltaPitch = deltaPitch;
    }
}
