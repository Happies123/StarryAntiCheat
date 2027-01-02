package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.core.Point;

public final class AimContext {

    public long now;
    public int targetId;
    public boolean inCombat;
    public boolean inBurst;
    public float fromYaw;
    public float yaw;
    public float fromPitch;
    public float pitch;
    public double deltaYaw;
    public double deltaPitch;
    public double absDeltaYaw;
    public double absDeltaPitch;
    public double stepLen;

    public boolean hasTarget;
    public double horizDist;
    public double targetHalfHeight = 0.9;
    public double distSq;
    public double idealYaw;
    public double idealPitch;
    public double errYawBefore;
    public double errYawAfter;
    public double errPitchBefore;
    public double errPitchAfter;

    public static double wrap180(double angle) {
        double w = angle % 360.0;
        if (w > 180.0) {
            w -= 360.0;
        } else if (w < -180.0) {
            w += 360.0;
        }
        return w;
    }

    public static double fastHypot(double a, double b) {
        return Math.sqrt(a * a + b * b);
    }

    public void populate(long now, int targetId, boolean inCombat, boolean inBurst,
                         float fromYaw, float yaw, float fromPitch, float pitch,
                         Point eyePos, Point targetFeet, double targetHalfHeight) {
        this.now = now;
        this.targetId = targetId;
        this.inCombat = inCombat;
        this.inBurst = inBurst;
        this.fromYaw = fromYaw;
        this.yaw = yaw;
        this.fromPitch = fromPitch;
        this.pitch = pitch;
        this.deltaYaw = wrap180(yaw - fromYaw);
        this.deltaPitch = pitch - fromPitch;
        this.absDeltaYaw = Math.abs(deltaYaw);
        this.absDeltaPitch = Math.abs(deltaPitch);
        this.stepLen = fastHypot(deltaYaw, deltaPitch);

        if (targetId >= 0 && eyePos != null && targetFeet != null) {
            double dx = targetFeet.x - eyePos.x;
            double dz = targetFeet.z - eyePos.z;
            this.distSq = dx * dx + dz * dz;
            if (this.distSq > 1.0e-8) {
                this.hasTarget = true;
                this.horizDist = Math.sqrt(this.distSq);
                this.targetHalfHeight = targetHalfHeight;
                double dy = (targetFeet.y + targetHalfHeight) - eyePos.y;
                this.idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
                this.idealPitch = Math.toDegrees(-Math.atan2(dy, this.horizDist));
                this.errYawBefore = wrap180(this.idealYaw - fromYaw);
                this.errYawAfter = wrap180(this.idealYaw - yaw);
                this.errPitchBefore = this.idealPitch - fromPitch;
                this.errPitchAfter = this.idealPitch - pitch;
                return;
            }
        }
        this.hasTarget = false;
        this.horizDist = -1.0;
        this.distSq = 0.0;
        this.idealYaw = Double.NaN;
        this.idealPitch = Double.NaN;
        this.errYawBefore = 0.0;
        this.errYawAfter = 0.0;
        this.errPitchBefore = 0.0;
        this.errPitchAfter = 0.0;
    }
}
