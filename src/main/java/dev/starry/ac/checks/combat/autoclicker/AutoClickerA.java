package dev.starry.ac.checks.combat.autoclicker;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Rate;
@CheckInfo(name = "AutoClicker (A)", desc = "战斗高频 CPS 上限检测", category = Category.COMBAT, subCategory = SubCategory.AUTOCLICKER)
public final class AutoClickerA extends PacketCheck {
    public AutoClickerA(PlayerData data) {
        super(data, Check.AutoClickerA);
    }

    private final Rate swingRate = new Rate();
    public void reset() {
        swingRate.reset();
    }
    public void check(long now, int maxCps) {
        int currentCps = swingRate.add(now);
        report(currentCps > maxCps, currentCps, maxCps);
    }
}
