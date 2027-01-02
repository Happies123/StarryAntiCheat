package dev.starry.ac.checks.move.noslow;
import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;
 @CheckInfo(name = "NoSlow (B)", desc = "使用物品期间持续保持疾跑状态检测", category = Category.MOVEMENT, subCategory = SubCategory.NOSLOW)
public final class NoSlowB extends PositionCheck {
    private int sprintingWhileUsingTicks;
    public NoSlowB(PlayerData data) {
        super(data, Check.NoSlowB);
    }
    @Override
    public void reset() {
        super.reset();
        this.sprintingWhileUsingTicks = 0;
    }
    @Override
    public void handle(final MoveSample sample) {
        if (sample.to.usingItem && sample.to.sprinting && !sample.timeGap && sample.deltaXZ > 0.15) {
            sprintingWhileUsingTicks++;
            if (sprintingWhileUsingTicks >= 4) {
                flag(sample, sprintingWhileUsingTicks, 3.0);
            }
        }
        else {
            sprintingWhileUsingTicks = 0;
            pass(sample, 0.0, 3.0);
        }
    }
}
