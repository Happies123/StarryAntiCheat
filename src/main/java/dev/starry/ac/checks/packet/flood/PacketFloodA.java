package dev.starry.ac.checks.packet.flood;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "PacketFlood (A)", desc = "单 Tick 队列发包洪泛检测", category = Category.PACKET, subCategory = SubCategory.FLOOD)
public final class PacketFloodA {
    public static boolean overflow(int droppedPackets, int inboxCapacity, PlayerData data) {
        if (droppedPackets <= 0) {
            return false;
        }
        data.flag(Check.PacketFloodA, (double) inboxCapacity + droppedPackets, inboxCapacity);
        return true;
    }
}
