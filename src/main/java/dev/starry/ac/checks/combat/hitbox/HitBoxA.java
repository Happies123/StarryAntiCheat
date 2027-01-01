package dev.starry.ac.checks.combat.hitbox;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.combat.reach.ReachA;

@CheckInfo(name = "HitBox (A)", desc = "射线碰撞箱命中检测", category = Category.COMBAT, subCategory = SubCategory.HITBOX)
public final class HitBoxA {
    public static boolean check(ReachA.Result result, PlayerData data) {
        if (result.excessive() || !Double.isFinite(result.nearest)) {
            return false;
        }
        return data.report(Check.HitBoxA, !result.hitboxIntersects, result.nearest, result.limit);
    }
}
