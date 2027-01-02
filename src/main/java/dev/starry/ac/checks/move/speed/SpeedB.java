package dev.starry.ac.checks.move.speed;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Speed (B)", desc = "20 Tick 累计移动路程预算检测", category = Category.MOVEMENT, subCategory = SubCategory.SPEED)
public final class SpeedB extends PositionCheck {
    private double totalDistance;
    private double allowedBudget;
    private int sampleCount;

    public SpeedB(PlayerData data) {
        super(data, Check.SpeedB);
    }

    @Override
    public void reset() {
        super.reset();
        sampleCount = 0;
        totalDistance = 0.0;
        allowedBudget = 0.0;
    }

    @Override
    public void handle(final MoveSample sample) {
        totalDistance += sample.deltaXZ;
        double tickAllowance = sample.flatGround ? 0.317 : (sample.jumped ? 0.52 : 0.389);
        allowedBudget += tickAllowance * sample.speedScale;
        if (++sampleCount < 20) {
            return;
        }
        if (totalDistance > allowedBudget) {
            flag(sample, totalDistance, allowedBudget);
        } else {
            pass(sample, totalDistance, allowedBudget);
        }
        reset();
    }
}
