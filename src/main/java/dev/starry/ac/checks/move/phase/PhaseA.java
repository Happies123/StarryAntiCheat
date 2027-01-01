package dev.starry.ac.checks.move.phase;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Phase (A)", desc = "实心方块内部穿墙位移检测", category = Category.MOVEMENT, subCategory = SubCategory.PHASE)
public final class PhaseA extends PositionCheck {
    public PhaseA(PlayerData data) {
        super(data, Check.PhaseA);
    }

    @Override
    public void handle(final MoveSample sample) {
        double totalDisplacement = sample.deltaXZ + Math.abs(sample.deltaY);
        boolean insideSolid = sample.from.inside && sample.to.inside && !sample.to.special;
        if (insideSolid && totalDisplacement > 0.035) {
            flag(sample, totalDisplacement, 0.035);
        } else {
            pass(sample, totalDisplacement, 0.035);
        }
    }
}
