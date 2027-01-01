package dev.starry.ac.checks.world.fastplace;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Rate;
@CheckInfo(name = "FastPlace (A)", desc = "短时间高频放块检测", category = Category.WORLD, subCategory = SubCategory.FASTPLACE)
public final class FastPlaceA extends PacketCheck {
    public FastPlaceA(PlayerData data) {
        super(data, Check.FastPlaceA);
    }

    private final Rate placeRate = new Rate();
    public void reset() {
        placeRate.reset();
    }
    public boolean check(long now, int maxPlacesPerSecond) {
        int currentRate = placeRate.add(now);
        return report(currentRate > maxPlacesPerSecond, currentRate, maxPlacesPerSecond);
    }
}
