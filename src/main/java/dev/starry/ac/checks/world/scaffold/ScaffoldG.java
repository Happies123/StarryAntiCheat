package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import org.bukkit.block.BlockFace;

@CheckInfo(name = "Scaffold (G)", desc = "空中 KeepY/Telly 与 SafeWalk 搭路检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldG extends PacketCheck {
    private int lastBridgeY = Integer.MIN_VALUE;
    private float lastBridgePitch = Float.NaN;
    private long lastBridgeTime;
    private int keepYAirStreak;
    private int lockedPitchStreak;

    public ScaffoldG(PlayerData data) {
        super(data, Check.ScaffoldG);
    }

    @Override
    public void reset() {
        super.reset();
        lastBridgeY = Integer.MIN_VALUE;
        lastBridgePitch = Float.NaN;
        lastBridgeTime = 0L;
        keepYAirStreak = 0;
        lockedPitchStreak = 0;
    }

    public boolean check(int placedY, BlockFace clickedFace, float pitch, double deltaXZ,
                         boolean isSneaking, boolean onGround, double speedScale, long now) {
        boolean isHorizontalBridge = clickedFace != null && clickedFace != BlockFace.UP && clickedFace != BlockFace.DOWN;
        if (!isHorizontalBridge || (lastBridgeTime > 0L && now - lastBridgeTime > 1200L)) {
            keepYAirStreak = 0;
            lockedPitchStreak = 0;
            lastBridgeY = isHorizontalBridge ? placedY : Integer.MIN_VALUE;
            lastBridgePitch = isHorizontalBridge ? pitch : Float.NaN;
            lastBridgeTime = isHorizontalBridge ? now : 0L;
            decreaseBuffer(0.35);
            return false;
        }

        boolean sameY = placedY == lastBridgeY;
        double pitchDelta = Float.isNaN(lastBridgePitch) ? 99.0 : Math.abs(pitch - lastBridgePitch);
        lastBridgeY = placedY;
        lastBridgePitch = pitch;
        lastBridgeTime = now;

        double scale = Math.max(1.0, speedScale);

        if (sameY && !onGround && !isSneaking && deltaXZ > 0.255 * scale) {
            keepYAirStreak++;
            if (keepYAirStreak >= 3) {
                keepYAirStreak = 1;
                return flag(deltaXZ, 0.255 * scale);
            }
        } else if (onGround) {
            keepYAirStreak = Math.max(0, keepYAirStreak - 1);
        }

        if (sameY && !isSneaking && deltaXZ > 0.175 * scale && pitch > 68.0f && pitchDelta < 0.02) {
            lockedPitchStreak++;
            if (lockedPitchStreak >= 5) {
                lockedPitchStreak = 2;
                return flag(pitchDelta, 0.02);
            }
        } else {
            lockedPitchStreak = Math.max(0, lockedPitchStreak - 1);
            decreaseBuffer(0.2);
            pass(deltaXZ, 0.255 * scale);
        }
        return false;
    }
}
