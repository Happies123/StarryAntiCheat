package dev.starry.ac.checks.world.nuker;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Rate;
@CheckInfo(name = "Nuker (A)", desc = "连续高速破坏方块检测", category = Category.WORLD, subCategory = SubCategory.NUKER)
public final class NukerA extends PacketCheck {
    public NukerA(PlayerData data) {
        super(data, Check.NukerA);
    }

    private final Rate breakRate = new Rate();
    public void reset() {
        breakRate.reset();
    }
    public boolean check(long now, int maxBreaksPerSecond) {
        int currentRate = breakRate.add(now);
        return report(currentRate > maxBreaksPerSecond, currentRate, maxBreaksPerSecond);
    }
}
