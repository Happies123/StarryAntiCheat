package dev.starry.ac.checks.packet.badpackets;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.core.Point;
@CheckInfo(name = "BadPackets (A)", desc = "非法或越界移动坐标检测", category = Category.PACKET, subCategory = SubCategory.BADPACKETS)
public final class BadPacketsA {
    public static boolean invalid(Point position, PlayerData data) {
        if (position == null) {
            return false;
        }
        boolean isInvalid = !position.valid();
        double ratio = Math.max(Math.max(Math.abs(position.x), Math.abs(position.z)) / 3.2E7, Math.abs(position.y) / 2.0E7);
        data.report(Check.BadPacketsA, isInvalid, ratio, 1.0);
        return isInvalid;
    }
}
