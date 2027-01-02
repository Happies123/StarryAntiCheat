package dev.starry.ac.checks.combat.killaura;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
@CheckInfo(name = "KillAura (A)", desc = "多目标瞬切攻击检测", category = Category.COMBAT, subCategory = SubCategory.KILLAURA)
public final class KillAuraA extends PacketCheck {
    public KillAuraA(PlayerData data) {
        super(data, Check.KillAuraA);
    }

    private final int[] attackedEntityIds = new int[8];
    private int targetCount;
    private long windowStartTime;
    public void reset() {
        windowStartTime = 0L;
        targetCount = 0;
    }
    public void check(long now, int entityId) {
        if (now - windowStartTime > 100L || targetCount == 0) {
            if (targetCount > 0 && targetCount < 3) {
                pass(targetCount, 2.0);
            }
            windowStartTime = now;
            targetCount = 0;
        }
        for (int i = 0;
        i < targetCount;
        i++) {
            if (attackedEntityIds[i] == entityId) {
                return;
            }
        }
        if (targetCount < attackedEntityIds.length) {
            attackedEntityIds[targetCount++] = entityId;
        }
        if (targetCount >= 3) {
            flag(targetCount, 2.0);
        }
    }
}
