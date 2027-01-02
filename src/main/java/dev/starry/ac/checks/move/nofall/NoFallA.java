package dev.starry.ac.checks.move.nofall;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PositionCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

@CheckInfo(name = "NoFall (A)", desc = "伪造着地、坠落微跳复位与落地坐标劫持检测", category = Category.MOVEMENT, subCategory = SubCategory.NOFALL)
public final class NoFallA extends PositionCheck {
    private static final double GROUND_GRID = 1.0 / 64.0;
    private int midAirSpoofStreak;
    private int noGroundStreak;
    private int cleanGroundStreak;
    private double fallDistance;

    public NoFallA(PlayerData data) {
        super(data, Check.NoFallA);
    }

    @Override
    public void reset() {
        super.reset();
        this.midAirSpoofStreak = 0;
        this.noGroundStreak = 0;
        this.cleanGroundStreak = 0;
        this.fallDistance = 0.0;
    }

    @Override
    public void handle(final MoveSample sample) {
        if (sample.to.special || sample.from.special
                || sample.to.liquid || sample.from.liquid
                || sample.to.climb || sample.from.climb
                || sample.to.surface || sample.from.surface
                || sample.to.inside || sample.from.inside) {
            midAirSpoofStreak = 0;
            noGroundStreak = 0;
            cleanGroundStreak = 0;
            fallDistance = 0.0;
            return;
        }

        boolean clientGround = sample.to.clientGround;
        boolean serverGround = sample.to.serverGround;
        boolean fromServerGround = sample.from.serverGround;
        boolean nearGround = sample.to.nearGround;
        boolean mathGround = isMathGround(sample.to.position.y);

        if (!serverGround && sample.deltaY < 0.0) {
            fallDistance += -sample.deltaY;
        } else if (sample.deltaY > 0.1) {
            fallDistance = 0.0;
        }

        boolean clearMidAir = clientGround && !serverGround && !fromServerGround && !nearGround;
        if (clearMidAir && sample.airTicks >= 2 && (!mathGround || sample.deltaY < -0.08 || sample.deltaY > 0.15)) {
            midAirSpoofStreak++;
        } else {
            midAirSpoofStreak = 0;
        }

        boolean continuousMidAirSpoof = midAirSpoofStreak >= 3;

        boolean highFallPacketSpoof = clearMidAir
                && fallDistance >= 2.5
                && sample.airTicks >= 3
                && (!mathGround || sample.deltaY < -0.08);

        boolean landingNoGround = !sample.timeGap
                && !clientGround
                && serverGround
                && !fromServerGround
                && fallDistance >= 3.5;

        boolean packetJumpMicroUp = !sample.timeGap
                && sample.to.hasPosition
                && !serverGround
                && !fromServerGround
                && fallDistance >= 2.2
                && sample.lastDeltaY < -0.25
                && sample.deltaY > 0.0
                && sample.deltaY < 0.12;

        if (!sample.timeGap && sample.to.hasPosition && !clientGround
                && serverGround && fromServerGround
                && Math.abs(sample.deltaY) < 1e-4 && sample.deltaXZ > 0.12) {
            noGroundStreak++;
        } else {
            noGroundStreak = 0;
        }
        boolean noGroundSpoof = noGroundStreak >= 6;

        if (continuousMidAirSpoof || highFallPacketSpoof || landingNoGround || noGroundSpoof || packetJumpMicroUp) {
            cleanGroundStreak = 0;
            double severity;
            if (highFallPacketSpoof || landingNoGround || packetJumpMicroUp) {
                severity = fallDistance;
            } else if (noGroundSpoof) {
                severity = noGroundStreak;
            } else {
                severity = midAirSpoofStreak;
            }
            flag(sample, severity, 1.0);
        } else if (serverGround && clientGround) {
            if (++cleanGroundStreak >= 10) {
                cleanGroundStreak = 0;
                pass(sample, 0.0, 1.0);
            }
        }

        if (serverGround) {
            fallDistance = 0.0;
        }
    }

    private static boolean isMathGround(double y) {
        double mod = Math.abs(y) % GROUND_GRID;
        return mod < 1e-4 || Math.abs(mod - GROUND_GRID) < 1e-4;
    }
}
