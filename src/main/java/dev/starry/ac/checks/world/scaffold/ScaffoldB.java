package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.block.BlockFace;

@CheckInfo(name = "Scaffold (B)", desc = "朝前疾跑不潜行连续搭路检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldB extends PacketCheck {
    private int fastBridgeStreak;
    private long lastBridgeTimestamp;

    public ScaffoldB(PlayerData data) {
        super(data, Check.ScaffoldB);
    }

    @Override
    public void reset() {
        super.reset();
        this.fastBridgeStreak = 0;
        this.lastBridgeTimestamp = 0L;
    }

    public boolean check(BlockFace clickedFace, boolean placedUnderFeet, double deltaXZ,
                         double moveLookAngleDeg, boolean isSneaking, double speedScale, long now) {
        boolean isHorizontalSideBridge = placedUnderFeet && clickedFace != null
                && clickedFace != BlockFace.UP && clickedFace != BlockFace.DOWN;
        if (!isHorizontalSideBridge || (lastBridgeTimestamp > 0L && now - lastBridgeTimestamp > 850L)) {
            fastBridgeStreak = 0;
            decreaseBuffer(0.5);
            lastBridgeTimestamp = isHorizontalSideBridge ? now : 0L;
            return false;
        }
        lastBridgeTimestamp = now;
        double maxUnsneakBridgeSpeed = 0.23 * Math.max(1.0, speedScale);
        boolean movingForward = Double.isFinite(moveLookAngleDeg) && moveLookAngleDeg < 65.0;
        if (!isSneaking && movingForward && deltaXZ > maxUnsneakBridgeSpeed) {
            fastBridgeStreak++;
            if (fastBridgeStreak >= 5 && increaseBuffer(1.0) >= 3.0) {
                return flag(deltaXZ, maxUnsneakBridgeSpeed);
            }
        } else {
            fastBridgeStreak = Math.max(0, fastBridgeStreak - 1);
            decreaseBuffer(0.35);
            pass(deltaXZ, maxUnsneakBridgeSpeed);
        }
        return false;
    }
}
