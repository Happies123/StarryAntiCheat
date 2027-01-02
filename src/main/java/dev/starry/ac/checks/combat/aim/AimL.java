package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (L)", desc = "转头二维共线、ShortStop 速度缺口与 Bezier/Sigmoid 定比衰减检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimL extends RotationCheck {
    private static final int RATIO_WINDOW = 8;

    private int lastTargetId = -1;
    private double collinearStreak;

    private double preStallSpeed;
    private double preStallDir;
    private int stallTicks;
    private double shortStopScore;

    private double ratioSum;
    private double ratioSumSq;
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
        ratioSum = 0.0;
        ratioSumSq = 0.0;
        ratioCount = 0;
        prevErrLen = Double.NaN;
        lastDeltaYaw = 0.0;
        lastDeltaPitch = 0.0;
        boxcarScore = 0.0;
        boxcarHoldTicks = 0;
        boxcarOutYaw = 0.0;
        boxcarOutPitch = 0.0;
    }

    public void check(AimContext ctx) {
        if (!ctx.hasTarget || ctx.inBurst) {
            collinearStreak = Math.max(0.0, collinearStreak - 2.0);
            stallTicks = 0;
            ratioCount = 0;
            ratioSum = 0.0;
            ratioSumSq = 0.0;
            prevErrLen = Double.NaN;
            boxcarHoldTicks = 0;
            return;
        }
        if (ctx.targetId != lastTargetId) {
            lastTargetId = ctx.targetId;
            stallTicks = 0;
            prevErrLen = Double.NaN;
            boxcarHoldTicks = 0;
            return;
        }

        if (ctx.horizDist < 0.8 || ctx.horizDist > 5.5) {
            ratioCount = 0;
            ratioSum = 0.0;
            ratioSumSq = 0.0;
            prevErrLen = Double.NaN;
            return;
        }

        double errYawBefore = ctx.errYawBefore;
        double errPitchBefore = ctx.errPitchBefore;
        double errLenBefore = AimContext.fastHypot(errYawBefore, errPitchBefore);

        double stepYaw = ctx.deltaYaw;
        double stepPitch = ctx.deltaPitch;
        double stepLen = ctx.stepLen;
        double absYaw = ctx.absDeltaYaw;
        double absPitch = ctx.absDeltaPitch;

        if (absYaw >= 1.2 && absPitch >= 0.8 && errLenBefore >= 2.5) {
            double cosSim = (stepYaw * errYawBefore + stepPitch * errPitchBefore) / (stepLen * errLenBefore);
            if (cosSim >= 0.9965) {
                collinearStreak += 1.0;
                if (collinearStreak >= 8.0) {
                    flag(collinearStreak, 8.0);
                    collinearStreak = 4.0;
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
                    ratioSum += ratio;
                    ratioSumSq += ratio * ratio;
                    if (++ratioCount >= RATIO_WINDOW) {
                        double mean = ratioSum / RATIO_WINDOW;
                        double var = Math.max(0.0, (ratioSumSq / RATIO_WINDOW) - (mean * mean));
                        double std = Math.sqrt(var);
                        report(std < 0.018 && mean >= 0.20 && mean <= 0.65, std, 0.018);
                        ratioCount = 0;
                        ratioSum = 0.0;
                        ratioSumSq = 0.0;
                    }
                } else {
                    ratioCount = 0;
                    ratioSum = 0.0;
                    ratioSumSq = 0.0;
                }
            } else {
                ratioCount = 0;
                ratioSum = 0.0;
                ratioSumSq = 0.0;
            }
        } else if (errLenBefore < 1.5) {
            ratioCount = 0;
            ratioSum = 0.0;
            ratioSumSq = 0.0;
        }
        prevErrLen = errLenBefore;

        double errYawAfter = Math.abs(ctx.errYawAfter);
        if (boxcarHoldTicks > 0) {
            double backDot = stepYaw * boxcarOutYaw + stepPitch * boxcarOutPitch;
            double outMag = AimContext.fastHypot(boxcarOutYaw, boxcarOutPitch);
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
                && AimContext.fastHypot(lastDeltaYaw, lastDeltaPitch) <= 2.0) {
            boxcarHoldTicks = 1;
            boxcarOutYaw = stepYaw;
            boxcarOutPitch = stepPitch;
        }

        lastDeltaYaw = stepYaw;
        lastDeltaPitch = stepPitch;
    }
}
