package dev.starry.ac.checks.move.velocity;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Velocity (B)", desc = "垂直击退比例与 99% 精度检测", category = Category.MOVEMENT, subCategory = SubCategory.VELOCITY)
public final class VelocityB {
    private static final double MIN_RATIO = 0.994;
    private static final double QUANT_MARGIN = 0.0025;

    public static double minExpected(double appliedVertical) {
        return Math.min(appliedVertical * MIN_RATIO, appliedVertical - QUANT_MARGIN);
    }

    public static boolean check(double appliedVertical, double maxVerticalStep, PlayerData data) {
        if (appliedVertical < 0.20) {
            return false;
        }
        double expected = minExpected(appliedVertical);
        return data.report(Check.VelocityB, maxVerticalStep < expected, maxVerticalStep, expected);
    }
}
