package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (M)", desc = "原始偏航角 720° 阶跃注入、绝对角 GCD 模锁与非标灵敏度覆写检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimM extends RotationCheck {
    private static final double OVERRIDE_STEP = 0.13887366;
    private static final double DEFAULT_STEP = 0.15;

    private boolean hasPrev;
    private float prevRawYaw;
    private float prevPitch;
    private double prevAbsDeltaPitch;

    private long lastSeenTpTime;
    private float expectedTpYaw = Float.NaN;
    private float preTpRawYaw = Float.NaN;
    private int tpCheckWindow;
    private boolean initialJoinWindow = true;
    private int joinTicksChecked;
    private float joinSpawnYaw = Float.NaN;

    private double inferredStep = Double.NaN;
    private boolean nonAlignedSeen;
    private int absModLockStreak;

    private boolean normalDefaultSensSeen;
    private int overrideStreak;
    private int overrideDistinctBits;

    public AimM(PlayerData data) {
        super(data, Check.AimM);
    }

    public void reset() {
        hasPrev = false;
        prevAbsDeltaPitch = 0.0;
        tpCheckWindow = 0;
        inferredStep = Double.NaN;
        nonAlignedSeen = false;
        absModLockStreak = 0;
        overrideStreak = 0;
        overrideDistinctBits = 0;
    }

    private static double modDist(double value, double step) {
        if (step <= 1.0e-6) {
            return 1.0;
        }
        double rem = Math.abs(value % step);
        return Math.min(rem, Math.abs(step - rem));
    }

    private static double gcd(double a, double b) {
        double x = Math.max(a, b);
        double y = Math.min(a, b);
        for (int i = 0; i < 16 && y > 1.0e-4; i++) {
            double r = x % y;
            x = y;
            y = r;
        }
        return x;
    }

    public void check(float rawYaw, float pitch, long now, boolean inCombat) {
        if (!Float.isFinite(rawYaw) || !Float.isFinite(pitch)) {
            return;
        }

        long serverTpTime = data.inbox.lastServerTeleportTime;
        float serverTpYaw = data.inbox.lastServerTeleportYaw;
        if (serverTpTime > 0L && serverTpTime != lastSeenTpTime && Float.isFinite(serverTpYaw)) {
            lastSeenTpTime = serverTpTime;
            expectedTpYaw = serverTpYaw;
            preTpRawYaw = hasPrev ? prevRawYaw : Float.NaN;
            tpCheckWindow = 10;
        }

        if (initialJoinWindow) {
            if (Float.isNaN(joinSpawnYaw) && data.player != null) {
                float locYaw = data.player.getLocation().getYaw();
                if (Float.isFinite(locYaw) && Math.abs(locYaw) <= 360.0f) {
                    joinSpawnYaw = locYaw;
                }
            }
            joinTicksChecked++;
            if (joinTicksChecked > 40 || data.totalTicks > 80) {
                initialJoinWindow = false;
            } else if (Float.isFinite(joinSpawnYaw)) {
                double diff = rawYaw - joinSpawnYaw;
                double wrapped = AimContext.wrap180(diff);
                if (Math.abs(diff) >= 540.0 && Math.abs(Math.abs(diff) - 720.0) <= 135.0 && Math.abs(wrapped) <= 135.0) {
                    flag(Math.abs(diff), 540.0);
                    initialJoinWindow = false;
                }
            }
        }

        boolean inTpGrace = serverTpTime > 0L && now - serverTpTime <= 450L;
        boolean inBurst = data.inbox.transactions.inBurstRecovery(now);

        if (tpCheckWindow > 0 && !inTpGrace && Float.isFinite(expectedTpYaw)) {
            tpCheckWindow--;
            double diff = rawYaw - expectedTpYaw;
            double wrapped = AimContext.wrap180(diff);
            boolean preWasAlreadyOffset = Float.isFinite(preTpRawYaw)
                    && Math.abs(preTpRawYaw - (expectedTpYaw + Math.copySign(720.0, diff))) <= 180.0;
            if (!preWasAlreadyOffset && Math.abs(diff) >= 540.0
                    && Math.abs(Math.abs(diff) - 720.0) <= 135.0 && Math.abs(wrapped) <= 135.0) {
                flag(Math.abs(diff), 540.0);
                tpCheckWindow = 0;
            }
        }

        if (!hasPrev) {
            hasPrev = true;
            prevRawYaw = rawYaw;
            prevPitch = pitch;
            return;
        }

        double rawDeltaYaw = rawYaw - prevRawYaw;
        double wrappedDeltaYaw = AimContext.wrap180(rawDeltaYaw);
        double absDeltaYaw = Math.abs(wrappedDeltaYaw);
        double absDeltaPitch = Math.abs(pitch - prevPitch);

        if (!inTpGrace && !inBurst && Math.abs(rawDeltaYaw) >= 540.0
                && Math.abs(Math.abs(rawDeltaYaw) - 720.0) <= 120.0
                && absDeltaYaw <= 105.0) {
            flag(Math.abs(rawDeltaYaw), 540.0);
        }

        if (!inTpGrace && !inBurst && Math.abs(pitch) < 89.5f) {
            if (absDeltaPitch >= 0.08 && absDeltaPitch <= 20.0 && prevAbsDeltaPitch >= 0.08 && prevAbsDeltaPitch <= 20.0) {
                double candidate = gcd(absDeltaPitch, prevAbsDeltaPitch);
                if (candidate >= 0.04 && candidate <= 1.5) {
                    inferredStep = Double.isNaN(inferredStep) ? candidate : (inferredStep * 0.7 + candidate * 0.3);
                }
            }

            if (!Double.isNaN(inferredStep) && inferredStep >= 0.04 && inferredStep <= 1.5) {
                double rem90 = modDist(90.0, inferredStep);
                if (rem90 > 0.004) {
                    double yawRem = modDist(rawYaw, inferredStep);
                    double pitchRem = modDist(pitch, inferredStep);
                    if (yawRem > 0.003 || pitchRem > 0.003) {
                        nonAlignedSeen = true;
                        absModLockStreak = Math.max(0, absModLockStreak - 2);
                    } else if (inCombat && nonAlignedSeen && absDeltaYaw >= 0.3 && absDeltaPitch >= 0.2
                            && yawRem <= 1.5e-4 && pitchRem <= 1.5e-4) {
                        absModLockStreak++;
                        if (absModLockStreak >= 8) {
                            flag(absModLockStreak, 8.0);
                            absModLockStreak = 4;
                        }
                    }
                }
            }

            if (absDeltaYaw >= 0.25 && absDeltaPitch >= 0.25 && absDeltaYaw <= 45.0 && absDeltaPitch <= 30.0) {
                boolean yawDef = modDist(absDeltaYaw, DEFAULT_STEP) <= 3.5e-4;
                boolean pitchDef = modDist(absDeltaPitch, DEFAULT_STEP) <= 3.5e-4;
                boolean yawOvr = modDist(absDeltaYaw, OVERRIDE_STEP) <= 3.5e-4;
                boolean pitchOvr = modDist(absDeltaPitch, OVERRIDE_STEP) <= 3.5e-4;

                if (!inCombat) {
                    if (yawDef && pitchDef && (!yawOvr || !pitchOvr)) {
                        normalDefaultSensSeen = true;
                    }
                    overrideStreak = Math.max(0, overrideStreak - 1);
                } else {
                    if (yawOvr && pitchOvr && (!yawDef || !pitchDef)) {
                        overrideStreak++;
                        int bucket = (int) Math.min(30, Math.round(absDeltaPitch / OVERRIDE_STEP));
                        overrideDistinctBits |= (1 << bucket);
                        int threshold = normalDefaultSensSeen ? 8 : 14;
                        if (overrideStreak >= threshold && Integer.bitCount(overrideDistinctBits) >= 3) {
                            flag(overrideStreak, threshold);
                            overrideStreak = threshold / 2;
                        }
                    } else {
                        overrideStreak = Math.max(0, overrideStreak - 2);
                        if (overrideStreak == 0) {
                            overrideDistinctBits = 0;
                        }
                    }
                }
            }
        }

        prevRawYaw = rawYaw;
        prevPitch = pitch;
        if (absDeltaPitch >= 0.05) {
            prevAbsDeltaPitch = absDeltaPitch;
        }
    }
}
