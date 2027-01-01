package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Point;

@CheckInfo(name = "Aim (H)", desc = "双轴线性耦合与平滑衰减特征检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimH extends RotationCheck {
    public AimH(PlayerData data) {
        super(data, Check.AimH);
    }

    private static final int RATIO_WINDOW = 6;
    private static final int DECAY_WINDOW = 12;

    private final double[] axisRatios = new double[RATIO_WINDOW];
    private int ratioIndex;
    private int ratioCount;

    private final double[] gains = new double[DECAY_WINDOW];
    private final boolean[] overshoots = new boolean[DECAY_WINDOW];
    private int decayIndex;
    private int decayCount;

    private double prevIdealAbsYaw = -1.0;
    private double prevGain = -1.0;
    private int cliffCount;
    private long lastCliffTime = -1L;

    public void reset() {
        ratioIndex = 0;
        ratioCount = 0;
        decayIndex = 0;
        decayCount = 0;
        prevIdealAbsYaw = -1.0;
        prevGain = -1.0;
        cliffCount = 0;
        lastCliffTime = -1L;
    }

    public void check(long now, float prevYaw, float curYaw, double deltaYaw, double deltaPitch,
                      Point eyePos, Point targetFeet) {
        double absYaw = Math.abs(deltaYaw);
        double absPitch = Math.abs(deltaPitch);

        if (absYaw > 1.8 && absPitch > 1.2) {
            double r = absYaw / absPitch;
            axisRatios[ratioIndex] = r;
            ratioIndex = (ratioIndex + 1) % RATIO_WINDOW;
            if (ratioCount < RATIO_WINDOW) {
                ratioCount++;
            }
            if (ratioCount == RATIO_WINDOW) {
                double mean = 0.0;
                for (double v : axisRatios) {
                    mean += v;
                }
                mean /= RATIO_WINDOW;
                double var = 0.0;
                for (double v : axisRatios) {
                    double d = v - mean;
                    var += d * d;
                }
                double relStd = Math.sqrt(var / RATIO_WINDOW) / Math.max(mean, 0.1);
                boolean linearSuspicious = relStd < 0.042;
                report(linearSuspicious, relStd, 0.042);
                if (linearSuspicious) {
                    ratioCount = 0;
                }
            }
        }

        if (eyePos == null || targetFeet == null) {
            prevIdealAbsYaw = -1.0;
            prevGain = -1.0;
            return;
        }
        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double distSq = dx * dx + dz * dz;
        if (distSq < 0.64 || distSq > 42.25) {
            prevIdealAbsYaw = -1.0;
            prevGain = -1.0;
            return;
        }

        double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double idealDeltaYaw = wrapAngle(targetYaw - prevYaw);
        double absIdeal = Math.abs(idealDeltaYaw);
        double afterError = wrapAngle(targetYaw - curYaw);

        if (absIdeal >= 3.0 && absYaw >= 0.8) {
            double gain = deltaYaw / idealDeltaYaw;
            boolean overshot = (idealDeltaYaw * afterError) < -0.25;

            if (prevIdealAbsYaw >= 64.0 && prevIdealAbsYaw <= 135.0
                    && absIdeal >= 20.0 && absIdeal <= 62.5
                    && prevGain >= 0.65 && (prevGain - gain) >= 0.24) {
                if (lastCliffTime > 0L && now - lastCliffTime <= 15000L) {
                    cliffCount++;
                } else {
                    cliffCount = 1;
                }
                lastCliffTime = now;
                if (cliffCount >= 2) {
                    flag(prevGain - gain, 0.24);
                    cliffCount = 0;
                }
            }
            prevIdealAbsYaw = absIdeal;
            prevGain = gain;

            gains[decayIndex] = gain;
            overshoots[decayIndex] = overshot;
            decayIndex = (decayIndex + 1) % DECAY_WINDOW;
            if (decayCount < DECAY_WINDOW) {
                decayCount++;
            }

            if (decayCount == DECAY_WINDOW) {
                int inBand = 0;
                int overshootCount = 0;
                for (int i = 0; i < DECAY_WINDOW; i++) {
                    if (gains[i] >= 0.46 && gains[i] <= 1.03) {
                        inBand++;
                    }
                    if (overshoots[i]) {
                        overshootCount++;
                    }
                }
                double bandRatio = (double) inBand / DECAY_WINDOW;
                boolean decaySuspicious = bandRatio >= 0.83 && overshootCount == 0;
                report(decaySuspicious, bandRatio, 0.83);
                if (decaySuspicious) {
                    decayCount = 0;
                }
            }
        }
    }

    private static double wrapAngle(double angle) {
        return Math.IEEEremainder(angle, 360.0);
    }
}
