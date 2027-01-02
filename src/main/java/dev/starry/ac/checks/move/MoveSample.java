package dev.starry.ac.checks.move;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.playerdata.tracker.MovementTracker.Frame;

public final class MoveSample {
    public final Frame from;
    public final Frame to;
    public final double deltaX;
    public final double deltaZ;
    public final double deltaXZ;
    public final double deltaY;
    public final double lastDeltaX;
    public final double lastDeltaZ;
    public final double lastDeltaXZ;
    public final double lastDeltaY;
    public final double speedScale;
    public final double groundBaseY;
    public final int airTicks;
    public final boolean jumped;
    public final boolean flatGround;
    public final boolean lastLastGround;
    public final boolean timeGap;
    private final PlayerData data;
    private boolean suspicious;
    private boolean mitigated;

    public MoveSample(Frame from, Frame to, double lastDeltaX, double lastDeltaZ, double lastDeltaXZ,
                      double lastDeltaY, double groundBaseY, int airTicks, boolean jumpedLastTick,
                      boolean lastLastGround, double speedMultiplier, PlayerData data) {
        this.from = from;
        this.to = to;
        this.data = data;
        this.lastDeltaX = lastDeltaX;
        this.lastDeltaZ = lastDeltaZ;
        this.lastDeltaXZ = lastDeltaXZ;
        this.lastDeltaY = lastDeltaY;
        this.groundBaseY = groundBaseY;
        this.airTicks = airTicks;
        this.lastLastGround = lastLastGround;
        this.deltaX = to.position.x - from.position.x;
        this.deltaZ = to.position.z - from.position.z;
        this.deltaXZ = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
        this.deltaY = to.position.y - from.position.y;
        this.timeGap = to.timestamp - from.timestamp > 145L;
        this.speedScale = Math.max(1.0, Math.max(to.speedFactor, from.speedFactor)) * speedMultiplier;
        this.jumped = from.serverGround && deltaY > 0.15;
        this.flatGround = to.serverGround && from.serverGround && !jumped && !jumpedLastTick;
    }

    public void flag(Check check, double actualValue, double maxLimit) {
        suspicious = true;
        mitigated |= data.flag(check, actualValue, maxLimit);
    }

    public void pass(Check check, double actualValue, double maxLimit) {
        data.pass(check, actualValue, maxLimit);
    }

    public void observe(Check check, boolean isSuspicious, double actualValue, double maxLimit) {
        if (isSuspicious) {
            flag(check, actualValue, maxLimit);
        } else {
            pass(check, actualValue, maxLimit);
        }
    }

    public boolean isSuspicious() {
        return suspicious;
    }

    public boolean shouldMitigate() {
        return mitigated;
    }
}
