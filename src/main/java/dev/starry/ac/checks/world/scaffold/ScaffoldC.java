package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Scaffold (C)", desc = "搭路单帧静默甩头回正检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldC extends PacketCheck {
    private float preSnapYaw;
    private float preSnapPitch;
    private long snapTimestamp = -1L;
    private boolean waitingForReturn;

    public ScaffoldC(PlayerData data) {
        super(data, Check.ScaffoldC);
    }

    @Override
    public void reset() {
        super.reset();
        this.snapTimestamp = -1L;
        this.waitingForReturn = false;
    }

    public void onBridgePlace(float currentYaw, float currentPitch, float lastYaw, float lastPitch, long now) {
        double deltaYaw = Math.abs(Math.IEEEremainder(currentYaw - lastYaw, 360.0));
        double deltaPitch = Math.abs(currentPitch - lastPitch);
        if ((deltaYaw > 80.0 || deltaPitch > 35.0) && currentPitch > 65.0F) {
            this.preSnapYaw = lastYaw;
            this.preSnapPitch = lastPitch;
            this.snapTimestamp = now;
            this.waitingForReturn = true;
        }
    }

    public boolean onRotation(float yaw, float pitch, long now) {
        if (!waitingForReturn) {
            return false;
        }
        long elapsed = now - snapTimestamp;
        if (elapsed > 105L) {
            waitingForReturn = false;
            decreaseBuffer(0.25);
            return false;
        }
        double yawDiff = Math.abs(Math.IEEEremainder(yaw - preSnapYaw, 360.0));
        double pitchDiff = Math.abs(pitch - preSnapPitch);
        double returnError = Math.hypot(yawDiff, pitchDiff);
        if (returnError < 2.2) {
            waitingForReturn = false;
            if (increaseBuffer(1.0) >= 2.0) {
                return flag(returnError, 2.2);
            }
        }
        return false;
    }
}
