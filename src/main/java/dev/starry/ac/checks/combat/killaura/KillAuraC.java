package dev.starry.ac.checks.combat.killaura;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import dev.starry.ac.checks.api.AbstractCheck;
import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.Ledger;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Location;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@CheckInfo(name = "KillAura (C)", desc = "全版本隐身环绕假人检测", category = Category.COMBAT, subCategory = SubCategory.KILLAURA)
public final class KillAuraC extends AbstractCheck {
    private static final String[] NAME_PREFIXES = {
            "Alex", "Steve", "Lucas", "Milo", "Noah", "Kiro", "Neko", "Riku", "Sora", "Zane"
    };
    private static final long BOT_DURATION_MS = 3500L;
    private static final long HIT_EXTEND_MS = 3000L;
    private static final long BOT_COOLDOWN_MS = 12000L;
    private static final long COMBAT_WINDOW_MS = 2500L;

    private boolean active;
    private int botEntityId = -1;
    private UUID botUuid;
    private UserProfile botProfile;
    private double botX;
    private double botY;
    private double botZ;
    private long expireTime;
    private long cooldownUntil;
    private int activeTicks;
    private int botHits;
    private int recentCombatHits;
    private long lastCombatHitTime;
    private boolean tabAdded;

    public KillAuraC(PlayerData data) {
        super(data, Check.KillAuraC);
    }

    public boolean isActive() {
        return active;
    }

    public boolean isBotEntity(int entityId) {
        return active && entityId == botEntityId;
    }

    public void onCombatAttack(long now) {
        Ledger.Rule rule = data.plugin.settings.rules.get(Check.KillAuraC);
        if (rule == null || !rule.enabled) {
            return;
        }
        if (now - lastCombatHitTime > COMBAT_WINDOW_MS) {
            recentCombatHits = 0;
        }
        lastCombatHitTime = now;
        recentCombatHits++;
        if (!active && recentCombatHits >= 3 && now >= cooldownUntil && data.ready(now) && !data.plugin.api.special(data.player)) {
            spawn(now);
        }
    }

    public boolean forceSpawn(long now) {
        if (!data.player.isOnline() || data.client.bedrock) {
            return false;
        }
        if (active) {
            despawn();
        }
        return spawn(now);
    }

    private boolean spawn(long now) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(data.player);
        if (user == null || user.getClientVersion() == null) {
            return false;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        botEntityId = 1_600_000_000 + rng.nextInt(300_000_000);
        botUuid = UUID.randomUUID();
        String botName = NAME_PREFIXES[rng.nextInt(NAME_PREFIXES.length)] + rng.nextInt(100, 9999);
        botProfile = new UserProfile(botUuid, botName);
        int fakePing = rng.nextInt(28, 92);

        computeBehindPosition(0);
        float botYaw = (data.currentYaw() + 180.0F) % 360.0F;
        float botPitch = 0.0F;

        try {
            ClientVersion ver = user.getClientVersion();
            if (ver.isOlderThan(ClientVersion.V_1_19_3)) {
                WrapperPlayServerPlayerInfo.PlayerData infoData = new WrapperPlayServerPlayerInfo.PlayerData(
                        null, botProfile, GameMode.SURVIVAL, fakePing
                );
                user.sendPacketSilently(new WrapperPlayServerPlayerInfo(
                        WrapperPlayServerPlayerInfo.Action.ADD_PLAYER, infoData
                ));
            } else {
                WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                        botProfile, false, fakePing, GameMode.SURVIVAL, null, null
                );
                user.sendPacketSilently(new WrapperPlayServerPlayerInfoUpdate(
                        EnumSet.of(
                                WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY,
                                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED
                        ),
                        info
                ));
            }
            tabAdded = true;

            Vector3d pos = new Vector3d(botX, botY, botZ);
            if (ver.isOlderThan(ClientVersion.V_1_20_2)) {
                user.sendPacketSilently(new WrapperPlayServerSpawnPlayer(
                        botEntityId, botUuid, pos, botYaw, botPitch, Collections.emptyList()
                ));
            } else {
                user.sendPacketSilently(new WrapperPlayServerSpawnEntity(
                        botEntityId, Optional.of(botUuid), EntityTypes.PLAYER,
                        pos, botPitch, botYaw, botYaw, 0, Optional.empty()
                ));
            }

            List<EntityData<?>> meta = Collections.singletonList(
                    new EntityData<>(0, EntityDataTypes.BYTE, (byte) 0x20)
            );
            user.sendPacketSilently(new WrapperPlayServerEntityMetadata(botEntityId, meta));

            active = true;
            expireTime = now + BOT_DURATION_MS;
            activeTicks = 0;
            botHits = 0;
            recentCombatHits = 0;
            return true;
        } catch (RuntimeException | LinkageError ex) {
            despawn();
            return false;
        }
    }

    public void tick(long now) {
        if (!active) {
            return;
        }
        Ledger.Rule rule = data.plugin.settings.rules.get(Check.KillAuraC);
        if (rule == null || !rule.enabled || !data.player.isOnline() || data.player.isDead()
                || data.plugin.api.special(data.player) || now >= expireTime) {
            if (botHits == 0) {
                pass(0.0, 1.0);
            }
            despawn();
            cooldownUntil = now + BOT_COOLDOWN_MS;
            return;
        }
        activeTicks++;
        computeBehindPosition(activeTicks);
        User user = PacketEvents.getAPI().getPlayerManager().getUser(data.player);
        if (user == null) {
            despawn();
            return;
        }
        try {
            float botYaw = (data.currentYaw() + 180.0F) % 360.0F;
            user.sendPacketSilently(new WrapperPlayServerEntityTeleport(
                    botEntityId, new Vector3d(botX, botY, botZ), botYaw, 0.0F, false
            ));
        } catch (RuntimeException | LinkageError ex) {
            despawn();
        }
    }

    public boolean onAttack(int entityId, long now) {
        if (!active || entityId != botEntityId) {
            return false;
        }
        botHits++;
        expireTime += HIT_EXTEND_MS;
        double angleDeg = angleToBot();
        if (angleDeg > 55.0 || botHits >= 2) {
            flag(botHits, 1.0);
        }
        return true;
    }

    private void computeBehindPosition(int tick) {
        Location loc = data.player.getLocation();
        double baseYaw = data.currentYaw();
        double swingDeg = Math.sin(tick * 0.32) * 32.0;
        double behindRad = Math.toRadians(baseYaw + 180.0 + swingDeg);
        double dist = 2.35 + Math.cos(tick * 0.25) * 0.25;
        botX = loc.getX() - Math.sin(behindRad) * dist;
        botZ = loc.getZ() + Math.cos(behindRad) * dist;
        botY = loc.getY() + 0.55 + Math.sin(tick * 0.4) * 0.35;
    }

    private double angleToBot() {
        Location eye = data.player.getEyeLocation();
        Point look = Point.direction(data.currentYaw(), data.currentPitch());
        double dx = botX - eye.getX();
        double dy = (botY + 0.9) - eye.getY();
        double dz = botZ - eye.getZ();
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4) {
            return 0.0;
        }
        double dot = (look.x * dx + look.y * dy + look.z * dz) / len;
        dot = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(dot));
    }

    public void despawn() {
        if (!active && !tabAdded) {
            return;
        }
        try {
            User user = PacketEvents.getAPI().getPlayerManager().getUser(data.player);
            if (user != null) {
                if (active && botEntityId >= 0) {
                    user.sendPacketSilently(new WrapperPlayServerDestroyEntities(botEntityId));
                }
                if (tabAdded && botUuid != null && user.getClientVersion() != null) {
                    if (user.getClientVersion().isOlderThan(ClientVersion.V_1_19_3)) {
                        WrapperPlayServerPlayerInfo.PlayerData infoData = new WrapperPlayServerPlayerInfo.PlayerData(
                                null, botProfile, GameMode.SURVIVAL, 0
                        );
                        user.sendPacketSilently(new WrapperPlayServerPlayerInfo(
                                WrapperPlayServerPlayerInfo.Action.REMOVE_PLAYER, infoData
                        ));
                    } else {
                        user.sendPacketSilently(new WrapperPlayServerPlayerInfoRemove(botUuid));
                    }
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        active = false;
        tabAdded = false;
        botEntityId = -1;
        botUuid = null;
        botProfile = null;
        activeTicks = 0;
        botHits = 0;
        expireTime = 0L;
    }

    @Override
    public void reset() {
        super.reset();
        despawn();
        recentCombatHits = 0;
    }
}
