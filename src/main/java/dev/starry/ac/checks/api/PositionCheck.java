package dev.starry.ac.checks.api;

import dev.starry.ac.checks.move.MoveSample;
import dev.starry.ac.playerdata.PlayerData;

public abstract class PositionCheck extends AbstractCheck {
    protected static final double JUMP_MOMENTUM = 0.42F;
    protected static final double WORLD_GRAVITY = 0.08;
    protected static final double VERTICAL_AIR_FRICTION = 0.98F;
    protected static final float JUMP_MOVEMENT_FACTOR = 0.026F;
    protected static final float LAND_MOVEMENT_FACTOR = 0.16277136F;
    protected static final float SPRINT_BOOST = 1.3F;
    protected static final float AIR_FRICTION = 0.91F;
    protected static final double JUMP_BOOST = 0.2;

    protected PositionCheck(PlayerData data, Check checkType) {
        super(data, checkType);
    }

    public abstract void handle(final MoveSample sample);

    protected void flag(MoveSample sample, double actualValue, double maxLimit) {
        sample.flag(checkType, actualValue, maxLimit);
    }

    protected void fail(MoveSample sample, double actualValue, double maxLimit) {
        flag(sample, actualValue, maxLimit);
    }

    protected void pass(MoveSample sample, double actualValue, double maxLimit) {
        sample.pass(checkType, actualValue, maxLimit);
    }
}
