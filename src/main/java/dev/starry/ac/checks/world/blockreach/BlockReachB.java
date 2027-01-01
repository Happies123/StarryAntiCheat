package dev.starry.ac.checks.world.blockreach;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
@CheckInfo(name = "BlockReach (B)", desc = "破坏方块距离超限检测", category = Category.WORLD, subCategory = SubCategory.BLOCKREACH)
public final class BlockReachB {
    public static boolean check(Point eyePosition, Box brokenBlock, double maxRange, PlayerData data) {
        double limitWithMovementMargin = maxRange + 0.35;
        double distance = brokenBlock.distance(eyePosition);
        return data.report(Check.BlockReachB, distance > limitWithMovementMargin, distance, limitWithMovementMargin);
    }
}
