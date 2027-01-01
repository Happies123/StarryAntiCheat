package dev.starry.ac.playerdata.tracker;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.checks.combat.autoclicker.AutoClickerA;
import dev.starry.ac.checks.combat.autoclicker.AutoClickerB;
import dev.starry.ac.checks.combat.killaura.KillAuraA;
import dev.starry.ac.checks.combat.noswing.NoSwingA;
import dev.starry.ac.checks.packet.badpackets.BadPacketsD;
import dev.starry.ac.checks.packet.timer.TimerA;
import dev.starry.ac.checks.packet.timer.TimerB;
import dev.starry.ac.config.Limits;
public final class ProtocolTracker {
    private final PlayerData data;
    private final TimerA timerA;
    private final TimerB timerB;
    private final KillAuraA killAuraA;
    private final NoSwingA noSwingA;
    private final AutoClickerA autoClickerA;
    private final AutoClickerB autoClickerB;

    public ProtocolTracker(PlayerData data) {
        this.data = data;
        this.timerA = new TimerA(data);
        this.timerB = new TimerB(data);
        this.killAuraA = new KillAuraA(data);
        this.noSwingA = new NoSwingA(data);
        this.autoClickerA = new AutoClickerA(data);
        this.autoClickerB = new AutoClickerB(data);
    }
    private long lastMoveTime = -1L;
    private long lastAttackTime = -1L;
    private long lastDigTime = -1L;
    public void reset() {
        lastMoveTime = -1L;
        lastAttackTime = -1L;
        lastDigTime = -1L;
        timerA.reset();
        killAuraA.reset();
        noSwingA.reset();
        autoClickerA.reset();
        autoClickerB.reset();
    }
    public void move(long now, int pingMs, Limits limits) {
        if (lastMoveTime < 0L || now - lastMoveTime > 10000L) {
            timerA.reset();
            timerB.start(now);
        } else if (now - lastMoveTime > 1500L) {

            timerA.reset();
            timerB.check(now);
        }
        else {
            timerA.check(now - lastMoveTime, pingMs, limits.timerLead);
            timerB.check(now);
        }
        lastMoveTime = now;
        noSwingA.update(now);
    }
    public void attack(long now, int targetEntityId, int playerEntityId) {
        BadPacketsD.check(targetEntityId, playerEntityId, data);
        killAuraA.check(now, targetEntityId);
        noSwingA.attack(now);
        lastAttackTime = now;
    }
    public void dig(long now) {
        lastDigTime = now;
        autoClickerB.reset();
        autoClickerA.reset();
    }
    public void swing(long now, Limits limits) {
        noSwingA.swing(now);
        if (lastAttackTime < 0L || now - lastAttackTime > 1000L || (lastDigTime >= 0L && now - lastDigTime < 400L)) {
            autoClickerA.reset();
            autoClickerB.reset();
            return;
        }
        autoClickerA.check(now, limits.cps);
        autoClickerB.check(now);
    }
}
