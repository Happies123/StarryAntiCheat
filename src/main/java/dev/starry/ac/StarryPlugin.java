package dev.starry.ac;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.command.Admin;
import dev.starry.ac.compat.Compatibility;
import dev.starry.ac.compat.FoliaScheduler;
import dev.starry.ac.config.Settings;
import dev.starry.ac.core.Time;
import dev.starry.ac.gui.MenuGui;
import dev.starry.ac.listener.GameListener;
import dev.starry.ac.packet.PacketBridge;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.util.*;
import java.util.logging.Level;

public final class StarryPlugin extends JavaPlugin {
    public final Map<UUID, PlayerData> sessions = new LinkedHashMap<>();
    private final Map<Integer, PlayerData> playerEntities = new HashMap<>();
    private final Map<Integer, WeakReference<LivingEntity>> livingEntityCache = new HashMap<>();
    public final Set<UUID> muted = new HashSet<>();
    public Settings settings;
    public Compatibility api;
    public FoliaScheduler scheduler;
    public MenuGui gui;
    private PacketBridge packetBridge;
    private File settingsFile;
    public long lagUntil;
    private long lastTickTime;
    private long nextErrorLogTime;
    public double tickMs = 50.0;

    public static final String PREFIX = "§b✦ §3§lStarry§f§lAC §8» §7";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            settingsFile = selectConfigFile();
            settings = Settings.read(settingsFile);
            scheduler = new FoliaScheduler(this);
            api = new Compatibility(getLogger());
            gui = new MenuGui(this);
            packetBridge = new PacketBridge(getLogger());
            packetBridge.start();
            Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
            Admin adminCommand = new Admin(this);
            getCommand("starryac").setExecutor(adminCommand);
            getCommand("starryac").setTabCompleter(adminCommand);
            for (Player player : Bukkit.getOnlinePlayers()) {
                track(player);
            }
            scheduler.runGlobalFixedRate(this::tick, 1L, 1L);
            getLogger().info("已启动 " + enabledCount() + "/" + Check.values().length + " 项检测 | " + api.status() + " | " + (scheduler.isFolia() ? "Folia" : "Bukkit") + " | " + (settings.monitor ? "只告警" : "按项处置"));
        } catch (Exception | LinkageError ex) {
            getLogger().log(Level.SEVERE, "StarryAntiCheat 启动失败", ex);
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (packetBridge != null) {
            packetBridge.stop();
        }
        sessions.clear();
        playerEntities.clear();
        livingEntityCache.clear();
        muted.clear();
    }

    public int enabledCount() {
        int count = 0;
        for (Check check : Check.values()) {
            if (settings.rules.get(check).enabled) {
                count++;
            }
        }
        return count;
    }

    private File selectConfigFile() throws Exception {
        File config = new File(getDataFolder(), "config.yml");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(config);
        if (yaml.contains("checks.NoSlowB") && yaml.contains("checks.ScaffoldD")
                && yaml.contains("checks.AimI") && yaml.contains("checks.AimJ") && yaml.contains("checks.ScaffoldG") && yaml.contains("checks.StrafeA") && !yaml.contains("checks.VelocityC")) {
            return config;
        }
        File migrated = new File(getDataFolder(), "config-v2.7.yml");
        if (!migrated.exists()) {
            try (InputStream defaults = getResource("config.yml")) {
                Files.copy(Objects.requireNonNull(defaults), migrated.toPath());
            }
        }
        getLogger().warning("检测到旧版配置，已保留原文件并启用 config-v2.7.yml（新增 AimF-I、VelocityC 与 GUI 控制）。");
        return migrated;
    }

    public String configName() {
        return settingsFile.getName();
    }

    public void reloadSettings() throws Exception {
        settings = Settings.read(settingsFile);
        long now = Time.now();
        for (PlayerData data : sessions.values()) {
            data.reset(now, 800);
        }
    }

    public boolean toggleCheckEnabled(Check check) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(settingsFile);
        String key = "checks." + check.name() + ".enabled";
        boolean next = !yaml.getBoolean(key, true);
        yaml.set(key, next);
        yaml.save(settingsFile);
        settings = new Settings(yaml);
        return next;
    }

    public boolean toggleCheckMitigate(Check check) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(settingsFile);
        String key = "checks." + check.name() + ".mitigate";
        boolean next = !yaml.getBoolean(key, false);
        yaml.set(key, next);
        yaml.save(settingsFile);
        settings = new Settings(yaml);
        return next;
    }

    public boolean toggleMonitorMode() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(settingsFile);
        boolean next = !yaml.getBoolean("monitor-only", false);
        yaml.set("monitor-only", next);
        yaml.save(settingsFile);
        settings = new Settings(yaml);
        return next;
    }

    public void track(Player player) {
        PlayerData data = new PlayerData(this, player);
        sessions.put(player.getUniqueId(), data);
        playerEntities.put(player.getEntityId(), data);
        packetBridge.inboxes.put(player.getUniqueId(), data.inbox);
    }

    public PlayerData targetPlayer(int entityId) {
        PlayerData target = playerEntities.get(entityId);
        if (target != null && target.player.getEntityId() == entityId) {
            return target;
        }
        return null;
    }

    public LivingEntity findLivingEntity(World world, int entityId) {
        PlayerData playerTarget = targetPlayer(entityId);
        if (playerTarget != null) {
            return playerTarget.player;
        }
        WeakReference<LivingEntity> cachedRef = livingEntityCache.get(entityId);
        LivingEntity cached = cachedRef != null ? cachedRef.get() : null;
        if (cached != null && !cached.isDead() && cached.isValid() && cached.getWorld() == world && cached.getEntityId() == entityId) {
            return cached;
        }
        if (livingEntityCache.size() > 1024) {
            livingEntityCache.clear();
        }
        for (LivingEntity entity : world.getLivingEntities()) {
            if (entity.getEntityId() == entityId) {
                livingEntityCache.put(entityId, new WeakReference<>(entity));
                return entity;
            }
        }
        return null;
    }

    public void untrack(Player player) {
        packetBridge.inboxes.remove(player.getUniqueId());
        sessions.remove(player.getUniqueId());
        playerEntities.remove(player.getEntityId());
        muted.remove(player.getUniqueId());
    }

    private void tick() {
        long now = Time.now();
        if (lastTickTime != 0L) {
            long elapsed = now - lastTickTime;
            tickMs = tickMs * 0.95 + elapsed * 0.05;
            if (elapsed > settings.lagTick || tickMs > 61.0) {
                lagUntil = now + 1100L;
            }
        }
        lastTickTime = now;
        for (PlayerData data : new ArrayList<>(sessions.values())) {
            try {
                if (data.player.isOnline()) {
                    data.tick(now);
                }
            } catch (RuntimeException | LinkageError ex) {
                data.reset(now, 2000);
                if (now >= nextErrorLogTime) {
                    nextErrorLogTime = now + 10000L;
                    getLogger().log(Level.WARNING, "玩家检测出现异常，已重置采样。", ex);
                }
            }
        }
    }

    public void alert(PlayerData data, Check check, int vl, double actual, double limit) {
        String vlColor = vl >= 9 ? "§c§l" : (vl >= 4 ? "§e" : "§a");
        boolean highPrecision = (Math.abs(actual) > 0.0 && Math.abs(actual) < 0.01)
                || (Math.abs(limit) > 0.0 && Math.abs(limit) < 0.01);
        String fmt = highPrecision ? "%.4f" : "%.2f";
        String actualStr = String.format(Locale.ROOT, fmt, actual);
        String limitStr = String.format(Locale.ROOT, fmt, limit);

        String formatted = PREFIX
                + "§f" + data.player.getName()
                + " §7触发 §b" + check.name()
                + " §8(" + vlColor + "VL " + vl + "§8)"
                + " §8[§7" + actualStr + "§8/§f" + limitStr + "§8]"
                + " §8[§3" + data.ping + "ms §8| §d" + data.client.describe() + "§8]";

        if (settings.console) {
            getLogger().info(ChatColor.stripColor(formatted));
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!muted.contains(online.getUniqueId()) && online.hasPermission("starryac.alerts")) {
                online.sendMessage(formatted);
            }
        }
    }

    public void alert(String detail) {
        if (settings.console) {
            getLogger().info(ChatColor.stripColor(detail));
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!muted.contains(online.getUniqueId()) && online.hasPermission("starryac.alerts")) {
                online.sendMessage(PREFIX + "§f" + detail);
            }
        }
    }

    public void commands(PlayerData data, Check check, int vl) {
        Settings activeSettings = settings;
        UUID playerId = data.player.getUniqueId();
        scheduler.runEntity(data.player, () -> {
            if (activeSettings != settings || sessions.get(playerId) != data || !data.ready(Time.now())) {
                return;
            }
            for (String template : activeSettings.commands) {
                String cmd = template.replace("{player}", data.player.getName())
                        .replace("{uuid}", playerId.toString())
                        .replace("{check}", check.name())
                        .replace("{vl}", Integer.toString(vl));
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.startsWith("/") ? cmd.substring(1) : cmd);
            }
        });
    }
}
