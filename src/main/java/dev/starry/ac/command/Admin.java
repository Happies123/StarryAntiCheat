package dev.starry.ac.command;

import dev.starry.ac.StarryPlugin;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.config.Settings;
import dev.starry.ac.core.Time;
import dev.starry.ac.playerdata.Ledger;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.*;

public final class Admin implements TabExecutor {
    private static final List<String> BASIC_SUBCOMMANDS = Arrays.asList("gui", "menu", "help", "status", "checks", "info", "reach", "logs", "alerts");
    private final StarryPlugin plugin;

    public Admin(StarryPlugin plugin) {
        this.plugin = plugin;
    }

    private void tell(CommandSender sender, String message) {
        sender.sendMessage(StarryPlugin.PREFIX + message);
    }

    private boolean isAdmin(CommandSender sender) {
        return sender.hasPermission("starryac.admin");
    }

    private boolean deny(CommandSender sender) {
        tell(sender, "§c权限不足");
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        Settings cfg = plugin.settings;
        switch (sub) {
            case "gui":
            case "menu":
                if (!(sender instanceof Player)) {
                    tell(sender, "§c仅游戏内玩家可打开 GUI 控制面板");
                    return true;
                }
                plugin.gui.openMain((Player) sender);
                return true;
            case "status":
                tell(sender, "v" + plugin.getDescription().getVersion() + " | " + plugin.enabledCount() + "/" + Check.values().length + " 项 | " + plugin.sessions.size() + " 人 | " + String.format(Locale.ROOT, "%.1f ms/tick", plugin.tickMs));
                tell(sender, plugin.api.status() + " | Java 版 | " + plugin.configName());
                tell(sender, Time.now() < plugin.lagUntil ? "§e卡顿保护中" : "§a采样正常");
                return true;
            case "alerts":
                if (!(sender instanceof Player)) {
                    tell(sender, "控制台默认输出预警日志");
                    return true;
                }
                if (!sender.hasPermission("starryac.alerts")) {
                    return deny(sender);
                }
                UUID playerId = ((Player) sender).getUniqueId();
                if (plugin.muted.remove(playerId)) {
                    tell(sender, "§a已开启预警");
                } else {
                    plugin.muted.add(playerId);
                    tell(sender, "已关闭本次在线期间的预警");
                }
                return true;
            case "checks":
                if (args.length > 1) {
                    Check check = Check.find(args[1]);
                    if (check == null) {
                        tell(sender, "未知检测项，可用 /sac checks 查看");
                        return true;
                    }
                    Ledger.Rule rule = cfg.rules.get(check);
                    tell(sender, "§b" + check + " §f" + check.description);
                    tell(sender, "启用=" + rule.enabled + " " + (check.isCombat() ? "取消攻击=" : "拉回/拦截=") + rule.setback + " 触发VL=" + rule.setbackVl + " 指令档位=" + (rule.commands.isEmpty() ? "无" : rule.commands.keySet().toString()));
                    return true;
                }
                for (Check.Kind kind : Check.Kind.values()) {
                    StringBuilder list = new StringBuilder("§3" + kind.name() + " ");
                    for (Check check : Check.values()) {
                        if (check.kind == kind) {
                            list.append(cfg.rules.get(check).enabled ? "§a" : "§8").append(check).append(" ");
                        }
                    }
                    tell(sender, list.toString());
                }
                tell(sender, "/sac checks FlyA 查看单项说明，或 /sac gui 打开图形界面");
                return true;
            case "reload":
                if (!isAdmin(sender)) {
                    return deny(sender);
                }
                try {
                    plugin.reloadSettings();
                    tell(sender, "§a配置已重载，已启用 " + plugin.enabledCount() + " 项检测");
                } catch (Exception ex) {
                    tell(sender, "§c配置无效，继续使用原配置。" + ex.getMessage());
                }
                return true;
            case "info":
            case "reach":
            case "logs":
            case "reset":
            case "bot":
                if ((sub.equals("reset") || sub.equals("bot")) && !isAdmin(sender)) {
                    return deny(sender);
                }
                Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player ? (Player) sender : null);
                PlayerData targetData = target == null ? null : plugin.sessions.get(target.getUniqueId());
                if (targetData == null) {
                    tell(sender, "请指定在线玩家 /sac " + sub + " <玩家>");
                    return true;
                }
                if (sub.equals("reset")) {
                    plugin.track(target);
                    tell(sender, "已清空 " + target.getName() + " 的本次检测记录");
                } else if (sub.equals("bot")) {
                    boolean spawned = targetData.killAuraBot.forceSpawn(Time.now());
                    tell(sender, spawned ? "§a已对 " + target.getName() + " 释放假人检测 (3.5s)" : "§c无法对该玩家释放假人");
                } else if (sub.equals("reach")) {
                    tell(sender, target.getName() + " | " + targetData.combat.describe());
                } else if (sub.equals("logs")) {
                    if (targetData.history.isEmpty()) {
                        tell(sender, "本次在线没有预警记录");
                    }
                    Iterator<String> iterator = targetData.history.descendingIterator();
                    for (int i = 0; i < 10 && iterator.hasNext(); i++) {
                        tell(sender, iterator.next());
                    }
                } else {
                    long now = Time.now();
                    tell(sender, target.getName() + " | " + targetData.client.describe() + " | " + targetData.ping + "ms | " + (targetData.ready(now) ? "采样中" : "暂停或豁免") + " | 数据包 " + targetData.packets);
                    StringBuilder activeLevels = new StringBuilder();
                    for (Check check : Check.values()) {
                        int vl = targetData.violations.level(check, now, cfg.decayMs);
                        if (vl > 0) {
                            activeLevels.append(check).append("=").append(vl).append(" ");
                        }
                    }
                    tell(sender, activeLevels.length() == 0 ? "无活跃违规" : activeLevels.toString());
                }
                return true;
            default:
                tell(sender, "/sac §bgui §7| status | alerts | checks [检测项]");
                tell(sender, "/sac info [玩家] | reach [玩家] | logs [玩家]");
                if (isAdmin(sender)) {
                    tell(sender, "/sac reload | reset <玩家> | bot <玩家>");
                }
                return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(BASIC_SUBCOMMANDS);
            if (isAdmin(sender)) {
                completions.add("reload");
                completions.add("reset");
                completions.add("bot");
            }
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("checks")) {
                for (Check check : Check.values()) {
                    completions.add(check.name());
                }
            } else if (Arrays.asList("info", "reach", "reset", "logs", "bot").contains(args[0].toLowerCase(Locale.ROOT))) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (!(sender instanceof Player) || ((Player) sender).canSee(online)) {
                        completions.add(online.getName());
                    }
                }
            }
        }
        if (args.length > 0) {
            String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
            completions.removeIf(item -> !item.toLowerCase(Locale.ROOT).startsWith(prefix));
        }
        return completions;
    }
}
