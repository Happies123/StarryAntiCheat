package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (K)", desc = "Augustus 2.6 KillAura 灵敏度覆写、10°插值阶跃、启发式双极抖动与锁停回正检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimK extends RotationCheck {
    private static final double EXPANDER = 16777216.0;
    private static final double AUG_STEP = Math.pow(0.47887325f * 0.6f + 0.2f, 3) * 8.0 * 0.15;
    private static final double TARGET_HALF_WIDTH = 0.3;
    private static final int BIPOLAR_WINDOW = 18;

    private int lastTargetId = -1;
    private Point lastTargetFeet;
    private double lastAbsDeltaYaw;
    private double lastAbsDeltaPitch;
    private double prevTargetErr = Double.NaN;
    private double prevSpeed;
    private boolean pendingInterpSnap;

    private int sensHits;
    private double interpSnaps;

    private final double[] errRing = new double[BIPOLAR_WINDOW];
    private int errCount;
    private int signFlips;
    private int jumpFlips;
    private double lastSignedErr = Double.NaN;

    private int zeroFreezeTicks;
    private double freezeSnaps;

    public AimK(PlayerData data) {
        super(data, Check.AimK);
    }

    public void reset() {
        lastTargetId = -1;
        lastTargetFeet = null;
        lastAbsDeltaYaw = 0.0;
        lastAbsDeltaPitch = 0.0;
        prevTargetErr = Double.NaN;
        prevSpeed = 0.0;
        pendingInterpSnap = false;
        sensHits = 0;
        interpSnaps = 0.0;
        clearBipolar();
        zeroFreezeTicks = 0;
        freezeSnaps = 0.0;
    }

    private void clearBipolar() {
        errCount = 0;
        signFlips = 0;
        jumpFlips = 0;
        lastSignedErr = Double.NaN;
    }

    private static double yawDelta(double from, double to) {
        return Math.IEEEremainder(to - from, 360.0);
    }

    private static double closestYaw(Point eye, Point feet) {
        double cx = Math.max(feet.x - TARGET_HALF_WIDTH, Math.min(eye.x, feet.x + TARGET_HALF_WIDTH));
        double cz = Math.max(feet.z - TARGET_HALF_WIDTH, Math.min(eye.z, feet.z + TARGET_HALF_WIDTH));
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

    private static boolean matchesAugStep(double g) {
        if (g <= 0.05 || g > 0.35) {
            return false;
        }
        double mult = g / AUG_STEP;
        double nearest = Math.rint(mult);
        if (nearest < 1.0 || nearest > 2.0) {
            return false;
        }
        double err = Math.abs(g - nearest * AUG_STEP);
        return err < 0.00055;
    }

    public void check(int targetId, long now, Point eyePos, Point targetFeet,
                      float fromYaw, float yaw, float fromPitch, float pitch) {
        if (targetId < 0 || eyePos == null || targetFeet == null || data.inbox.transactions.inBurstRecovery(now)) {
            clearBipolar();
            pendingInterpSnap = false;
            prevTargetErr = Double.NaN;
            return;
        }

        if (targetId != lastTargetId) {
            lastTargetId = targetId;
            lastTargetFeet = targetFeet;
            clearBipolar();
            pendingInterpSnap = false;
            prevTargetErr = Double.NaN;
            zeroFreezeTicks = 0;
            return;
        }

        double targetMove = 0.0;
        if (lastTargetFeet != null) {
            double tdx = targetFeet.x - lastTargetFeet.x;
            double tdz = targetFeet.z - lastTargetFeet.z;
            targetMove = Math.hypot(tdx, tdz);
        }
        lastTargetFeet = targetFeet;

        double dx = targetFeet.x - eyePos.x;
        double dz = targetFeet.z - eyePos.z;
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < 0.9 || horizDist > 5.0) {
            clearBipolar();
            prevTargetErr = Double.NaN;
            return;
        }

        double deltaYaw = yawDelta(fromYaw, yaw);
        double speed = Math.abs(deltaYaw);
        double absDeltaPitch = Math.abs(pitch - fromPitch);

        if (speed >= 0.25 && lastAbsDeltaYaw >= 0.25) {
            double gy = gcd(speed, lastAbsDeltaYaw);
            if (matchesAugStep(gy)) {
                sensHits++;
            } else if (gy > 0.05 && gy < 0.35) {
                sensHits = Math.max(0, sensHits - 2);
            }
        }
        if (absDeltaPitch >= 0.25 && lastAbsDeltaPitch >= 0.25) {
            double gp = gcd(absDeltaPitch, lastAbsDeltaPitch);
            if (matchesAugStep(gp)) {
                sensHits++;
            } else if (gp > 0.05 && gp < 0.35) {
                sensHits = Math.max(0, sensHits - 2);
            }
        }
        lastAbsDeltaYaw = speed;
        lastAbsDeltaPitch = absDeltaPitch;

        if (sensHits >= 14) {
            flag(sensHits, 14.0);
            sensHits = 6;
        }

        double idealYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double edgeYaw = closestYaw(eyePos, targetFeet);
        double idealErr = yawDelta(idealYaw, yaw);
        double edgeErr = yawDelta(edgeYaw, yaw);
        double signedErr = Math.abs(edgeErr) < Math.abs(idealErr) ? edgeErr : idealErr;
        double currAbsErr = Math.abs(signedErr);

        if (pendingInterpSnap) {
            pendingInterpSnap = false;
            if (speed <= 1.6 && currAbsErr <= 0.65) {
                interpSnaps += 1.0;
                if (interpSnaps >= 3.0) {
                    flag(interpSnaps, 3.0);
                    interpSnaps = 1.0;
                }
            } else {
                interpSnaps = Math.max(0.0, interpSnaps - 0.35);
            }
        } else if (!Double.isNaN(prevTargetErr)
                && prevTargetErr > 4.0 && prevTargetErr <= 10.5
                && prevSpeed >= 1.0 && prevSpeed <= 5.5
                && speed >= 4.2 && speed >= prevSpeed * 1.65
                && currAbsErr <= 0.35) {
            pendingInterpSnap = true;
        } else if (speed > 1.0) {
            interpSnaps = Math.max(0.0, interpSnaps - 0.04);
        }
        prevTargetErr = currAbsErr;
        prevSpeed = speed;

        if (targetMove >= 0.04 && speed >= 0.55) {
            if (!Double.isNaN(lastSignedErr)) {
                if (lastSignedErr * signedErr < 0.0 && Math.abs(lastSignedErr) <= 5.5 && currAbsErr <= 5.5) {
                    signFlips++;
                    if (Math.abs(signedErr - lastSignedErr) >= 1.2) {
                        jumpFlips++;
                    }
                }
            }
            lastSignedErr = signedErr;
            errRing[errCount++] = signedErr;
            if (errCount >= BIPOLAR_WINDOW) {
                double sum = 0.0;
                double maxAbs = 0.0;
                for (int i = 0; i < BIPOLAR_WINDOW; i++) {
                    sum += errRing[i];
                    maxAbs = Math.max(maxAbs, Math.abs(errRing[i]));
                }
                double meanErr = Math.abs(sum / BIPOLAR_WINDOW);
                boolean bipolar = signFlips >= 9 && jumpFlips >= 6 && meanErr <= 1.15 && maxAbs <= 6.0;
                report(bipolar, signFlips, 9.0);
                clearBipolar();
            }
        } else if (targetMove < 0.01) {
            clearBipolar();
        }

        if (targetMove >= 0.05) {
            if (speed == 0.0 && absDeltaPitch == 0.0 && currAbsErr <= 1.5) {
                zeroFreezeTicks++;
            } else {
                if (zeroFreezeTicks >= 2 && speed >= 2.5 && currAbsErr <= 0.28) {
                    freezeSnaps += 1.0;
                    if (freezeSnaps >= 5.0) {
                        flag(freezeSnaps, 5.0);
                        freezeSnaps = 2.0;
                    }
                } else if (speed > 0.5) {
                    freezeSnaps = Math.max(0.0, freezeSnaps - 0.15);
                }
                zeroFreezeTicks = 0;
            }
        }
    }
}
