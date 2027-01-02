package dev.starry.ac.checks.move.noslow;
import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;
@CheckInfo(name = "NoSlow (A)", desc = "使用物品 0.2f 减速预测与双帧确认检测", category = Category.MOVEMENT, subCategory = SubCategory.NOSLOW)
public final class NoSlowA extends PositionCheck {
    private static final double GROUND_FRICTION = 0.546;
    private static final double AIR_FRICTION = 0.91;
    private static final double SLOWDOWN_MULTIPLIER = 0.2;
    private static final double OFFSET_TOLERANCE = 0.03;
    private int usingItemTicks;
    private boolean flaggedLastTick;
    private boolean slotChangedLastTick;
    public NoSlowA(PlayerData data) {
        super(data, Check.NoSlowA);
    }
    public void onSlotChange() {
        this.slotChangedLastTick = true;
    }
    @Override
    public void reset() {
        super.reset();
        this.usingItemTicks = 0;
        this.flaggedLastTick = false;
        this.slotChangedLastTick = false;
    }
    @Override
    public void handle(final MoveSample sample) {
        if (!sample.to.usingItem || sample.timeGap) {
            usingItemTicks = 0;
            flaggedLastTick = false;
            decreaseBuffer(0.25);
            return;
        }
        if (slotChangedLastTick || sample.jumped) {
            slotChangedLastTick = false;
            flaggedLastTick = false;
            return;
        }
        usingItemTicks++;
        if (usingItemTicks < 2) {
            return;
        }
        boolean wasOnGround = sample.from.serverGround;
        double friction = (wasOnGround && sample.lastLastGround) ? GROUND_FRICTION : AIR_FRICTION;
        double baseAcceleration = wasOnGround ? (0.1 * sample.speedScale * (0.16277136 / (0.6 * 0.6 * 0.6))) : 0.02;
        double slowedAcceleration = baseAcceleration * SLOWDOWN_MULTIPLIER;
        double predictedMaxDeltaXZ = sample.lastDeltaXZ * friction + slowedAcceleration;
        double offset = sample.deltaXZ - predictedMaxDeltaXZ;
        if (offset > OFFSET_TOLERANCE) {
            if (flaggedLastTick) {
                if (increaseBuffer(1.0) >= 2.0) {
                    flag(sample, sample.deltaXZ, predictedMaxDeltaXZ);
                }
            } else {
                flaggedLastTick = true;
            }
        } else {
            flaggedLastTick = false;
            decreaseBuffer(0.25);
            pass(sample, sample.deltaXZ, predictedMaxDeltaXZ);
        }
    }
}
