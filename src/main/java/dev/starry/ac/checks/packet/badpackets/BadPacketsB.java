package dev.starry.ac.checks.packet.badpackets;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "BadPackets (B)", desc = "俯仰角越界或非法旋转检测", category = Category.PACKET, subCategory = SubCategory.BADPACKETS)
public final class BadPacketsB {
    public static boolean invalid(float yaw, float pitch, PlayerData data) {
        boolean isInvalid = !Float.isFinite(yaw) || !Float.isFinite(pitch) || Math.abs(pitch) > 90.001F;
        data.report(Check.BadPacketsB, isInvalid, pitch, 90.0);
        return isInvalid;
    }
}
