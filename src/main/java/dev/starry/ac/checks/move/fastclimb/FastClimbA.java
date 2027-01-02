package dev.starry.ac.checks.move.fastclimb;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "FastClimb (A)", desc = "梯子/藤蔓高速攀爬检测", category = Category.MOVEMENT, subCategory = SubCategory.FASTCLIMB)
public final class FastClimbA extends PositionCheck {
    public FastClimbA(PlayerData data) {
        super(data, Check.FastClimbA);
    }

    @Override
    public void handle(final MoveSample sample) {
        boolean climbing = !sample.timeGap && sample.to.climb && sample.from.climb;
        if (climbing && sample.deltaY > 0.39) {
            flag(sample, sample.deltaY, 0.39);
        } else {
            pass(sample, sample.deltaY, 0.39);
        }
    }
}
