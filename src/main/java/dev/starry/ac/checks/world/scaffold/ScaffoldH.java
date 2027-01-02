package dev.starry.ac.checks.world.scaffold;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.block.BlockFace;

@CheckInfo(name = "Scaffold (H)", desc = "搭路点击坐标校验与机械潜行脉冲检测", category = Category.WORLD, subCategory = SubCategory.SCAFFOLD)
public final class ScaffoldH extends PacketCheck {
    private static final int EAGLE_WINDOW = 10;
    private final long[] sneakPulses = new long[EAGLE_WINDOW];
    private int pulseCount;
    private int pulseIndex;
    private long sneakStartTime = -1L;
    private boolean placedDuringSneak;
    private long lastBridgePlaceTime;
    private float lastCursorX = Float.NaN;
    private float lastCursorY = Float.NaN;
    private float lastCursorZ = Float.NaN;
    private int lastFaceId = -1;
    private long lastPacketPlaceTime;

    public ScaffoldH(PlayerData data) {
        super(data, Check.ScaffoldH);
    }

    @Override
    public void reset() {
        super.reset();
        pulseCount = 0;
        pulseIndex = 0;
        sneakStartTime = -1L;
        placedDuringSneak = false;
        lastBridgePlaceTime = 0L;
        lastCursorX = Float.NaN;
        lastCursorY = Float.NaN;
        lastCursorZ = Float.NaN;
        lastFaceId = -1;
        lastPacketPlaceTime = 0L;
    }

    public boolean onPacketPlacement(int faceId, float cx, float cy, float cz, long now) {
        if (faceId < 0 || faceId > 5) {
            return false;
        }
        lastFaceId = faceId;
        lastCursorX = cx;
        lastCursorY = cy;
        lastCursorZ = cz;
        lastPacketPlaceTime = now;
        if (!Float.isFinite(cx) || !Float.isFinite(cy) || !Float.isFinite(cz)
                || cx < -0.02F || cx > 1.02F
                || cy < -0.02F || cy > 1.02F
                || cz < -0.02F || cz > 1.02F) {
            return flag(Math.max(Math.abs(cx), Math.max(Math.abs(cy), Math.abs(cz))), 1.0);
        }
        return false;
    }

    public void onSneakStart(long now) {
        sneakStartTime = now;
        placedDuringSneak = false;
    }

    public boolean onSneakStop(long now) {
        if (sneakStartTime <= 0L || !placedDuringSneak) {
            sneakStartTime = -1L;
            placedDuringSneak = false;
            return false;
        }
        long dur = now - sneakStartTime;
        sneakStartTime = -1L;
        placedDuringSneak = false;
        if (dur >= 30L && dur <= 115L) {
            sneakPulses[pulseIndex] = dur;
            pulseIndex = (pulseIndex + 1) % EAGLE_WINDOW;
            if (pulseCount < EAGLE_WINDOW) {
                pulseCount++;
            }
            if (pulseCount >= EAGLE_WINDOW) {
                double mean = 0.0;
                for (int i = 0; i < EAGLE_WINDOW; i++) {
                    mean += sneakPulses[i];
                }
                mean /= EAGLE_WINDOW;
                double var = 0.0;
                for (int i = 0; i < EAGLE_WINDOW; i++) {
                    double d = sneakPulses[i] - mean;
                    var += d * d;
                }
                double std = Math.sqrt(var / EAGLE_WINDOW);
                if (std < 9.0) {
                    pulseCount = EAGLE_WINDOW / 2;
                    return flag(std, 9.0);
                }
            }
        } else if (dur > 140L) {
            pulseCount = Math.max(0, pulseCount - 2);
        }
        return false;
    }

    public boolean checkBridgePlace(BlockFace clickedFace, boolean fullSupportBlock, boolean isSneaking, long now) {
        boolean isHorizontalBridge = clickedFace != null && clickedFace != BlockFace.UP && clickedFace != BlockFace.DOWN;
        if (!isHorizontalBridge) {
            return false;
        }
        if (lastBridgePlaceTime > 0L && now - lastBridgePlaceTime > 1500L) {
            pulseCount = 0;
        }
        lastBridgePlaceTime = now;
        if (isSneaking && sneakStartTime > 0L) {
            placedDuringSneak = true;
        }
        if (fullSupportBlock && now - lastPacketPlaceTime <= 150L && Float.isFinite(lastCursorX)) {
            boolean mismatch = false;
            if (clickedFace == BlockFace.NORTH && lastFaceId == 2 && lastCursorZ > 0.04F) {
                mismatch = true;
            } else if (clickedFace == BlockFace.SOUTH && lastFaceId == 3 && lastCursorZ < 0.96F) {
                mismatch = true;
            } else if (clickedFace == BlockFace.WEST && lastFaceId == 4 && lastCursorX > 0.04F) {
                mismatch = true;
            } else if (clickedFace == BlockFace.EAST && lastFaceId == 5 && lastCursorX < 0.96F) {
                mismatch = true;
            }
            if (mismatch) {
                if (increaseBuffer(1.0) >= 2.0) {
                    return flag(1.0, 0.0);
                }
            } else {
                decreaseBuffer(0.25);
            }
        }
        return false;
    }
}
