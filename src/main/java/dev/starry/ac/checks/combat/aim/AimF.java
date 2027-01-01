package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (F)", desc = "OpenMyau 0.0096f 绝对角量化模锁检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimF extends RotationCheck {
    public AimF(PlayerData data) {
        super(data, Check.AimF);
    }

    private static final double OPENMYAU_STEP = (double) 0.0096f;
    private static final double MOD_TOLERANCE = 2.5e-4;
    private static final int WINDOW = 12;

    private final boolean[] quantizedHits = new boolean[WINDOW];
    private int index;
    private int count;
    private int quantizedCount;
    private int nonCombatSamples;
    private int nonCombatQuantized;
    private int zeroPitchStreak;

    public void reset() {
        index = 0;
        count = 0;
        quantizedCount = 0;
        nonCombatSamples = 0;
        nonCombatQuantized = 0;
        zeroPitchStreak = 0;
    }

    private static double absRemainder(double angle, double step) {
        double rem = Math.abs(angle % step);
        return Math.min(rem, step - rem);
    }

    private static boolean isOpenMyauQuantized(float yaw, float pitch) {
        double yawRem = absRemainder(yaw, OPENMYAU_STEP);
        double pitchRem = absRemainder(pitch, OPENMYAU_STEP);
        return yawRem <= MOD_TOLERANCE && (pitch == 0.0f || pitchRem <= MOD_TOLERANCE);
    }

    public void observeNonCombat(float yaw, float pitch, double absDeltaYaw, double absDeltaPitch) {
        if (absDeltaYaw < 0.5 || absDeltaPitch < 0.1 || Math.abs(pitch) > 89.0f) {
            return;
        }
        nonCombatSamples++;
        if (isOpenMyauQuantized(yaw, pitch)) {
            nonCombatQuantized++;
        }
        if (nonCombatSamples > 80) {
            nonCombatSamples /= 2;
            nonCombatQuantized /= 2;
        }
    }

    public void checkCombat(float yaw, float pitch, double absDeltaYaw, double absDeltaPitch) {
        if (Math.abs(pitch) >= 89.5f) {
            return;
        }

        if (absDeltaYaw > 1.8 && pitch == 0.0f && absDeltaPitch == 0.0) {
            zeroPitchStreak++;
            if (zeroPitchStreak >= 14) {
                flag(zeroPitchStreak, 14.0);
                zeroPitchStreak = 8;
            }
        } else if (absDeltaPitch > 0.15) {
            zeroPitchStreak = 0;
        }

        if (absDeltaYaw < 0.8) {
            return;
        }

        boolean legitZeroSens = nonCombatSamples >= 12 && ((double) nonCombatQuantized / nonCombatSamples) > 0.70;
        if (legitZeroSens) {
            return;
        }

        boolean hit = isOpenMyauQuantized(yaw, pitch);
        if (count == WINDOW && quantizedHits[index]) {
            quantizedCount--;
        }
        quantizedHits[index] = hit;
        if (hit) {
            quantizedCount++;
        }
        index = (index + 1) % WINDOW;
        if (count < WINDOW) {
            count++;
        }

        if (count == WINDOW) {
            double ratio = (double) quantizedCount / WINDOW;
            boolean suspicious = ratio >= 0.75;
            report(suspicious, ratio, 0.75);
            if (suspicious) {
                count = 0;
                quantizedCount = 0;
            }
        }
    }
}
