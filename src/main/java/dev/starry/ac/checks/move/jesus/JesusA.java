package dev.starry.ac.checks.move.jesus;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Jesus (A)", desc = "水面/岩浆表面异常持续行走与弹跳检测", category = Category.MOVEMENT, subCategory = SubCategory.JESUS)
public final class JesusA extends PositionCheck {
    private int surfaceTicks;

    public JesusA(PlayerData data) {
        super(data, Check.JesusA);
    }

    @Override
    public void reset() {
        super.reset();
        surfaceTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        boolean walkingOnSurface = sample.to.surface && !sample.to.liquid
                && Math.abs(sample.deltaY) < 0.05 && sample.deltaXZ > 0.085;
        surfaceTicks = walkingOnSurface ? surfaceTicks + 1 : 0;
        if (surfaceTicks > 12) {
            flag(sample, surfaceTicks, 12.0);
        } else {
            pass(sample, surfaceTicks, 12.0);
        }
    }
}
