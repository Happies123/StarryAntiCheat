package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (H)", desc = "双轴线性耦合与平滑衰减特征检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimH extends RotationCheck {
    private static final int RATIO_WINDOW = 6;
    private static final int DECAY_WINDOW = 8;

    private final double[] axisRatios = new double[RATIO_WINDOW];
    private int ratioIndex;
    private int ratioCount;
    private double ratioSum;
    private double ratioSumSq;

    private final boolean[] inBandRing = new boolean[DECAY_WINDOW];
    private final boolean[] overshootRing = new boolean[DECAY_WINDOW];
    private int decayIndex;
    private int decayCount;
    private int inBandCount;
    private int overshootCount;

    private double prevIdealAbsYaw = -1.0;
    private double prevGain = -1.0;
    private int cliffCount;
    private long lastCliffTime = -1L;
    private boolean pendingBrakeCheck;
    private double brakePrevStep;
    private int brakeStreak;
    private long lastBrakeTime = -1L;

    public AimH(PlayerData data) {
        super(data, Check.AimH);
    }

    public void reset() {
        ratioIndex = 0;
        ratioCount = 0;
        ratioSum = 0.0;
        ratioSumSq = 0.0;
        decayIndex = 0;
        decayCount = 0;
        inBandCount = 0;
        overshootCount = 0;
        prevIdealAbsYaw = -1.0;
        prevGain = -1.0;
        cliffCount = 0;
        lastCliffTime = -1L;
        pendingBrakeCheck = false;
        brakePrevStep = 0.0;
        brakeStreak = 0;
        lastBrakeTime = -1L;
    }

    public void check(AimContext ctx) {
        if (ctx.absDeltaYaw > 1.8 && ctx.absDeltaPitch > 1.2) {
            double r = ctx.absDeltaYaw / ctx.absDeltaPitch;
            if (ratioCount == RATIO_WINDOW) {
                double old = axisRatios[ratioIndex];
                ratioSum -= old;
                ratioSumSq -= old * old;
            } else {
                ratioCount++;
            }
            axisRatios[ratioIndex] = r;
            ratioSum += r;
            ratioSumSq += r * r;
            ratioIndex = (ratioIndex + 1) % RATIO_WINDOW;

            if (ratioCount == RATIO_WINDOW) {
                double mean = ratioSum / RATIO_WINDOW;
                double var = Math.max(0.0, (ratioSumSq / RATIO_WINDOW) - (mean * mean));
                double relStd = Math.sqrt(var) / Math.max(mean, 0.1);
                boolean linearSuspicious = relStd < 0.042;
                report(linearSuspicious, relStd, 0.042);
                if (linearSuspicious) {
                    ratioCount = 0;
                    ratioSum = 0.0;
                    ratioSumSq = 0.0;
                }
            }
        }

        if (pendingBrakeCheck) {
            pendingBrakeCheck = false;
            boolean deadBrake = ctx.absDeltaYaw <= brakePrevStep * 0.38
                    && (!ctx.hasTarget || Math.abs(ctx.errYawAfter) <= 3.0);
            if (deadBrake) {
                if (lastBrakeTime > 0L && ctx.now - lastBrakeTime <= 6000L) {
                    brakeStreak++;
                } else {
                    brakeStreak = 1;
                }
                lastBrakeTime = ctx.now;
                if (brakeStreak >= 2) {
                    flag(brakePrevStep, 18.0);
                    brakeStreak = 0;
                }
            } else {
                brakeStreak = Math.max(0, brakeStreak - 1);
            }
        }

        if (!ctx.hasTarget || ctx.distSq < 0.64 || ctx.distSq > 42.25) {
            prevIdealAbsYaw = -1.0;
            prevGain = -1.0;
            return;
        }

        double idealDeltaYaw = ctx.errYawBefore;
        double absIdeal = Math.abs(idealDeltaYaw);
        double afterError = ctx.errYawAfter;

        if (absIdeal >= 3.0 && ctx.absDeltaYaw >= 0.8) {
            double gain = ctx.deltaYaw / idealDeltaYaw;
            boolean overshot = (idealDeltaYaw * afterError) < -0.25;
            if (absIdeal >= 18.0 && gain >= 0.62 && gain <= 1.04 && !overshot && Math.abs(afterError) <= 8.5) {
                pendingBrakeCheck = true;
                brakePrevStep = ctx.absDeltaYaw;
            }

            if (prevIdealAbsYaw >= 64.0 && prevIdealAbsYaw <= 135.0
                    && absIdeal >= 20.0 && absIdeal <= 62.5
                    && prevGain >= 0.65 && (prevGain - gain) >= 0.24) {
                if (lastCliffTime > 0L && ctx.now - lastCliffTime <= 15000L) {
                    cliffCount++;
                } else {
                    cliffCount = 1;
                }
                lastCliffTime = ctx.now;
                if (cliffCount >= 2) {
                    flag(prevGain - gain, 0.24);
                    cliffCount = 0;
                }
            }
            prevIdealAbsYaw = absIdeal;
            prevGain = gain;

            boolean inBand = gain >= 0.46 && gain <= 1.03;
            if (decayCount == DECAY_WINDOW) {
                if (inBandRing[decayIndex]) {
                    inBandCount--;
                }
                if (overshootRing[decayIndex]) {
                    overshootCount--;
                }
            } else {
                decayCount++;
            }
            inBandRing[decayIndex] = inBand;
            overshootRing[decayIndex] = overshot;
            if (inBand) {
                inBandCount++;
            }
            if (overshot) {
                overshootCount++;
            }
            decayIndex = (decayIndex + 1) % DECAY_WINDOW;

            if (decayCount == DECAY_WINDOW) {
                double bandRatio = (double) inBandCount / DECAY_WINDOW;
                boolean decaySuspicious = bandRatio >= 0.83 && overshootCount == 0;
                report(decaySuspicious, bandRatio, 0.83);
                if (decaySuspicious) {
                    decayCount = 0;
                    inBandCount = 0;
                    overshootCount = 0;
                }
            }
        }
    }
}
