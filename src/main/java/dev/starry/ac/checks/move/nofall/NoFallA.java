package dev.starry.ac.checks.move.nofall;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "NoFall (A)", desc = "Grim/Karhu 风格 GroundSpoof 检测", category = Category.MOVEMENT, subCategory = SubCategory.NOFALL)
public final class NoFallA extends PositionCheck {
    private static final double GROUND_GRID = 1.0 / 64.0;
    private int noGroundStreak;
    private int cleanAirStreak;

    public NoFallA(PlayerData data) {
        super(data, Check.NoFallA);
    }

    @Override
    public void reset() {
        super.reset();
        this.noGroundStreak = 0;
        this.cleanAirStreak = 0;
    }

    @Override
    public void handle(final MoveSample sample) {
        if (sample.timeGap
                || sample.to.special || sample.from.special
                || sample.to.liquid || sample.from.liquid
                || sample.to.climb || sample.from.climb
                || sample.to.surface || sample.from.surface
                || sample.to.inside || sample.from.inside) {
            noGroundStreak = 0;
            cleanAirStreak = 0;
            decreaseBuffer(0.25);
            return;
        }

        boolean clientGround = sample.to.clientGround;
        boolean serverGround = sample.to.serverGround;
        boolean fromServerGround = sample.from.serverGround;
        boolean mathGround = isMathGround(sample.to.position.y);

        boolean midAirSpoof = clientGround
                && !serverGround
                && !fromServerGround
                && sample.airTicks >= 2;

        boolean mathGroundSpoof = clientGround
                && !serverGround
                && !mathGround
                && Math.abs(sample.deltaY) > 1e-4;

        boolean ascendGroundSpoof = clientGround
                && !serverGround
                && sample.deltaY > 0.15;

        if (!clientGround && serverGround && fromServerGround
                && Math.abs(sample.deltaY) < 1e-4 && sample.deltaXZ > 0.08) {
            noGroundStreak++;
        } else {
            noGroundStreak = 0;
        }
        boolean noGroundSpoof = noGroundStreak >= 4;

        if (midAirSpoof || mathGroundSpoof || ascendGroundSpoof || noGroundSpoof) {
            cleanAirStreak = 0;
            double severity = noGroundSpoof ? noGroundStreak : Math.max(1.0, sample.airTicks);

            flag(sample, severity, 1.0);
        } else if (serverGround && clientGround) {
            cleanAirStreak = 0;
            pass(sample, 0.0, 1.0);
        } else if (!clientGround && !serverGround) {

            if (++cleanAirStreak >= 6) {
                cleanAirStreak = 0;
                pass(sample, 0.0, 1.0);
            }
        }
    }

    private static boolean isMathGround(double y) {
        double mod = Math.abs(y) % GROUND_GRID;
        return mod < 1e-4 || Math.abs(mod - GROUND_GRID) < 1e-4;
    }
}
