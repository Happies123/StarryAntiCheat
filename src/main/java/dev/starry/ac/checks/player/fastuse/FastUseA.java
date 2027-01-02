package dev.starry.ac.checks.player.fastuse;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "FastUse (A)", desc = "食用/饮用耗时异常检测", category = Category.PLAYER, subCategory = SubCategory.FASTUSE)
public final class FastUseA {
    public static boolean check(String itemName, long elapsedMs, int pingMs, PlayerData data) {
        double minDuration = ("DRIED_KELP".equals(itemName) ? 430.0 : 1050.0) - pingMs;
        return data.report(Check.FastUseA, elapsedMs < minDuration, elapsedMs, minDuration);
    }
}
