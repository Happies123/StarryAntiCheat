package dev.starry.ac.checks.move.step;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Step (A)", desc = "异常单步上台阶高度检测", category = Category.MOVEMENT, subCategory = SubCategory.STEP)
public final class StepA extends PositionCheck {
    public StepA(PlayerData data) {
        super(data, Check.StepA);
    }

    @Override
    public void handle(final MoveSample sample) {
        double maxStep = Math.max(sample.to.stepHeight, sample.to.jumpVelocity) + 0.13;
        if (!sample.timeGap && sample.from.serverGround && sample.deltaY > maxStep) {
            flag(sample, sample.deltaY, maxStep);
        } else {
            pass(sample, sample.deltaY, maxStep);
        }
    }
}
