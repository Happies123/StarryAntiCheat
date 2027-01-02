package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Aim (D)", desc = "战斗俯仰角锁死与微漂移检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimD extends RotationCheck {
    private static final int HORIZ_WINDOW = 20;

    private int yawTurnSamples;
    private int zeroPitchSamples;

    public AimD(PlayerData data) {
        super(data, Check.AimD);
    }

    @Override
    public void reset() {
        super.reset();
        yawTurnSamples = 0;
        zeroPitchSamples = 0;
    }

    public void check(float pitch, double absDeltaYaw, double absDeltaPitch) {
        if (Math.abs(pitch) >= 88.0f) {
            return;
        }

        if (absDeltaYaw > 1.5 && absDeltaPitch > 0.0 && absDeltaPitch < 0.004) {
            if (increaseBuffer(1.0) >= 4.0) {
                flag(absDeltaPitch, 0.004);
                buffer = 2.0;
            }
        } else if (absDeltaPitch >= 0.05) {
            decreaseBuffer(0.4);
        }

        if (absDeltaYaw > 2.2) {
            yawTurnSamples++;
            if (absDeltaPitch == 0.0) {
                zeroPitchSamples++;
            }
            if (yawTurnSamples >= HORIZ_WINDOW) {
                double zeroRatio = (double) zeroPitchSamples / yawTurnSamples;
                report(zeroRatio >= 0.85, zeroRatio, 0.85);
                yawTurnSamples = 0;
                zeroPitchSamples = 0;
            }
        }
    }
}
