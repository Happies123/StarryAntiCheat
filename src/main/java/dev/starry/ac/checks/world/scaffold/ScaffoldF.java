package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;

@CheckInfo(name = "Scaffold (F)", desc = "搭路同帧多放方块 MultiPlace 检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldF extends PacketCheck {
    private int lastX = Integer.MIN_VALUE;
    private int lastY = Integer.MIN_VALUE;
    private int lastZ = Integer.MIN_VALUE;
    private long lastPlaceTime;
    private long burstStartTime;
    private int burstCount;

    public ScaffoldF(PlayerData data) {
        super(data, Check.ScaffoldF);
    }

    @Override
    public void reset() {
        super.reset();
        lastX = Integer.MIN_VALUE;
        lastY = Integer.MIN_VALUE;
        lastZ = Integer.MIN_VALUE;
        lastPlaceTime = 0L;
        burstStartTime = 0L;
        burstCount = 0;
    }

    public boolean check(int x, int y, int z, long now) {
        if (x == lastX && y == lastY && z == lastZ) {
            return false;
        }
        long dt = lastPlaceTime > 0L ? (now - lastPlaceTime) : 1000L;
        lastX = x;
        lastY = y;
        lastZ = z;
        lastPlaceTime = now;

        if (dt <= 35L) {
            if (increaseBuffer(1.0) >= 2.0) {
                return flag(dt, 35.0);
            }
            return false;
        }

        if (burstStartTime == 0L || now - burstStartTime > 130L) {
            burstStartTime = now;
            burstCount = 1;
            decreaseBuffer(0.25);
            pass(dt, 35.0);
            return false;
        }
        burstCount++;
        if (burstCount >= 3) {
            burstStartTime = now;
            burstCount = 1;
            if (increaseBuffer(1.0) >= 2.0) {
                return flag(burstCount, 2.0);
            }
        }
        return false;
    }
}
