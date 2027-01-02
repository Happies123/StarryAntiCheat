package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (C)", desc = "中小角度 Silent KillAura 甩头回正与纯水平 Ghost AimAssist 磁吸检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimC extends RotationCheck {
    private static final int ASSIST_WINDOW = 16;

    private int lastTargetId = -1;
    private Point lastTargetFeet;

    private boolean snapActive;
    private float preSnapYaw;
    private float preSnapPitch;
    private double snapTargetYaw;
    private long snapTime;
    private boolean attackedInSnap;
    private int snapTicks;
    private double silentHits;

    private int assistSamples;
    private int flatPitchPulls;
    private int overshootCount;
    private double totalPullDeg;

    public AimC(PlayerData data) {
        super(data, Check.AimC);
    }

    public void reset() {
        lastTargetId = -1;
        lastTargetFeet = null;
        snapActive = false;
        attackedInSnap = false;
        snapTicks = 0;
        silentHits = 0.0;
        clearAssist();
    }

    private void clearAssist() {
        assistSamples = 0;
        flatPitchPulls = 0;
        overshootCount = 0;
        totalPullDeg = 0.0;
    }

    private static double yawDelta(double from, double to) {
        return AimContext.wrap180(to - from);
    }

    public void onAttack(long now) {
        if (snapActive && now - snapTime <= 120L) {
            attackedInSnap = true;
        }
    }

    public void check(int targetId, long now, Point eyePos, Point targetFeet,
                      float fromYaw, float yaw, float fromPitch, float pitch) {
        if (targetId < 0 || eyePos == null || targetFeet == null || data.inbox.transactions.inBurstRecovery(now)) {
            snapActive = false;
            attackedInSnap = false;
            clearAssist();
            return;
        }
        if (targetId != lastTargetId) {
            lastTargetId = targetId;
            lastTargetFeet = targetFeet;
            snapActive = false;
            attackedInSnap = false;
            clearAssist();
            return;
        }

        double targetMove = 0.0;
        if (lastTargetFeet != null) {
            targetMove = AimContext.fastHypot(targetFeet.x - lastTargetFeet.x, targetFeet.z - lastTargetFeet.z);
        }
        lastTargetFeet = targetFeet;

        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double horizDist = AimContext.fastHypot(dx, dz);
        if (horizDist < 0.9 || horizDist > 5.0) {
            clearAssist();
            return;
        }

        double idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double deltaYaw = yawDelta(fromYaw, yaw);
        double absYaw = Math.abs(deltaYaw);
        double absPitch = Math.abs(pitch - fromPitch);
        double errBefore = yawDelta(fromYaw, idealYaw);
        double errAfter = yawDelta(yaw, idealYaw);

        if (snapActive) {
            snapTicks++;
            double returnErr = AimContext.fastHypot(yawDelta(preSnapYaw, yaw), preSnapPitch - pitch);
            double preToTarget = Math.abs(yawDelta(preSnapYaw, snapTargetYaw));
            if (attackedInSnap && snapTicks <= 3 && now - snapTime <= 220L && returnErr <= 2.2 && preToTarget >= 16.0) {
                silentHits += 1.0;
                if (silentHits >= 2.0) {
                    flag(returnErr, 2.2);
                    silentHits = 0.5;
                }
                snapActive = false;
                attackedInSnap = false;
            } else if (snapTicks > 3 || now - snapTime > 220L) {
                snapActive = false;
                attackedInSnap = false;
                silentHits = Math.max(0.0, silentHits - 0.15);
            }
        } else if (absYaw >= 18.0 && absYaw <= 68.0 && Math.abs(errAfter) <= 5.5 && Math.abs(errBefore) >= 16.0) {
            snapActive = true;
            preSnapYaw = fromYaw;
            preSnapPitch = fromPitch;
            snapTargetYaw = idealYaw;
            snapTime = now;
            snapTicks = 0;
            attackedInSnap = false;
        }

        double absErrBefore = Math.abs(errBefore);
        double absErrAfter = Math.abs(errAfter);
        if (targetMove >= 0.04 && absErrBefore >= 1.5 && absErrBefore <= 25.0 && absYaw >= 0.35 && absYaw <= 12.0) {
            boolean pullingToward = (deltaYaw * errBefore) > 0.0;
            if (pullingToward) {
                assistSamples++;
                totalPullDeg += absYaw;
                if (absPitch <= 0.06) {
                    flatPitchPulls++;
                }
                if ((errBefore * errAfter) < 0.0) {
                    overshootCount++;
                }
                if (assistSamples >= ASSIST_WINDOW) {
                    double flatRatio = (double) flatPitchPulls / assistSamples;
                    boolean ghostPull = flatRatio >= 0.80 && overshootCount <= 1 && totalPullDeg >= 16.0;
                    report(ghostPull, flatRatio, 0.80);
                    clearAssist();
                }
            } else if (absYaw > 1.2) {
                clearAssist();
            }
        } else if (absErrAfter > 28.0) {
            clearAssist();
        }
    }
}
