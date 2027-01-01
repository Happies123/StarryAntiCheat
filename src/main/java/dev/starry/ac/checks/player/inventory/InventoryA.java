package dev.starry.ac.checks.player.inventory;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Rate;
@CheckInfo(name = "Inventory (A)", desc = "容器点击速率上限检测", category = Category.PLAYER, subCategory = SubCategory.INVENTORY)
public final class InventoryA extends PacketCheck {
    public InventoryA(PlayerData data) {
        super(data, Check.InventoryA);
    }

    private final Rate clickRate = new Rate();
    public void reset() {
        clickRate.reset();
    }
    public boolean check(long now, int maxClicksPerSecond) {
        int currentRate = clickRate.add(now);
        return report(currentRate > maxClicksPerSecond, currentRate, maxClicksPerSecond);
    }
}
