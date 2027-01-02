package dev.starry.ac.checks.combat.hitbox;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "HitBox (A)", desc = "射线碰撞箱命中检测", category = Category.COMBAT, subCategory = SubCategory.HITBOX)
public final class HitBoxA {
    public static boolean check(boolean suspicious, double angle, double dist, PlayerData data) {
        if (!Double.isFinite(dist)) {
            return false;
        }
        return data.report(Check.HitBoxA, suspicious, dist, Math.max(1.0, angle));
    }
}
