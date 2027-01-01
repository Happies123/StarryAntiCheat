package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (I)", desc = "二阶角加速度限幅与步长饱和检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimI extends RotationCheck {
    public AimI(PlayerData data) {
        super(data, Check.AimI);
    }

    private static final int ACCEL_WINDOW = 16;
    private static final int STEP_WINDOW = 12;

    private final double[] accels = new double[ACCEL_WINDOW];
    private int accelIndex;
    private int accelCount;

    private final double[] largeSteps = new double[STEP_WINDOW];
    private int stepIndex;
    private int stepCount;

    public void reset() {
        accelIndex = 0;
        accelCount = 0;
        stepIndex = 0;
        stepCount = 0;
    }

    public void check(double deltaYaw, double lastDeltaYaw) {
        double absYaw = Math.abs(deltaYaw);
        if (absYaw < 3.0) {
            return;
        }

        double absAccel = Math.abs(deltaYaw - lastDeltaYaw);
        if (absAccel >= 4.0) {
            accels[accelIndex] = absAccel;
            accelIndex = (accelIndex + 1) % ACCEL_WINDOW;
            if (accelCount < ACCEL_WINDOW) {
                accelCount++;
            }
            if (accelCount == ACCEL_WINDOW) {
                double maxAccel = 0.0;
                for (double a : accels) {
                    if (a > maxAccel) {
                        maxAccel = a;
                    }
                }
                if (maxAccel >= 14.0 && maxAccel <= 35.0) {
                    int wallHits = 0;
                    for (double a : accels) {
                        if (maxAccel - a <= 3.5) {
                            wallHits++;
                        }
                    }
                    double wallRatio = (double) wallHits / ACCEL_WINDOW;
                    boolean suspicious = wallHits >= 6;
                    report(suspicious, wallRatio, 6.0 / ACCEL_WINDOW);
                    if (suspicious) {
                        accelCount = 0;
                    }
                } else {
                    pass(0.0, 6.0 / ACCEL_WINDOW);
                }
            }
        }

        if (absYaw >= 24.0) {
            largeSteps[stepIndex] = absYaw;
            stepIndex = (stepIndex + 1) % STEP_WINDOW;
            if (stepCount < STEP_WINDOW) {
                stepCount++;
            }
            if (stepCount >= 6) {
                double maxStep = 0.0;
                for (int i = 0; i < stepCount; i++) {
                    if (largeSteps[i] > maxStep) {
                        maxStep = largeSteps[i];
                    }
                }
                int capHits = 0;
                for (int i = 0; i < stepCount; i++) {
                    if (maxStep - largeSteps[i] <= 5.5) {
                        capHits++;
                    }
                }
                if (capHits >= 5) {
                    flag(capHits, 5.0);
                    stepCount = 0;
                }
            }
        }
    }
}
