package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (L)", desc = "FDPClient 现代转头引擎二维共线、ShortStop 速度缺口与 Bezier/Sigmoid 定比衰减检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimL extends RotationCheck {
    private static final double TARGET_HALF_HEIGHT = 0.9;
    private static final int RATIO_WINDOW = 10;

    private int lastTargetId = -1;
    private double collinearStreak;

    private double preStallSpeed;
    private double preStallDir;
    private int stallTicks;
    private double shortStopScore;

    private final double[] ratios = new double[RATIO_WINDOW];
    private int ratioCount;
    private double prevErrLen = Double.NaN;

    private double lastDeltaYaw;
    private double lastDeltaPitch;
    private double boxcarScore;
    private int boxcarHoldTicks;
    private double boxcarOutYaw;
    private double boxcarOutPitch;

    public AimL(PlayerData data) {
        super(data, Check.AimL);
    }

    public void reset() {
        lastTargetId = -1;
        collinearStreak = 0.0;
        preStallSpeed = 0.0;
        preStallDir = 0.0;
        stallTicks = 0;
        shortStopScore = 0.0;
        ratioCount = 0;
        prevErrLen = Double.NaN;
        lastDeltaYaw = 0.0;
        lastDeltaPitch = 0.0;
        boxcarScore = 0.0;
        boxcarHoldTicks = 0;
        boxcarOutYaw = 0.0;
        boxcarOutPitch = 0.0;
    }

    private static double yawDelta(double from, double to) {
        return Math.IEEEremainder(to - from, 360.0);
    }

    public void check(int targetId, long now, Point eyePos, Point targetFeet,
                      float fromYaw, float yaw, float fromPitch, float pitch) {
        if (targetId < 0 || eyePos == null || targetFeet == null || data.inbox.transactions.inBurstRecovery(now)) {
            collinearStreak = Math.max(0.0, collinearStreak - 2.0);
            stallTicks = 0;
            ratioCount = 0;
            prevErrLen = Double.NaN;
            boxcarHoldTicks = 0;
            return;
        }
        if (targetId != lastTargetId) {
            lastTargetId = targetId;
            collinearStreak = 0.0;
            stallTicks = 0;
            ratioCount = 0;
            prevErrLen = Double.NaN;
            boxcarHoldTicks = 0;
            return;
        }

        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < 0.8 || horizDist > 5.5) {
            ratioCount = 0;
            prevErrLen = Double.NaN;
            return;
        }

        double dy = (targetFeet.y + TARGET_HALF_HEIGHT) - eyePos.y;
        double idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double idealPitch = Math.toDegrees(-Math.atan2(dy, horizDist));

        double errYawBefore = yawDelta(fromYaw, idealYaw);
        double errPitchBefore = idealPitch - fromPitch;
        double errLenBefore = Math.hypot(errYawBefore, errPitchBefore);

        double stepYaw = yawDelta(fromYaw, yaw);
        double stepPitch = pitch - fromPitch;
        double stepLen = Math.hypot(stepYaw, stepPitch);
        double absYaw = Math.abs(stepYaw);
        double absPitch = Math.abs(stepPitch);

        if (absYaw >= 1.2 && absPitch >= 0.8 && errLenBefore >= 2.5) {
            double cosSim = (stepYaw * errYawBefore + stepPitch * errPitchBefore) / (stepLen * errLenBefore);
            if (cosSim >= 0.9965) {
                collinearStreak += 1.0;
                if (collinearStreak >= 11.0) {
                    flag(collinearStreak, 11.0);
                    collinearStreak = 5.0;
                }
            } else {
                collinearStreak = Math.max(0.0, collinearStreak - 1.5);
            }
        } else if (stepLen > 0.3) {
            collinearStreak = Math.max(0.0, collinearStreak - 0.35);
        }

        if (stallTicks > 0) {
            if (stepLen <= 0.16 && errLenBefore >= 2.8) {
                stallTicks++;
                if (stallTicks > 5) {
                    stallTicks = 0;
                }
            } else {
                boolean sameDir = (stepYaw * preStallDir) > 0.0;
                if (sameDir && absYaw >= 3.8 && preStallSpeed >= 3.8 && errLenBefore >= 2.5) {
                    shortStopScore += 1.0;
                    if (shortStopScore >= 3.0) {
                        flag(shortStopScore, 3.0);
                        shortStopScore = 1.0;
                    }
                } else {
                    shortStopScore = Math.max(0.0, shortStopScore - 0.25);
                }
                stallTicks = 0;
            }
        } else if (preStallSpeed >= 3.8 && stepLen <= 0.16 && errLenBefore >= 3.0) {
            stallTicks = 1;
        } else if (absYaw >= 3.8) {
            preStallSpeed = absYaw;
            preStallDir = Math.signum(stepYaw);
            shortStopScore = Math.max(0.0, shortStopScore - 0.05);
        } else {
            preStallSpeed = 0.0;
        }

        if (!Double.isNaN(prevErrLen) && errLenBefore >= 3.0 && stepLen >= 0.8 && stepLen < errLenBefore * 0.92) {
            double dot = stepYaw * errYawBefore + stepPitch * errPitchBefore;
            if (dot > 0.0) {
                double ratio = stepLen / errLenBefore;
                if (ratio >= 0.15 && ratio <= 0.72) {
                    ratios[ratioCount++] = ratio;
                    if (ratioCount >= RATIO_WINDOW) {
                        double mean = 0.0;
                        for (int i = 0; i < RATIO_WINDOW; i++) {
                            mean += ratios[i];
                        }
                        mean /= RATIO_WINDOW;
                        double var = 0.0;
                        for (int i = 0; i < RATIO_WINDOW; i++) {
                            double d = ratios[i] - mean;
                            var += d * d;
                        }
                        double std = Math.sqrt(var / RATIO_WINDOW);
                        report(std < 0.018 && mean >= 0.20 && mean <= 0.65, std, 0.018);
                        ratioCount = 0;
                    }
                } else {
                    ratioCount = 0;
                }
            } else {
                ratioCount = 0;
            }
        } else if (errLenBefore < 1.5) {
            ratioCount = 0;
        }
        prevErrLen = errLenBefore;

        double errYawAfter = Math.abs(yawDelta(idealYaw, yaw));
        if (boxcarHoldTicks > 0) {
            double backDot = stepYaw * boxcarOutYaw + stepPitch * boxcarOutPitch;
            double outMag = Math.hypot(boxcarOutYaw, boxcarOutPitch);
            if (backDot < 0.0 && Math.abs(stepLen - outMag) <= 1.2 && errYawAfter <= 1.2) {
                boxcarScore += 1.0;
                if (boxcarScore >= 3.0) {
                    flag(boxcarScore, 3.0);
                    boxcarScore = 1.0;
                }
                boxcarHoldTicks = 0;
            } else if (++boxcarHoldTicks > 6) {
                boxcarHoldTicks = 0;
                boxcarScore = Math.max(0.0, boxcarScore - 0.3);
            }
        } else if (Math.abs(errYawBefore) <= 1.5 && stepLen >= 3.5 && errYawAfter >= 3.0
                && Math.hypot(lastDeltaYaw, lastDeltaPitch) <= 2.0) {
            boxcarHoldTicks = 1;
            boxcarOutYaw = stepYaw;
            boxcarOutPitch = stepPitch;
        }

        lastDeltaYaw = stepYaw;
        lastDeltaPitch = stepPitch;
    }
}
