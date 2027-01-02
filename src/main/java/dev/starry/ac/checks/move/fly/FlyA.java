package dev.starry.ac.checks.move.fly;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Fly (A)", desc = "空中重力预测、异常下压阶跃与断流非下落检测", category = Category.MOVEMENT, subCategory = SubCategory.FLY)
public final class FlyA extends PositionCheck {
    private int snapHoldTicks;

    public FlyA(PlayerData data) {
        super(data, Check.FlyA);
    }

    @Override
    public void reset() {
        super.reset();
        snapHoldTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        if (snapHoldTicks > 0) {
            snapHoldTicks--;
        }

        double clamp = sample.to.legacyClient ? 0.005 : 0.003;
        double effectiveLastY = Math.abs(sample.lastDeltaY) < clamp ? 0.0 : sample.lastDeltaY;
        double predictedDeltaY = (effectiveLastY - sample.to.gravity) * VERTICAL_AIR_FRICTION;
        double gravityDiff = sample.deltaY - predictedDeltaY;
        double error = Math.abs(gravityDiff);
        double tolerance = sample.to.legacyClient ? 0.072 : 0.06;
        boolean clearAir = !sample.from.ceiling && !sample.to.ceiling
                && !sample.from.inside && !sample.to.inside && !sample.to.serverGround;

        boolean noBlockObstruction = !sample.from.ceiling && !sample.to.ceiling
                && !sample.from.inside && !sample.to.inside;
        if (noBlockObstruction && !sample.timeGap && !sample.from.serverGround
                && !data.knockback.active() && sample.lastDeltaY >= 0.20 && sample.deltaY <= -0.15) {
            snapHoldTicks = 20;
            flag(sample, error, 0.14);
            return;
        }

        if (clearAir && !sample.timeGap && !sample.from.serverGround && sample.airTicks >= 2
                && !data.knockback.active() && gravityDiff < -0.14 && sample.deltaY < -0.12) {
            snapHoldTicks = 20;
            flag(sample, error, 0.14);
            return;
        }

        if (clearAir && !sample.timeGap && sample.airTicks >= 3) {
            boolean checkGravity = Math.abs(sample.lastDeltaY) > 0.012 || sample.airTicks >= 4;
            if (checkGravity && error > tolerance) {
                flag(sample, error, tolerance);
            } else if (snapHoldTicks == 0) {
                pass(sample, error, tolerance);
            }
            return;
        }

        if (clearAir && sample.timeGap && !sample.from.serverGround && sample.airTicks >= 3 && sample.deltaY > -0.02) {
            flag(sample, sample.deltaY, -0.02);
        }
    }
}
