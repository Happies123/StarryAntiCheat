package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import org.bukkit.block.BlockFace;
 @CheckInfo(name = "Scaffold (A)", desc = "搭路非法底面与视线偏离检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldA {
    public static boolean check(Box supportBlock, Point eyePosition, Point currentLook, Point previousLook, double maxRange, BlockFace clickedFace, boolean belowEyes, PlayerData data) {
        if (belowEyes && clickedFace == BlockFace.DOWN) {
            return data.flag(Check.ScaffoldA, 1.0, 0.0);
        }
        boolean missedRay = !supportBlock.intersects(eyePosition, currentLook, maxRange, 0.22) && (previousLook == null || !supportBlock.intersects(eyePosition, previousLook, maxRange, 0.22));
        return data.report(Check.ScaffoldA, missedRay, missedRay ? 1.0 : 0.0, 0.0);
    }
}
