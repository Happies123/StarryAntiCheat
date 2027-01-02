package dev.starry.ac.checks.api;

import dev.starry.ac.playerdata.PlayerData;

public abstract class RotationCheck extends AbstractCheck {
    protected RotationCheck(PlayerData data, Check checkType) {
        super(data, checkType);
    }
}
