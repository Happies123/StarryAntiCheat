package dev.starry.ac.checks.packet.badpackets;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "BadPackets (D)", desc = "攻击自身实体 ID 检测", category = Category.PACKET, subCategory = SubCategory.BADPACKETS)
public final class BadPacketsD {
    public static void check(int targetEntityId, int selfEntityId, PlayerData data) {
        data.report(Check.BadPacketsD, targetEntityId == selfEntityId, targetEntityId, selfEntityId);
    }
}
