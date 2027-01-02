package dev.starry.ac.checks.move.fly;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Fly (B)", desc = "空中无支撑悬停与匀速滑翔检测", category = Category.MOVEMENT, subCategory = SubCategory.FLY)
public final class FlyB extends PositionCheck {
    private int hoverTicks;
    private int constantTicks;
    private int nonFallTicks;
    private long hoverStartTime;

    public FlyB(PlayerData data) {
        super(data, Check.FlyB);
    }

    @Override
    public void reset() {
        super.reset();
        hoverTicks = 0;
        constantTicks = 0;
        nonFallTicks = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        boolean inAir = !sample.to.serverGround && !sample.to.ceiling && !sample.from.ceiling
                && !sample.to.inside && !sample.from.inside;

        if (inAir && Math.abs(sample.deltaY) <= 0.024) {
            if (hoverTicks++ == 0) {
                hoverStartTime = sample.to.timestamp;
            }
        } else {
            hoverTicks = 0;
        }

        if (inAir && !sample.timeGap && sample.airTicks >= 4
                && Math.abs(sample.deltaY - sample.lastDeltaY) < 0.012 && sample.deltaY > -2.5) {
            constantTicks++;
        } else {
            constantTicks = 0;
        }

        if (inAir && sample.airTicks >= 12 && sample.deltaY >= -0.06) {
            nonFallTicks++;
        } else {
            nonFallTicks = 0;
        }

        int effectiveHover = hoverTicks == 0 ? 0 : Math.max(hoverTicks, (int) ((sample.to.timestamp - hoverStartTime) / 50L));
        if (effectiveHover > 10) {
            flag(sample, effectiveHover, 10.0);
        } else if (constantTicks > 6) {
            flag(sample, constantTicks, 6.0);
        } else if (nonFallTicks > 6) {
            flag(sample, nonFallTicks, 6.0);
        } else {
            pass(sample, Math.max(effectiveHover, Math.max(constantTicks, nonFallTicks)), 10.0);
        }
    }
}
