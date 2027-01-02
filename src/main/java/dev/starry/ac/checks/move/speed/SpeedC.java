package dev.starry.ac.checks.move.speed;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Speed (C)", desc = "基于上帧摩擦力与加速度的水平位移预测", category = Category.MOVEMENT, subCategory = SubCategory.SPEED)
public final class SpeedC extends PositionCheck {
    public SpeedC(PlayerData data) {
        super(data, Check.SpeedC);
    }

    @Override
    public void handle(final MoveSample sample) {
        double friction = (sample.from.serverGround && sample.lastLastGround) ? 0.546 : AIR_FRICTION;
        double acceleration = (sample.from.serverGround ? 0.133 : 0.027) * sample.speedScale;
        double roundingMargin = sample.to.legacyClient ? 0.061 : 0.038;
        double ceilingBonus = (sample.to.ceiling || sample.from.ceiling) ? 0.06 : 0.0;
        double predicted = sample.lastDeltaXZ * friction + acceleration + (sample.jumped ? 0.21 : 0.0) + roundingMargin + ceilingBonus;
        double maxSpeed = Math.max(predicted, 0.32 * sample.speedScale);
        boolean violation = !sample.timeGap && sample.lastDeltaXZ > 0.02 && sample.deltaXZ > maxSpeed;
        if (violation) {
            flag(sample, sample.deltaXZ, maxSpeed);
        } else {
            pass(sample, sample.deltaXZ, maxSpeed);
        }
    }
}
