package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (J)", desc = "移动目标高精度双点锁头、三维跟瞄与零延迟变向追踪检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimJ extends RotationCheck {
    private static final int SIZE = 21;
    private static final double TARGET_HALF_WIDTH = 0.3;
    private static final double TARGET_HALF_HEIGHT = 0.9;
    private static final double TARGET_RADIUS = AimContext.fastHypot(0.6, 0.6) * 0.5;
    private static final double EXPANDER = 16777216.0;

    private int seqTargetId = -1;
    private long seqTick = -1L;
    private long seqTime = -1L;

    private Point lastTargetFeet;
    private double lastIdealYaw = Double.NaN;
    private double lastBearingDelta;
    private double lastAbsDeltaYaw;
    private double lastAbsDeltaPitch;

    private final double[] bearings = new double[4];
    private int bearingUsed;
    private final double[] pitchBearings = new double[3];
    private int pitchBearingUsed;

    private long batchStartTick;
    private int count;
    private int fast;
    private int left;
    private int right;
    private int close;
    private int locked;
    private int corner;
    private int pitchLocked;
    private int instantReversals;
    private int gridMismatches;
    private double minSpeed = Double.POSITIVE_INFINITY;
    private double maxSpeed;

    public AimJ(PlayerData data) {
        super(data, Check.AimJ);
    }

    public void reset() {
        seqTargetId = -1;
        seqTick = -1L;
        seqTime = -1L;
        lastTargetFeet = null;
        lastIdealYaw = Double.NaN;
        lastBearingDelta = 0.0;
        lastAbsDeltaYaw = 0.0;
        lastAbsDeltaPitch = 0.0;
        clearBatch();
    }

    private void clearBatch() {
        count = 0;
        fast = 0;
        left = 0;
        right = 0;
        close = 0;
        locked = 0;
        corner = 0;
        pitchLocked = 0;
        instantReversals = 0;
        gridMismatches = 0;
        minSpeed = Double.POSITIVE_INFINITY;
        maxSpeed = 0.0;
        bearingUsed = 0;
        pitchBearingUsed = 0;
    }

    private static double yawDelta(double from, double to) {
        return AimContext.wrap180(to - from);
    }

    private static boolean overlapsPitch(float pitch, double distance, double height, double radius, double halfHeight) {
        double angle = Math.toRadians(pitch);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return distance > radius
                && Math.abs(height * cos - distance * sin) <= halfHeight * cos + radius * Math.abs(sin) + 0.1;
    }

    private static double closestYaw(Point eye, Point feet) {
        double minX = feet.x - TARGET_HALF_WIDTH;
        double maxX = feet.x + TARGET_HALF_WIDTH;
        double minZ = feet.z - TARGET_HALF_WIDTH;
        double maxZ = feet.z + TARGET_HALF_WIDTH;
        double cx = Math.max(minX, Math.min(eye.x, maxX));
        double cz = Math.max(minZ, Math.min(eye.z, maxZ));
        return Math.toDegrees(Math.atan2(-(cx - eye.x), cz - eye.z));
    }

    private static double gcd(double a, double b) {
        long x = Math.round(Math.abs(a) * EXPANDER);
        long y = Math.round(Math.abs(b) * EXPANDER);
        if (x == 0L || y == 0L) {
            return 0.0;
        }
        int steps = 0;
        while (y != 0L && steps++ < 64) {
            long t = x % y;
            x = y;
            y = t;
        }
        return x / EXPANDER;
    }

    private void addBearing(double value) {
        if (bearingUsed >= bearings.length || !Double.isFinite(value)) {
            return;
        }
        for (int i = 0; i < bearingUsed; i++) {
            if (Math.abs(yawDelta(bearings[i], value)) < 0.1) {
                return;
            }
        }
        bearings[bearingUsed++] = value;
    }

    private void addPitchBearing(double value) {
        if (pitchBearingUsed >= pitchBearings.length || !Double.isFinite(value)) {
            return;
        }
        for (int i = 0; i < pitchBearingUsed; i++) {
            if (Math.abs(pitchBearings[i] - value) < 0.25) {
                return;
            }
        }
        pitchBearings[pitchBearingUsed++] = value;
    }

    public void check(int targetId, long tick, long now, Point eyePos, Point targetFeet, double targetHalfHeight,
                      float fromYaw, float yaw, float fromPitch, float pitch) {
        if (targetId < 0 || eyePos == null || targetFeet == null || data.inbox.transactions.inBurstRecovery(now)) {
            reset();
            return;
        }

        long tickGap = tick - seqTick;
        long elapsedMs = now - seqTime;
        boolean seqOk = targetId == seqTargetId
                && tickGap >= 1L && tickGap <= 3L
                && elapsedMs >= 10L && elapsedMs <= 250L;
        seqTargetId = targetId;
        seqTick = tick;
        seqTime = now;

        double targetMove = 0.0;
        if (seqOk && lastTargetFeet != null) {
            double tdx = targetFeet.x - lastTargetFeet.x;
            double tdy = targetFeet.y - lastTargetFeet.y;
            double tdz = targetFeet.z - lastTargetFeet.z;
            targetMove = Math.sqrt(tdx * tdx + tdy * tdy + tdz * tdz);
        }
        lastTargetFeet = targetFeet;

        if (!seqOk || (count > 0 && tick - batchStartTick > 3L * SIZE)) {
            clearBatch();
            lastIdealYaw = Double.NaN;
            lastBearingDelta = 0.0;
            return;
        }

        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double horizDist = AimContext.fastHypot(dx, dz);
        double height = eyePos.y - (targetFeet.y + targetHalfHeight);
        boolean movingAndPlausible = targetMove >= 0.05
                && overlapsPitch(pitch, horizDist, height, TARGET_RADIUS, targetHalfHeight);

        double turn = yawDelta(fromYaw, yaw);
        double speed = Math.abs(turn);
        double absDeltaPitch = Math.abs(pitch - fromPitch);

        double idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double edgeYaw = closestYaw(eyePos, targetFeet);
        double idealPitch = Math.toDegrees(Math.atan2(height, horizDist));

        double bearingDelta = Double.isNaN(lastIdealYaw) ? 0.0 : yawDelta(lastIdealYaw, idealYaw);
        boolean targetReversed = !Double.isNaN(lastIdealYaw)
                && Math.abs(bearingDelta) >= 0.6
                && Math.abs(lastBearingDelta) >= 0.6
                && (bearingDelta * lastBearingDelta) < 0.0;
        lastIdealYaw = idealYaw;
        lastBearingDelta = bearingDelta;

        if (!movingAndPlausible || speed <= 1.0) {
            lastAbsDeltaYaw = speed;
            lastAbsDeltaPitch = absDeltaPitch;
            return;
        }

        if (count == 0) {
            batchStartTick = tick;
        }

        if (lastAbsDeltaYaw > 0.1 && speed > 0.1) {
            double yGcd = gcd(speed, lastAbsDeltaYaw);
            if (yGcd > 0.0 && yGcd < 0.0045) {
                gridMismatches++;
            }
        }
        if (lastAbsDeltaPitch > 0.1 && absDeltaPitch > 0.1) {
            double pGcd = gcd(absDeltaPitch, lastAbsDeltaPitch);
            if (pGcd > 0.0 && pGcd < 0.0045) {
                gridMismatches++;
            }
        }
        lastAbsDeltaYaw = speed;
        lastAbsDeltaPitch = absDeltaPitch;

        double error = Math.abs(yawDelta(idealYaw, yaw));
        double edge = Math.abs(yawDelta(edgeYaw, yaw));
        double pitchError = Math.abs(idealPitch - pitch);

        if (speed >= 3.0) {
            fast++;
        }
        if (turn > 0.0) {
            right++;
        } else {
            left++;
        }
        minSpeed = Math.min(minSpeed, speed);
        maxSpeed = Math.max(maxSpeed, speed);

        if (error <= 0.45) {
            close++;
            addBearing(idealYaw);
        }
        if (error <= 0.02) {
            locked++;
        }
        if (edge <= 0.02 && error > 0.45 && Math.abs(edgeYaw % 90.0) > 1e-4) {
            corner++;
            addBearing(edgeYaw);
        }
        if (pitchError <= 0.08 && absDeltaPitch > 0.25) {
            pitchLocked++;
            addPitchBearing(idealPitch);
        }
        if (targetReversed && error <= 0.45 && (turn * bearingDelta) > 0.0) {
            instantReversals++;
        }

        if (++count < SIZE) {
            return;
        }

        boolean variedBearings = bearingUsed >= bearings.length;
        boolean reversing = left >= 3 && right >= 3;
        boolean varying = maxSpeed - minSpeed > 1.5;
        boolean precise = locked >= 17 || corner >= 17;
        boolean follows = close >= 17 && fast >= 12 && (reversing || varying);
        boolean gridBroken = gridMismatches > 2;
        boolean threeDLock = close >= 16 && pitchLocked >= 15 && pitchBearingUsed >= pitchBearings.length;
        boolean zeroLatencyReverse = instantReversals >= 4 && close >= 14;

        boolean flagged = variedBearings && (
                (precise && (reversing || varying))
                        || ((precise || follows) && gridBroken)
                        || threeDLock
                        || zeroLatencyReverse
        );

        double score = Math.max(Math.max(locked, corner), Math.max(close, pitchLocked));
        report(flagged, score, 13.5);
        clearBatch();
    }
}
