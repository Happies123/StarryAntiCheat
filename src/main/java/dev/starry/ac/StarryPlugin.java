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
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class StarryPlugin extends JavaPlugin {
    public final Map<UUID, PlayerData> sessions = new ConcurrentHashMap<>();
    private final Map<Integer, PlayerData> playerEntities = new ConcurrentHashMap<>();
    private final Map<Integer, WeakReference<LivingEntity>> livingEntityCache = new ConcurrentHashMap<>();
    private final Map<UUID, Runnable> entityTickTasks = new ConcurrentHashMap<>();
    public final Set<UUID> muted = ConcurrentHashMap.newKeySet();
    public Settings settings;
    public Compatibility api;
    public FoliaScheduler scheduler;
    public MenuGui gui;
    private PacketBridge packetBridge;
    private File settingsFile;
    public volatile long lagUntil;
    private long lastTickTime;
    private volatile long nextErrorLogTime;
    public volatile double tickMs = 50.0;

    public static final String PREFIX = "§b✦ §3§lStarry§f§lAC §8» §7";

    @Override
    public void onEnable() {
        long startTime = System.currentTimeMillis();
        saveDefaultConfig();
        try {
            settingsFile = new File(getDataFolder(), "config.yml");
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
            printBanner(System.currentTimeMillis() - startTime);
        } catch (Exception | LinkageError ex) {
            getLogger().log(Level.SEVERE, "StarryAntiCheat 启动失败", ex);
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    private void printBanner(long costMs) {
        String version = getDescription().getVersion();
        String platform = scheduler.isFolia() ? "Folia" : "Bukkit";
        String mcVer = Bukkit.getBukkitVersion().split("-")[0];
        String javaVer = System.getProperty("java.version");
        String[] lines = {
                "",
                "  §b ____  _                            §3    _    ____",
                "  §b/ ___|| |_ __ _ _ __ _ __ _   _     §3   / \\  / ___|",
                "  §b\\___ \\| __/ _` | '__| '__| | | |    §3  / _ \\| |",
                "  §b ___) | || (_| | |  | |  | |_| |    §3 / ___ \\ |___",
                "  §b|____/ \\__\\__,_|_|  |_|   \\__, |    §3/_/   \\_\\____|",
                "  §b                          |___/",
                "  §8------------------------------------------------------",
                "  §b* §f版本 §8> §bStarryAntiCheat v" + version + "   §8| §f调度 §8> §3" + platform,
                "  §b* §f检测 §8> §a" + enabledCount() + "§7/§f" + Check.values().length + " 项已启用          §8| §f耗时 §8> §e" + costMs + "ms",
                "  §b* §f环境 §8> §7" + Bukkit.getName() + " " + mcVer + " (Java " + javaVer + ")",
                "  §b* §f兼容 §8> §7" + api.status(),
                "  §b* §fQQ Group §8> §b1056118232",
                "  §8------------------------------------------------------",
                ""
        };
        for (String line : lines) {
            Bukkit.getConsoleSender().sendMessage(line);
        }
    }

    @Override
    public void onDisable() {
        if (packetBridge != null) {
            packetBridge.stop();
        }
        for (Runnable cancel : entityTickTasks.values()) {
            cancel.run();
        }
        entityTickTasks.clear();
        for (PlayerData data : sessions.values()) {
            data.killAuraBot.despawn();
        }
        sessions.clear();
        playerEntities.clear();
        livingEntityCache.clear();
        muted.clear();
        Bukkit.getConsoleSender().sendMessage("§b* §3§lStarry§f§lAC §8> §7已安全卸载并清理全部会话。");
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

    public String configName() {
        return settingsFile.getName();
    }

    public void reloadSettings() throws Exception {
        settings = Settings.read(settingsFile);
        long now = Time.now();
        for (PlayerData data : sessions.values()) {
            if (scheduler.isFolia()) {
                scheduler.runEntity(data.player, () -> data.reset(now, 800));
            } else {
                data.reset(now, 800);
            }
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

    public boolean toggleCheckSetback(Check check) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(settingsFile);
        String key = "checks." + check.name() + ".setback";
        boolean next = !yaml.getBoolean(key, false);
        yaml.set(key, next);
        yaml.save(settingsFile);
        settings = new Settings(yaml);
        return next;
    }

    public void track(Player player) {
        UUID uuid = player.getUniqueId();
        Runnable prevTask = entityTickTasks.remove(uuid);
        if (prevTask != null) {
            prevTask.run();
        }
        PlayerData data = new PlayerData(this, player);
        sessions.put(uuid, data);
        playerEntities.put(player.getEntityId(), data);
        packetBridge.inboxes.put(uuid, data.inbox);
        if (scheduler.isFolia()) {
            entityTickTasks.put(uuid, scheduler.runEntityFixedRate(player, () -> tickPlayer(data, Time.now()), 1L, 1L));
        }
    }

    public PlayerData targetPlayer(int entityId) {
        PlayerData target = playerEntities.get(entityId);
        if (target != null && target.player.getEntityId() == entityId) {
            return target;
        }
        return null;
    }

    public LivingEntity findLivingEntity(Player viewer, int entityId) {
        if (viewer == null || !scheduler.isOwnedByCurrentRegion(viewer)) {
            return null;
        }
        PlayerData playerTarget = targetPlayer(entityId);
        if (playerTarget != null) {
            return scheduler.isOwnedByCurrentRegion(playerTarget.player) ? playerTarget.player : null;
        }
        WeakReference<LivingEntity> cachedRef = livingEntityCache.get(entityId);
        LivingEntity cached = cachedRef != null ? cachedRef.get() : null;
        if (cached != null && scheduler.isOwnedByCurrentRegion(cached)
                && !cached.isDead() && cached.isValid()
                && cached.getWorld() == viewer.getWorld() && cached.getEntityId() == entityId) {
            return cached;
        }
        if (livingEntityCache.size() > 1024) {
            livingEntityCache.clear();
        }
        for (Entity entity : viewer.getNearbyEntities(10.0, 10.0, 10.0)) {
            if (entity instanceof LivingEntity && scheduler.isOwnedByCurrentRegion(entity) && entity.getEntityId() == entityId) {
                LivingEntity living = (LivingEntity) entity;
                livingEntityCache.put(entityId, new WeakReference<>(living));
                return living;
            }
        }
        return null;
    }

    public void untrack(Player player) {
        UUID uuid = player.getUniqueId();
        Runnable task = entityTickTasks.remove(uuid);
        if (task != null) {
            task.run();
        }
        packetBridge.inboxes.remove(uuid);
        PlayerData removed = sessions.remove(uuid);
        if (removed != null) {
            removed.killAuraBot.despawn();
        }
        playerEntities.remove(player.getEntityId());
        muted.remove(uuid);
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
        if (!scheduler.isFolia()) {
            for (PlayerData data : new ArrayList<>(sessions.values())) {
                tickPlayer(data, now);
            }
        }
    }

    private void tickPlayer(PlayerData data, long now) {
        try {
            if (sessions.get(data.player.getUniqueId()) == data && data.player.isOnline()) {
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

    public void commands(PlayerData data, Check check, int vl, List<String> templates) {
        if (templates == null || templates.isEmpty()) {
            return;
        }
        Settings activeSettings = settings;
        UUID playerId = data.player.getUniqueId();
        String playerName = data.player.getName();
        List<String> toRun = new ArrayList<>(templates);
        Runnable runner = () -> {
            if (activeSettings != settings || sessions.get(playerId) != data) {
                return;
            }
            if (!scheduler.isFolia() && !data.ready(Time.now())) {
                return;
            }
            for (String template : toRun) {
                String cmd = template
                        .replace("%player%", playerName)
                        .replace("{player}", playerName)
                        .replace("%uuid%", playerId.toString())
                        .replace("{uuid}", playerId.toString())
                        .replace("%check%", check.name())
                        .replace("{check}", check.name())
                        .replace("%vl%", Integer.toString(vl))
                        .replace("{vl}", Integer.toString(vl));
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.startsWith("/") ? cmd.substring(1) : cmd);
            }
        };
        if (scheduler.isFolia()) {
            scheduler.runGlobal(runner);
        } else {
            scheduler.runEntity(data.player, runner);
        }
    }
}
