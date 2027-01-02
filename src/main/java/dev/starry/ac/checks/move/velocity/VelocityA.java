package dev.starry.ac.checks.move.velocity;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Velocity (A)", desc = "水平击退矢量投影、99% WASD 模拟与滞空动量反转检测", category = Category.MOVEMENT, subCategory = SubCategory.VELOCITY)
public final class VelocityA extends PacketCheck {
    public VelocityA(PlayerData data) {
        super(data, Check.VelocityA);
    }

    private static final int RATIO_WINDOW = 4;
    private static final double SIM_ERROR_LIMIT = 0.0035;

    private final double[] ratios = new double[RATIO_WINDOW];
    private int ratioIndex;
    private int ratioCount;

    public boolean flagReversal(double actualProjected, double minExpected) {
        return flag(actualProjected, minExpected);
    }

    public void passClean(double actualProjected, double expected) {
        pass(actualProjected, expected);
    }

    public void reset() {
        ratioIndex = 0;
        ratioCount = 0;
    }

    public static double minExpected(double appliedHorizontal, boolean trulyAirborne, boolean attackedDuringWindow) {
        if (attackedDuringWindow) {
            return appliedHorizontal * 0.52;
        }
        if (trulyAirborne) {
            return Math.min(appliedHorizontal * 0.86, appliedHorizontal - 0.052);
        }
        return Math.max(appliedHorizontal * 0.50, appliedHorizontal - 0.145);
    }

    public boolean evaluate(double appliedVX, double appliedVZ, double appliedHorizontal,
                            double bestStepX, double bestStepZ, double maxProjectedStep,
                            float prevYaw, float peakYaw, boolean trulyAirborne,
                            boolean jumpedOnPeakTick, boolean attackedDuringWindow,
                            boolean sneaking, boolean usingItem, boolean entityPushed,
                            boolean deferPass, int pingMs) {
        if (appliedHorizontal < 0.25) {
            return false;
        }

        if (appliedHorizontal >= 0.30) {
            double expected = minExpected(appliedHorizontal, trulyAirborne, attackedDuringWindow);
            if (entityPushed) {
                expected = Math.max(0.08, expected - 0.06);
            }
            if (maxProjectedStep < expected) {
                return flag(maxProjectedStep, expected);
            }
        }

        if (trulyAirborne && !jumpedOnPeakTick && !attackedDuringWindow && !entityPushed && pingMs <= 100 && appliedHorizontal >= 0.36) {
            double bestSimErr = minAirborneInputError(appliedVX, appliedVZ, bestStepX, bestStepZ, prevYaw, peakYaw, sneaking, usingItem);
            double actualHoriz = Math.hypot(bestStepX, bestStepZ);
            boolean reduced = maxProjectedStep < appliedHorizontal - 0.0030
                    && actualHoriz < appliedHorizontal + 0.030;
            if (reduced && bestSimErr > SIM_ERROR_LIMIT) {
                return flag(bestSimErr, SIM_ERROR_LIMIT);
            }
        }

        if (trulyAirborne && !attackedDuringWindow && !entityPushed && appliedHorizontal >= 0.30) {
            double ratio = Math.max(0.0, maxProjectedStep / appliedHorizontal);
            ratios[ratioIndex] = ratio;
            ratioIndex = (ratioIndex + 1) % RATIO_WINDOW;
            if (ratioCount < RATIO_WINDOW) {
                ratioCount++;
            }
            if (ratioCount == RATIO_WINDOW) {
                double sum = 0.0;
                double max = 0.0;
                for (double r : ratios) {
                    sum += r;
                    if (r > max) {
                        max = r;
                    }
                }
                double avg = sum / RATIO_WINDOW;
                if (avg < 0.875 && max < 0.92) {
                    ratioCount = 0;
                    return flag(avg, 0.875);
                }
            }
        }

        if (!deferPass) {
            pass(maxProjectedStep, appliedHorizontal);
        }
        return false;
    }

    private static double minAirborneInputError(double vx, double vz, double stepX, double stepZ,
                                                float prevYaw, float peakYaw, boolean sneaking, boolean usingItem) {
        double minErr = Math.hypot(stepX - vx, stepZ - vz);
        float[] yaws = (Math.abs(prevYaw - peakYaw) > 0.01F)
                ? new float[]{peakYaw, prevYaw, (prevYaw + peakYaw) * 0.5F}
                : new float[]{peakYaw};

        double[] frictions = (sneaking || usingItem)
                ? new double[]{0.02, 0.026, 0.006, 0.004}
                : new double[]{0.02, 0.026};

        for (float yaw : yaws) {
            double rad = Math.toRadians(yaw);
            double sin = Math.sin(rad);
            double cos = Math.cos(rad);
            for (double friction : frictions) {
                for (int fi = -1; fi <= 1; fi++) {
                    for (int si = -1; si <= 1; si++) {
                        if (fi == 0 && si == 0) {
                            continue;
                        }
                        double[] mags = {0.98, 1.0};
                        for (double mag : mags) {
                            double forward = fi * mag;
                            double strafe = si * mag;
                            double dist = Math.hypot(strafe, forward);
                            if (dist < 1.0) {
                                dist = 1.0;
                            }
                            double scale = friction / dist;
                            double s = strafe * scale;
                            double f = forward * scale;
                            double predX = vx + (s * cos - f * sin);
                            double predZ = vz + (f * cos + s * sin);
                            double err = Math.hypot(stepX - predX, stepZ - predZ);
                            if (err < minErr) {
                                minErr = err;
                            }
                        }
                    }
                }
            }
        }
        return minErr;
    }
}
