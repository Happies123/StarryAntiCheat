package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (C)", desc = "战斗匀速线性平滑自瞄检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimC extends RotationCheck {
    public AimC(PlayerData data) {
        super(data, Check.AimC);
    }

    public void check(double deltaYaw, double lastDeltaYaw, double absDeltaPitch) {
        double absYaw = Math.abs(deltaYaw);
        double absLastYaw = Math.abs(lastDeltaYaw);
        if (absYaw < 1.25 || absLastYaw < 1.25 || absYaw > 25.0) {
            decreaseBuffer(0.2);
            return;
        }

        boolean sameDirection = (deltaYaw > 0.0 && lastDeltaYaw > 0.0) || (deltaYaw < 0.0 && lastDeltaYaw < 0.0);
        double accelYaw = Math.abs(absYaw - absLastYaw);

        boolean constantLinear = sameDirection && accelYaw < 0.025 && (absDeltaPitch > 0.05 || absYaw > 2.5);
        boolean exactRepeat = sameDirection && Math.abs(deltaYaw - lastDeltaYaw) < 1e-4 && absYaw > 1.5;

        if (constantLinear || exactRepeat) {
            if (increaseBuffer(1.0) >= 5.0) {
                flag(accelYaw, 0.025);
                buffer = 3.0;
            }
        } else if (accelYaw > 0.18) {
            decreaseBuffer(0.45);
            pass(accelYaw, 0.025);
        } else {
            decreaseBuffer(0.15);
        }
    }
}
