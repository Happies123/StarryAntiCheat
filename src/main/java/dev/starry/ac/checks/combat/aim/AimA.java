package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
@CheckInfo(name = "Aim (A)", desc = "攻击大幅甩头并快速回正检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimA extends RotationCheck {
    public AimA(PlayerData data) {
        super(data, Check.AimA);
    }

    private float lastYaw;
    private float lastPitch;
    private float preSnapYaw;
    private float preSnapPitch;
    private boolean initialized;
    private boolean snapped;
    private boolean attackedDuringSnap;
    private long snapTimestamp;
    public void reset() {
        initialized = false;
        snapped = false;
        attackedDuringSnap = false;
    }
    public void attack(long now) {
        if (snapped && now - snapTimestamp <= 100L) {
            attackedDuringSnap = true;
        }
    }
    public void rotate(float yaw, float pitch, long now) {
        if (snapped && (now - snapTimestamp > 180L || attackedDuringSnap)) {
            double returnError = AimContext.fastHypot(wrapAngle(preSnapYaw - yaw), preSnapPitch - pitch);
            if (attackedDuringSnap) {
                report(now - snapTimestamp <= 180L && returnError < 1.2, returnError, 1.2);
            }
            snapped = false;
            attackedDuringSnap = false;
        }
        if (initialized && Math.abs(wrapAngle(yaw - lastYaw)) > 65.0) {
            preSnapYaw = lastYaw;
            preSnapPitch = lastPitch;
            snapTimestamp = now;
            snapped = true;
        }
        initialized = true;
        lastYaw = yaw;
        lastPitch = pitch;
    }
    private static double wrapAngle(double difference) {
        return AimContext.wrap180(difference);
    }
}
