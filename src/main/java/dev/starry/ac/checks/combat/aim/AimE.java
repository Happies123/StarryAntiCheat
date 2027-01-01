package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Point;

@CheckInfo(name = "Aim (E)", desc = "移动目标视线中心黏着锁头检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimE extends RotationCheck {
    public AimE(PlayerData data) {
        super(data, Check.AimE);
    }

    private static final int WINDOW = 25;

    private final double[] errorWindow = new double[WINDOW];
    private int count;
    private Point lastTargetPos;
    private int lastTargetId = -1;

    public void reset() {
        count = 0;
        lastTargetPos = null;
        lastTargetId = -1;
    }

    public void check(int targetId, Point eyePos, Point targetFeet, float yaw, double absDeltaYaw) {
        if (targetId < 0 || eyePos == null || targetFeet == null) {
            return;
        }
        if (targetId != lastTargetId) {
            lastTargetId = targetId;
            lastTargetPos = targetFeet;
            count = 0;
            return;
        }

        double targetStepXZ = 0.0;
        if (lastTargetPos != null) {
            double tdx = targetFeet.x - lastTargetPos.x;
            double tdz = targetFeet.z - lastTargetPos.z;
            targetStepXZ = Math.sqrt(tdx * tdx + tdz * tdz);
        }
        lastTargetPos = targetFeet;

        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        if (horizDist < 1.2 || horizDist > 4.5 || targetStepXZ < 0.10 || absDeltaYaw < 0.8) {
            return;
        }

        double idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double yawError = Math.IEEEremainder(idealYaw - yaw, 360.0);

        errorWindow[count++] = yawError;
        if (count < WINDOW) {
            return;
        }

        double sumAbs = 0.0;
        double sum = 0.0;
        for (int i = 0; i < WINDOW; i++) {
            sumAbs += Math.abs(errorWindow[i]);
            sum += errorWindow[i];
        }
        double meanAbs = sumAbs / WINDOW;
        double mean = sum / WINDOW;
        double variance = 0.0;
        for (int i = 0; i < WINDOW; i++) {
            double diff = errorWindow[i] - mean;
            variance += diff * diff;
        }
        double stdDev = Math.sqrt(variance / WINDOW);

        boolean locked = meanAbs < 1.8 && stdDev < 1.4;
        report(locked, meanAbs, 1.8);
        count = 0;
    }
}
