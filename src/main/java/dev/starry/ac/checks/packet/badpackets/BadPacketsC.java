package dev.starry.ac.checks.packet.badpackets;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "BadPackets (C)", desc = "非法快捷栏编号检测", category = Category.PACKET, subCategory = SubCategory.BADPACKETS)
public final class BadPacketsC {
    public static void check(int hotbarSlot, PlayerData data) {
        data.report(Check.BadPacketsC, hotbarSlot < 0 || hotbarSlot > 8, hotbarSlot, 8.0);
    }
}
