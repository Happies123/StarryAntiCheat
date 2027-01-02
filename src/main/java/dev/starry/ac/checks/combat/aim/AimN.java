package dev.starry.ac.checks.combat.aim;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.RotationCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "Aim (N)", desc = "目标变向零延迟响应与回归平滑零过冲锁跟检测", category = Category.COMBAT, subCategory = SubCategory.AIM)
public final class AimN extends RotationCheck {
    private static final int TRACK_WINDOW = 16;
    private static final int REV_WINDOW = 5;

    private int lastTargetId = -1;
    private double prevIdealYaw = Double.NaN;
    private double prevTargetVelYaw;
    private int stableDirTicks;

    private boolean awaitingReaction;
    private int reactionDir;
    private int reactionTicks;
    private final boolean[] fastReactions = new boolean[REV_WINDOW];
    private int revIndex;
    private int revCount;

    private final double[] errWindow = new double[TRACK_WINDOW];
    private final boolean[] overshootWindow = new boolean[TRACK_WINDOW];
    private final boolean[] corrWindow = new boolean[TRACK_WINDOW];
    private int trackIndex;
    private int trackCount;

    public AimN(PlayerData data) {
        super(data, Check.AimN);
    }

    public void reset() {
        lastTargetId = -1;
        prevIdealYaw = Double.NaN;
        prevTargetVelYaw = 0.0;
        stableDirTicks = 0;
        awaitingReaction = false;
        reactionDir = 0;
        reactionTicks = 0;
        revIndex = 0;
        revCount = 0;
        trackIndex = 0;
        trackCount = 0;
    }

    private static double yawDelta(double from, double to) {
        return AimContext.wrap180(to - from);
    }

    public void check(int targetId, long now, double horizDist, double idealYaw,
                      float fromYaw, float yaw, double stepYaw) {
        if (targetId < 0 || Double.isNaN(idealYaw) || horizDist < 1.2 || horizDist > 5.2
                || data.inbox.transactions.inBurstRecovery(now)) {
            awaitingReaction = false;
            prevIdealYaw = Double.NaN;
            stableDirTicks = 0;
            trackCount = 0;
            return;
        }
        if (targetId != lastTargetId) {
            lastTargetId = targetId;
            prevIdealYaw = idealYaw;
            prevTargetVelYaw = 0.0;
            stableDirTicks = 0;
            awaitingReaction = false;
            return;
        }
        if (Double.isNaN(prevIdealYaw)) {
            prevIdealYaw = idealYaw;
            return;
        }

        double targetVelYaw = yawDelta(prevIdealYaw, idealYaw);
        double errBefore = yawDelta(fromYaw, idealYaw);
        double errAfter = yawDelta(yaw, idealYaw);
        double absErrAfter = Math.abs(errAfter);

        if (awaitingReaction) {
            reactionTicks++;
            boolean matched = (stepYaw * reactionDir > 0.0 && Math.abs(stepYaw) >= 0.9 && absErrAfter <= 4.5);
            if (matched || reactionTicks >= 5) {
                fastReactions[revIndex] = matched && reactionTicks <= 1;
                revIndex = (revIndex + 1) % REV_WINDOW;
                if (revCount < REV_WINDOW) {
                    revCount++;
                }
                if (revCount == REV_WINDOW) {
                    int fastHits = 0;
                    for (int i = 0; i < REV_WINDOW; i++) {
                        if (fastReactions[i]) {
                            fastHits++;
                        }
                    }
                    report(fastHits >= 4, fastHits, 4.0);
                    revCount = 2;
                }
                awaitingReaction = false;
            }
        }

        if (Math.abs(targetVelYaw) >= 1.35) {
            if (prevTargetVelYaw != 0.0 && targetVelYaw * prevTargetVelYaw > 0.0) {
                stableDirTicks++;
            } else {
                if (stableDirTicks >= 2 && Math.abs(prevTargetVelYaw) >= 1.35 && targetVelYaw * prevTargetVelYaw < 0.0) {
                    int newDir = targetVelYaw > 0.0 ? 1 : -1;
                    boolean sameTickMatch = (stepYaw * newDir > 0.0 && Math.abs(stepYaw) >= 0.9 && absErrAfter <= 4.5);
                    if (sameTickMatch) {
                        fastReactions[revIndex] = true;
                        revIndex = (revIndex + 1) % REV_WINDOW;
                        if (revCount < REV_WINDOW) {
                            revCount++;
                        }
                        if (revCount == REV_WINDOW) {
                            int fastHits = 0;
                            for (int i = 0; i < REV_WINDOW; i++) {
                                if (fastReactions[i]) {
                                    fastHits++;
                                }
                            }
                            report(fastHits >= 4, fastHits, 4.0);
                            revCount = 2;
                        }
                    } else {
                        awaitingReaction = true;
                        reactionDir = newDir;
                        reactionTicks = 0;
                    }
                }
                stableDirTicks = 1;
            }

            boolean overshot = (errBefore * errAfter < 0.0) && absErrAfter > 0.35;
            boolean correlated = (stepYaw * targetVelYaw > 0.0) && Math.abs(stepYaw) >= 0.6;
            errWindow[trackIndex] = absErrAfter;
            overshootWindow[trackIndex] = overshot;
            corrWindow[trackIndex] = correlated;
            trackIndex = (trackIndex + 1) % TRACK_WINDOW;
            if (trackCount < TRACK_WINDOW) {
                trackCount++;
            }
            if (trackCount == TRACK_WINDOW) {
                double sumErr = 0.0;
                int overshoots = 0;
                int corrHits = 0;
                for (int i = 0; i < TRACK_WINDOW; i++) {
                    sumErr += errWindow[i];
                    if (overshootWindow[i]) {
                        overshoots++;
                    }
                    if (corrWindow[i]) {
                        corrHits++;
                    }
                }
                double meanErr = sumErr / TRACK_WINDOW;
                double corrRatio = (double) corrHits / TRACK_WINDOW;
                boolean lockedClamp = meanErr <= 1.65 && overshoots == 0 && corrRatio >= 0.85;
                report(lockedClamp, meanErr, 1.65);
                if (lockedClamp) {
                    trackCount = TRACK_WINDOW / 2;
                }
            }
        } else {
            stableDirTicks = 0;
        }

        prevIdealYaw = idealYaw;
        prevTargetVelYaw = targetVelYaw;
    }
}
