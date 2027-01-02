package dev.starry.ac.checks.move.speed;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Speed (A)", desc = "单步水平移动速度上限检测", category = Category.MOVEMENT, subCategory = SubCategory.SPEED)
public final class SpeedA extends PositionCheck {
    public SpeedA(PlayerData data) {
        super(data, Check.SpeedA);
    }

    @Override
    public void handle(final MoveSample sample) {
        double baseLimit = sample.flatGround ? 0.37 : (sample.jumped ? 0.65 : 0.48);
        double ceilingBonus = (sample.to.ceiling || sample.from.ceiling) ? 0.08 : 0.0;
        double maxSpeed = (baseLimit + ceilingBonus) * sample.speedScale + (sample.timeGap ? 0.12 : 0.0);
        if (sample.deltaXZ > maxSpeed) {
            flag(sample, sample.deltaXZ, maxSpeed);
        } else {
            pass(sample, sample.deltaXZ, maxSpeed);
        }
    }
}
