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
    public final Limits limits;
    public final boolean monitor;
    public final boolean console;
    public final Set<String> excluded;
    public final List<String> commands;
    public final int maxPing;
    public final int lagTick;
    public final int alertMs;
    public final long decayMs;
    public final long cooldownMs;
    public static Settings read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        return new Settings(yaml);
    }
    public Settings(YamlConfiguration yaml) {
        monitor = readBoolean(yaml, "monitor-only");
        console = readBoolean(yaml, "console-alerts");
        excluded = new HashSet<>(readStringList(yaml, "excluded-worlds"));
        commands = readStringList(yaml, "punish-commands");
        maxPing = readInt(yaml, "max-ping-ms", 50, 5000);
        lagTick = readInt(yaml, "lag-tick-ms", 65, 2000);
        alertMs = readInt(yaml, "alert-interval-ms", 0, 60000);
        decayMs = readInt(yaml, "vl-decay-seconds", 1, 86400) * 1000L;
        cooldownMs = readInt(yaml, "punish-cooldown-seconds", 1, 86400) * 1000L;
        limits = new Limits( readDouble(yaml, "limits.speed-multiplier", 0.8, 3.0), readDouble(yaml, "limits.reach-margin", 0.0, 5.0), readDouble(yaml, "limits.block-margin", 0.0, 5.0), readInt(yaml, "limits.timer-lead-ms", 100, 5000), readInt(yaml, "limits.combat-cps", 1, 120), readInt(yaml, "limits.place-per-second", 1, 120), readInt(yaml, "limits.break-per-second", 1, 120), readInt(yaml, "limits.clicks-per-second", 1, 120) );
        for (Check check : Check.values()) {
            String path = "checks." + check.name() + ".";
            boolean mitigate = readBoolean(yaml, path + "mitigate");
            if (mitigate && check.kind == Check.Kind.PACKET) {
                throw new IllegalArgumentException(path + "mitigate 此项仅支持预警和命令");
            }
            rules.put(check, new Ledger.Rule( readBoolean(yaml, path + "enabled"), readInt(yaml, path + "buffer", 1, 100), mitigate, readInt(yaml, path + "punish-vl", 0, 100000) ));
        }
        ConfigurationSection checksSection = yaml.getConfigurationSection("checks");
        if (checksSection == null) {
            throw new IllegalArgumentException("缺少 checks 配置段");
        }
        for (String name : checksSection.getKeys(false)) {
            if (Check.find(name) == null) {
                throw new IllegalArgumentException("未知检测项 " + name);
            }
        }
    }
    private static List<String> readStringList(YamlConfiguration yaml, String key) {
        if (!yaml.isList(key)) {
            throw new IllegalArgumentException(key + " 必须是列表");
        }
        List<String> result = new ArrayList<>();
        for (Object item : yaml.getList(key)) {
            if (!(item instanceof String) || ((String) item).trim().isEmpty()) {
                throw new IllegalArgumentException(key + " 列表项必须是非空字符串");
            }
            result.add(((String) item).trim());
        }
        return result;
    }
    private static boolean readBoolean(YamlConfiguration yaml, String key) {
        if (!yaml.isBoolean(key)) {
            throw new IllegalArgumentException(key + " 必须是 true 或 false");
        }
        return yaml.getBoolean(key);
    }
    private static double readDouble(YamlConfiguration yaml, String key, double min, double max) {
        Object raw = yaml.get(key);
        double value = raw instanceof Number ? ((Number) raw).doubleValue() : Double.NaN;
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(key + " 超出范围 [" + min + ", " + max + "]");
        }
        return value;
    }
    private static int readInt(YamlConfiguration yaml, String key, int min, int max) {
        double value = readDouble(yaml, key, min, max);
        if (value != Math.floor(value)) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
        return (int) value;
    }
}
