package dev.starry.ac.checks.packet.timer;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
@CheckInfo(name = "Timer (A)", desc = "移动包累计时间超前检测", category = Category.PACKET, subCategory = SubCategory.TIMER)
public final class TimerA extends PacketCheck {
    public TimerA(PlayerData data) {
        super(data, Check.TimerA);
    }

    private long balanceMs;
    public void reset() {
        balanceMs = 0L;
    }
    public void check(long elapsedMs, int pingMs, int leadBudgetMs) {
        balanceMs = Math.max(-500L, balanceMs + 50L - elapsedMs);
        int maxLead = leadBudgetMs + Math.max(0, pingMs);
        if (balanceMs > maxLead) {
            flag(balanceMs, maxLead);
            balanceMs -= 50L;
        }
        else if (balanceMs < maxLead / 2) {
            pass(balanceMs, maxLead);
        }
    }
}
