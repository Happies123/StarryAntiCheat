package dev.starry.ac.checks.move.fly;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Fly (C)", desc = "单次腾空最大可达高度检测", category = Category.MOVEMENT, subCategory = SubCategory.FLY)
public final class FlyC extends PositionCheck {
    public FlyC(PlayerData data) {
        super(data, Check.FlyC);
    }

    @Override
    public void handle(final MoveSample sample) {
        double maxRise = calculateMaxJumpHeight(sample.to.jumpVelocity, sample.to.gravity) + 0.34;
        double actualRise = sample.to.position.y - sample.groundBaseY;
        if (!sample.to.serverGround && actualRise > maxRise) {
            flag(sample, actualRise, maxRise);
        } else {
            pass(sample, actualRise, maxRise);
        }
    }

    private static double calculateMaxJumpHeight(double initialVelocity, double gravity) {
        double height = 0.0;
        double velocity = initialVelocity;
        for (int tick = 0; tick < 160 && velocity > 0.0; tick++) {
            height += velocity;
            velocity = (velocity - gravity) * VERTICAL_AIR_FRICTION;
        }
        return height;
    }
}
