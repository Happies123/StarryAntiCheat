package dev.starry.ac.config;

import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.Ledger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class Settings {
    public final Map<Check, Ledger.Rule> rules = new EnumMap<>(Check.class);
    public final Limits limits = new Limits(1.0, 0.005, 0.65, 250, 25, 18, 24, 28);
    public final boolean monitor = false;
    public final boolean console = true;
    public final Set<String> excluded = Collections.emptySet();
    public final int maxPing = 450;
    public final int lagTick = 140;
    public final int alertMs = 1200;
    public final long decayMs = 60000L;
    public final long cooldownMs = 3000L;

    public static Settings read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        return new Settings(yaml);
    }

    public Settings(YamlConfiguration yaml) {
        ConfigurationSection checksSection = yaml.getConfigurationSection("checks");
        if (checksSection == null) {
            throw new IllegalArgumentException("缺少 checks 配置段");
        }
        for (String name : checksSection.getKeys(false)) {
            if (Check.find(name) == null) {
                throw new IllegalArgumentException("未知检测项 " + name);
            }
        }
        for (Check check : Check.values()) {
            String path = "checks." + check.name() + ".";
            boolean enabled = readBoolean(yaml, path + "enabled", true);
            boolean setback = readBoolean(yaml, path + "setback", defaultSetback(check));
            int setbackVl = readPositiveInt(yaml, path + "setback-vl", 1);
            Map<Integer, List<String>> commands = readCommands(yaml.getConfigurationSection(path + "commands"));
            rules.put(check, new Ledger.Rule(enabled, defaultBuffer(check), setback, setbackVl, commands));
        }
    }

    private static boolean readBoolean(YamlConfiguration yaml, String key, boolean fallback) {
        if (!yaml.contains(key)) {
            return fallback;
        }
        if (!yaml.isBoolean(key)) {
            throw new IllegalArgumentException(key + " 必须是 true 或 false");
        }
        return yaml.getBoolean(key);
    }


    private static int readPositiveInt(YamlConfiguration yaml, String key, int fallback) {
        if (!yaml.contains(key)) {
            return fallback;
        }
        if (!yaml.isInt(key)) {
            throw new IllegalArgumentException(key + " 必须是正整数");
        }
        int val = yaml.getInt(key);
        if (val < 1) {
            throw new IllegalArgumentException(key + " 必须大于等于 1");
        }
        return val;
    }

    private static Map<Integer, List<String>> readCommands(ConfigurationSection section) {
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<Integer, List<String>> result = new TreeMap<>();
        for (String rawKey : section.getKeys(false)) {
            int vl;
            try {
                vl = Integer.parseInt(rawKey.trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("指令触发 VL 必须是正整数: " + rawKey);
            }
            if (vl <= 0) {
                throw new IllegalArgumentException("指令触发 VL 必须大于 0: " + rawKey);
            }
            List<String> list = new ArrayList<>();
            if (section.isList(rawKey)) {
                for (Object item : section.getList(rawKey)) {
                    if (item instanceof String && !((String) item).trim().isEmpty()) {
                        list.add(((String) item).trim());
                    }
                }
            } else if (section.isString(rawKey)) {
                String single = section.getString(rawKey);
                if (single != null && !single.trim().isEmpty()) {
                    list.add(single.trim());
                }
            }
            if (!list.isEmpty()) {
                result.put(vl, Collections.unmodifiableList(list));
            }
        }
        return result.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(result);
    }

    private static boolean defaultSetback(Check check) {
        switch (check) {
            case SpeedA:
            case VelocityA:
            case SpeedB:
            case SpeedC:
            case StrafeA:
            case FlyA:
            case FlyB:
            case FlyC:
            case StepA:
            case NoFallA:
            case NoSlowA:
            case NoSlowB:
            case JesusA:
            case JesusB:
            case FastClimbA:
            case PhaseA:
            case ReachA:
            case HitBoxA:
            case BacktrackA:
            case FakeLagA:
            case AimM:
            case KillAuraB:
            case KillAuraC:
            case ScaffoldA:
            case ScaffoldB:
            case ScaffoldC:
            case ScaffoldD:
            case ScaffoldE:
            case ScaffoldF:
            case ScaffoldG:
            case ScaffoldH:
            case BlockReachA:
            case BlockReachB:
            case FastPlaceA:
            case FastBreakA:
            case NukerA:
            case FastUseA:
            case FastBowA:
            case InventoryA:
            case InventoryB:
                return true;
            default:
                return false;
        }
    }

    private static int defaultBuffer(Check check) {
        switch (check) {
            case BadPacketsA:
            case BadPacketsB:
            case BadPacketsC:
            case BadPacketsD:
            case PacketFloodA:
            case KillAuraC:
            case NoFallA:
            case ReachA:
            case HitBoxA:
            case BacktrackA:
            case FakeLagA:
            case AimM:
                return 1;
            case SpeedB:
            case StrafeA:
            case FlyB:
            case FlyC:
            case StepA:
            case JesusA:
            case JesusB:
            case KillAuraA:
            case KillAuraB:
            case ScaffoldC:
            case ScaffoldD:
            case ScaffoldE:
            case ScaffoldF:
            case ScaffoldG:
            case ScaffoldH:
            case BlockReachA:
            case BlockReachB:
            case FastUseA:
            case FastBowA:
                return 2;
            case AimB:
            case AimC:
            case AimD:
            case AimE:
            case AimF:
            case AimG:
            case AimH:
            case AimI:
            case AimJ:
            case AimK:
            case AimL:
            case AimN:
                return 1;
            case AimA:
                return 2;
            case TimerA:
                return 4;
            default:
                return 3;
        }
    }
}
