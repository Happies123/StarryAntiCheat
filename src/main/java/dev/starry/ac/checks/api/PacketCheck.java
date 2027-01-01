package dev.starry.ac.checks.api;

import dev.starry.ac.playerdata.PlayerData;

public abstract class PacketCheck extends AbstractCheck {
    protected PacketCheck(PlayerData data, Check checkType) {
        super(data, checkType);
    }
}
