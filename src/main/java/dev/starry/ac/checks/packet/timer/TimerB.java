package dev.starry.ac.checks.packet.timer;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Timer (B)", desc = "持续超出每秒移动包预算检测", category = Category.PACKET, subCategory = SubCategory.TIMER)
public final class TimerB extends PacketCheck {
    public TimerB(PlayerData data) {
        super(data, Check.TimerB);
    }

    private long windowStartTime;
    private int movementPackets;

    public void start(long now) {
        movementPackets = 0;
        windowStartTime = now;
    }

    public void check(long now, boolean burstRecovery) {
        if (burstRecovery) {
            start(now);
            return;
        }
        movementPackets++;
        long elapsedMs = now - windowStartTime;
        if (elapsedMs < 2000L) {
            return;
        }
        double packetsPerSecond = 1000.0 * movementPackets / elapsedMs;
        report(packetsPerSecond > 23.0, packetsPerSecond, 23.0);
        start(now);
    }
}
