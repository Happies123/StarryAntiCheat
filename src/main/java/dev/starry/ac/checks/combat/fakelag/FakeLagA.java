package dev.starry.ac.checks.combat.fakelag;

import dev.starry.ac.checks.api.AbstractCheck;
import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.playerdata.tracker.TransactionTracker;

@CheckInfo(name = "FakeLag (A)", desc = "战斗期上行移动包方波脉冲与攻击同步度检测", category = Category.COMBAT, subCategory = SubCategory.FAKELAG)
public final class FakeLagA extends AbstractCheck {
    private int lastSeenSeq;
    private double pulseBuffer;
    private long lastPulseCountedTime;

    public FakeLagA(PlayerData data) {
        super(data, Check.FakeLagA);
    }

    public void tick(long now, long lastAttackTime) {
        TransactionTracker tx = data.inbox.transactions;
        if (!tx.hasBaseline() || tx.isNoisyNetwork() || !data.ready(now)) {
            lastSeenSeq = tx.combatPulseSeq();
            return;
        }
        if (lastPulseCountedTime > 0L && now - lastPulseCountedTime > 12000L) {
            pulseBuffer = Math.max(0.0, pulseBuffer - 0.5);
            lastPulseCountedTime = now;
        }
        int seq = tx.combatPulseSeq();
        if (seq == lastSeenSeq) {
            return;
        }
        lastSeenSeq = seq;
        long pulseTime = tx.lastCombatPulseTime();
        long gapMs = tx.lastCombatPulseGapMs();
        int burst = tx.lastCombatPulseBurst();
        boolean nearAttack = lastAttackTime > 0L && Math.abs(pulseTime - lastAttackTime) <= 260L;
        if (nearAttack && gapMs >= 140L && burst >= 3) {
            pulseBuffer += 1.0;
            lastPulseCountedTime = now;
            if (pulseBuffer >= 4.0) {
                flag(gapMs, 140.0);
                pulseBuffer = 2.0;
            } else {
                pass(gapMs, 140.0);
            }
        }
    }

    @Override
    public void reset() {
        super.reset();
        lastSeenSeq = data.inbox.transactions.combatPulseSeq();
        pulseBuffer = 0.0;
        lastPulseCountedTime = 0L;
    }
}
