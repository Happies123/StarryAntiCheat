package dev.starry.ac.checks.combat.backtrack;

import dev.starry.ac.checks.api.AbstractCheck;
import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.playerdata.tracker.TransactionTracker;

@CheckInfo(name = "Backtrack (A)", desc = "非战斗基线 RTT 对照与双通道延迟分离检测", category = Category.COMBAT, subCategory = SubCategory.BACKTRACK)
public final class BacktrackA extends AbstractCheck {
    private boolean spikedInCombat;
    private long spikeStartTime;
    private double peakDeltaMs;
    private double cycleBuffer;
    private long lastCycleTime;
    private int splitStreak;

    public BacktrackA(PlayerData data) {
        super(data, Check.BacktrackA);
    }

    public void tick(long now) {
        TransactionTracker tx = data.inbox.transactions;
        if (!tx.hasBaseline() || tx.isNoisyNetwork() || !data.ready(now)) {
            spikedInCombat = false;
            splitStreak = 0;
            return;
        }
        double base = tx.baseRtt();
        double jitter = tx.baseJitter();
        double effRtt = tx.effectivePing(data.ping, now);
        double delta = effRtt - base;
        double spikeThresh = Math.max(70.0, jitter * 3.5);
        double recoverThresh = Math.max(25.0, jitter * 1.5);
        boolean inCombat = tx.inCombatWindow(now, 1800L);

        if (lastCycleTime > 0L && now - lastCycleTime > 45000L) {
            cycleBuffer = Math.max(0.0, cycleBuffer - 1.0);
            lastCycleTime = now;
        }

        if (inCombat) {
            int ka = tx.keepAlivePing();
            if (ka >= 0) {
                double split = effRtt - ka;
                double splitThresh = Math.max(95.0, jitter * 4.0);
                if (split >= splitThresh) {
                    splitStreak++;
                    if (splitStreak >= 4) {
                        flag(split, splitThresh);
                        splitStreak = 2;
                    }
                } else {
                    splitStreak = Math.max(0, splitStreak - 1);
                }
            }
            if (delta >= spikeThresh) {
                if (!spikedInCombat) {
                    spikedInCombat = true;
                    spikeStartTime = now;
                    peakDeltaMs = delta;
                } else if (delta > peakDeltaMs) {
                    peakDeltaMs = delta;
                }
            }
        } else if (spikedInCombat) {
            if (delta <= recoverThresh && now - spikeStartTime <= 8000L) {
                spikedInCombat = false;
                cycleBuffer += 1.0;
                lastCycleTime = now;
                if (cycleBuffer >= 4.0) {
                    flag(peakDeltaMs, spikeThresh);
                    cycleBuffer = 2.0;
                } else {
                    pass(peakDeltaMs, spikeThresh);
                }
            } else if (now - spikeStartTime > 8000L) {
                spikedInCombat = false;
            }
        }
    }

    @Override
    public void reset() {
        super.reset();
        spikedInCombat = false;
        spikeStartTime = 0L;
        peakDeltaMs = 0.0;
        cycleBuffer = 0.0;
        lastCycleTime = 0L;
        splitStreak = 0;
    }
}
