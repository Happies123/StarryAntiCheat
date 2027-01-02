package dev.starry.ac.checks.player.inventory;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.core.Cadence;
@CheckInfo(name = "Inventory (B)", desc = "容器转移间隔均匀度检测", category = Category.PLAYER, subCategory = SubCategory.INVENTORY)
public final class InventoryB extends PacketCheck {
    public InventoryB(PlayerData data) {
        super(data, Check.InventoryB);
    }

    private final Cadence transferCadence = new Cadence(10, 35, 170);
    public void reset() {
        transferCadence.reset();
    }
    public boolean check(boolean isShiftClick, long now) {
        if (isShiftClick) {
            return transferCadence.add(now, 1.6, Check.InventoryB, data);
        }
        reset();
        return false;
    }
}
