package dev.starry.ac.checks.combat.noswing;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
@CheckInfo(name = "NoSwing (A)", desc = "无挥手包攻击检测", category = Category.COMBAT, subCategory = SubCategory.NOSWING)
public final class NoSwingA extends PacketCheck {
    public NoSwingA(PlayerData data) {
        super(data, Check.NoSwingA);
    }

    private long lastSwingTime = -1L;
    private long pendingAttackTime = -1L;
    public void reset() {
        lastSwingTime = -1L;
        pendingAttackTime = -1L;
    }
    public void attack(long now) {
        if (lastSwingTime >= 0L && now - lastSwingTime <= 100L) {
            pass(now - lastSwingTime, 100.0);
        }
        else if (pendingAttackTime < 0L) {
            pendingAttackTime = now;
        }
    }
    public void swing(long now) {
        lastSwingTime = now;
        if (pendingAttackTime >= 0L) {
            pass(now - pendingAttackTime, 110.0);
        }
        pendingAttackTime = -1L;
    }
    public void update(long now) {
        if (pendingAttackTime < 0L || now - pendingAttackTime < 110L) {
            return;
        }
        flag(now - pendingAttackTime, 110.0);
        pendingAttackTime = -1L;
    }
}
