package dev.starry.ac.checks.move.fly;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Fly (B)", desc = "空中无支撑悬停与极慢升降检测", category = Category.MOVEMENT, subCategory = SubCategory.FLY)
public final class FlyB extends PositionCheck {
    private int hoverTicks;
    private long hoverStartTime;

    public FlyB(PlayerData data) {
        super(data, Check.FlyB);
    }

    @Override
    public void reset() {
        super.reset();
        hoverTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        if (!sample.to.serverGround && Math.abs(sample.deltaY) <= 0.024) {
            if (hoverTicks++ == 0) {
                hoverStartTime = sample.to.timestamp;
            }
        } else {
            hoverTicks = 0;
        }
        int effectiveTicks = hoverTicks == 0 ? 0 : Math.max(hoverTicks, (int) ((sample.to.timestamp - hoverStartTime) / 50L));
        if (effectiveTicks > 10) {
            flag(sample, effectiveTicks, 10.0);
        } else {
            pass(sample, effectiveTicks, 10.0);
        }
    }
}
