package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (E)", desc = "移动目标视线中心黏着锁头检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimE extends RotationCheck {
    private static final int WINDOW = 12;

    private int count;
    private double sumAbs;
    private double sum;
    private double sumSq;
    private Point lastTargetPos;
    private int lastTargetId = -1;

    public AimE(PlayerData data) {
        super(data, Check.AimE);
    }

    public void reset() {
        count = 0;
        sumAbs = 0.0;
        sum = 0.0;
        sumSq = 0.0;
        lastTargetPos = null;
        lastTargetId = -1;
    }

    public void check(AimContext ctx, Point targetFeet) {
        if (!ctx.hasTarget || targetFeet == null) {
            return;
        }
        if (ctx.targetId != lastTargetId) {
            lastTargetId = ctx.targetId;
            lastTargetPos = targetFeet;
            return;
        }

        double targetStepXZ = 0.0;
        if (lastTargetPos != null) {
            double tdx = targetFeet.x - lastTargetPos.x;
            double tdz = targetFeet.z - lastTargetPos.z;
            targetStepXZ = Math.sqrt(tdx * tdx + tdz * tdz);
        }
        lastTargetPos = targetFeet;

        if (ctx.horizDist < 1.2 || ctx.horizDist > 4.5 || targetStepXZ < 0.10 || ctx.absDeltaYaw < 0.8) {
            return;
        }

        double yawError = ctx.errYawAfter;
        sumAbs += Math.abs(yawError);
        sum += yawError;
        sumSq += yawError * yawError;
        if (++count < WINDOW) {
            return;
        }

        double meanAbs = sumAbs / WINDOW;
        double mean = sum / WINDOW;
        double variance = Math.max(0.0, (sumSq / WINDOW) - (mean * mean));
        double stdDev = Math.sqrt(variance);

        boolean locked = meanAbs < 1.8 && stdDev < 1.4;
        report(locked, meanAbs, 1.8);
        count = 0;
        sumAbs = 0.0;
        sum = 0.0;
        sumSq = 0.0;
    }
}
