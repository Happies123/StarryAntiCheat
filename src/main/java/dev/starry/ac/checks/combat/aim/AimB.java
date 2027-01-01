package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (B)", desc = "战斗转头 GCD 灵敏度量化检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimB extends RotationCheck {
    public AimB(PlayerData data) {
        super(data, Check.AimB);
    }

    private static final double EXPANDER = 16777216.0;
    private static final int WINDOW = 20;

    private int sampleCount;
    private int invalidGcdCount;

    public void reset() {
        sampleCount = 0;
        invalidGcdCount = 0;
    }

    public void check(float pitch, double absDeltaYaw, double absDeltaPitch, double absLastDeltaPitch) {
        if (Math.abs(pitch) >= 88.0f) {
            return;
        }
        if (absDeltaYaw < 0.5 || absDeltaPitch < 0.12 || absDeltaPitch > 20.0
                || absLastDeltaPitch < 0.12 || absLastDeltaPitch > 20.0) {
            return;
        }

        long currentScaled = (long) (absDeltaPitch * EXPANDER);
        long previousScaled = (long) (absLastDeltaPitch * EXPANDER);
        double gcd = gcd(currentScaled, previousScaled) / EXPANDER;

        sampleCount++;

        if (gcd < 0.0045) {
            invalidGcdCount++;
        }

        if (sampleCount >= WINDOW) {
            double ratio = (double) invalidGcdCount / sampleCount;
            report(ratio >= 0.75, ratio, 0.75);
            sampleCount = 0;
            invalidGcdCount = 0;
        }
    }

    private static long gcd(long a, long b) {
        while (b > 16384L) {
            long tmp = a % b;
            a = b;
            b = tmp;
        }
        return a;
    }
}
