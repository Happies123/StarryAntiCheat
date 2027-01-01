package dev.starry.ac.checks.player.fastbow;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "FastBow (A)", desc = "拉弓蓄力时间异常检测", category = Category.PLAYER, subCategory = SubCategory.FASTBOW)
public final class FastBowA {
    public static boolean check(float drawForce, long elapsedMs, int pingMs, PlayerData data) {
        double minDuration = (Math.sqrt(1.0 + 3.0 * Math.max(0.0, drawForce)) - 1.0) * 1000.0 - 180.0 - pingMs;
        return data.report(Check.FastBowA, elapsedMs < minDuration, elapsedMs, minDuration);
    }
}
