package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import org.bukkit.block.BlockFace;

@CheckInfo(name = "Scaffold (D)", desc = "垂直高速搭高 Tower 检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldD extends PacketCheck {
    private int lastBlockX;
    private int lastBlockY;
    private int lastBlockZ;
    private int towerStreak;
    private long towerStartTime;
    private long lastTowerTime;

    public ScaffoldD(PlayerData data) {
        super(data, Check.ScaffoldD);
    }

    @Override
    public void reset() {
        super.reset();
        this.towerStreak = 0;
        this.towerStartTime = 0L;
        this.lastTowerTime = 0L;
    }

    public boolean check(int placedX, int placedY, int placedZ, BlockFace clickedFace, double jumpVelocity, long now) {
        if (clickedFace == BlockFace.DOWN || jumpVelocity > 0.43) {
            reset();
            return false;
        }
        boolean sameOrAdjacentColumn = Math.abs(placedX - lastBlockX) <= 1 && Math.abs(placedZ - lastBlockZ) <= 1;
        boolean isContinuingTower = towerStreak > 0 && sameOrAdjacentColumn && placedY == lastBlockY + 1 && now - lastTowerTime <= 700L;
        lastBlockX = placedX;
        lastBlockY = placedY;
        lastBlockZ = placedZ;
        lastTowerTime = now;
        if (!isContinuingTower) {
            towerStreak = 1;
            towerStartTime = now;
            return false;
        }
        towerStreak++;
        if (towerStreak >= 4) {
            double avgIntervalMs = (double) (now - towerStartTime) / (towerStreak - 1);
            double minLegitIntervalMs = clickedFace == BlockFace.UP ? 355.0 : 335.0;
            if (avgIntervalMs < minLegitIntervalMs) {
                if (increaseBuffer(1.0) >= 2.0) {
                    return flag(avgIntervalMs, minLegitIntervalMs);
                }
            } else {
                decreaseBuffer(0.25);
                pass(avgIntervalMs, minLegitIntervalMs);
            }
        }
        return false;
    }
}
