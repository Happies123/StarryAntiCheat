package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Scaffold (E)", desc = "OpenMyau 搭路 0.0096f 模锁指纹检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldE extends PacketCheck {
    private static final double OPENMYAU_STEP = (double) 0.0096f;
    private static final double MOD_TOLERANCE = 2.5e-4;

    private int quantizedStreak;
    private float lastYaw = Float.NaN;
    private float lastPitch = Float.NaN;
    private long lastPlaceTime;

    public ScaffoldE(PlayerData data) {
        super(data, Check.ScaffoldE);
    }

    @Override
    public void reset() {
        super.reset();
        quantizedStreak = 0;
        lastYaw = Float.NaN;
        lastPitch = Float.NaN;
        lastPlaceTime = 0L;
    }

    private static double absRemainder(double angle, double step) {
        double rem = Math.abs(angle % step);
        return Math.min(rem, step - rem);
    }

    public boolean check(float yaw, float pitch, long now) {
        if (lastPlaceTime > 0L && now - lastPlaceTime > 2500L) {
            quantizedStreak = 0;
            decreaseBuffer(0.5);
        }
        lastPlaceTime = now;

        boolean yawQuantized = absRemainder(yaw, OPENMYAU_STEP) <= MOD_TOLERANCE;
        boolean pitchQuantized = absRemainder(pitch, OPENMYAU_STEP) <= MOD_TOLERANCE;
        boolean rotated = Float.isNaN(lastYaw)
                || Math.abs(Math.IEEEremainder(yaw - lastYaw, 360.0)) > 0.05
                || Math.abs(pitch - lastPitch) > 0.05;

        lastYaw = yaw;
        lastPitch = pitch;

        if (yawQuantized && pitchQuantized && Math.abs(pitch) < 89.5f) {

            quantizedStreak += rotated ? 2 : 1;
            if (quantizedStreak >= 6) {
                quantizedStreak = 3;
                return flag(absRemainder(yaw, OPENMYAU_STEP), MOD_TOLERANCE);
            }
        } else {
            quantizedStreak = Math.max(0, quantizedStreak - 2);
            decreaseBuffer(0.25);
            pass(absRemainder(yaw, OPENMYAU_STEP), MOD_TOLERANCE);
        }
        return false;
    }
}
