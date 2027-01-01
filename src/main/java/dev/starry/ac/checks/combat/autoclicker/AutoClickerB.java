package dev.starry.ac.checks.combat.autoclicker;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Cadence;
@CheckInfo(name = "AutoClicker (B)", desc = "挥手间隔均匀度统计检测", category = Category.COMBAT, subCategory = SubCategory.AUTOCLICKER)
public final class AutoClickerB extends PacketCheck {
    public AutoClickerB(PlayerData data) {
        super(data, Check.AutoClickerB);
    }

    private final Cadence clickCadence = new Cadence(32, 32, 130);
    public void reset() {
        clickCadence.reset();
    }
    public void check(long now) {
        clickCadence.add(now, 1.25, Check.AutoClickerB, data);
    }
}
