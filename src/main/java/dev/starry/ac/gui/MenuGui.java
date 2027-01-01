package dev.starry.ac.gui;

import dev.starry.ac.StarryPlugin;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.config.Settings;
import dev.starry.ac.core.Time;
import dev.starry.ac.playerdata.Ledger;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public final class MenuGui {
    public enum PageType {
        MAIN, CHECKS, PLAYERS
    }

    public enum Category {
        ALL("全部检测"),
        MOVE("移动检测"),
        COMBAT("战斗与自瞄"),
        PACKET("协议与数据包"),
        WORLD("方块与物品");

        public final String title;

        Category(String title) {
            this.title = title;
        }
    }

    public static final class MenuHolder implements InventoryHolder {
        public final PageType type;
        public final Category category;
        public final int page;
        public final Map<Integer, Check> checkSlots = new HashMap<>();
        public final Map<Integer, UUID> playerSlots = new HashMap<>();

        public MenuHolder(PageType type, Category category, int page) {
            this.type = type;
            this.category = category;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private final StarryPlugin plugin;

    public MenuGui(StarryPlugin plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player viewer) {
        MenuHolder holder = new MenuHolder(PageType.MAIN, Category.ALL, 0);
        Inventory inv = Bukkit.createInventory(holder, 27, "§3§lStarry§b§lAC §8| §f控制面板");
        fillBorder(inv, 27);

        Settings cfg = plugin.settings;
        boolean muted = plugin.muted.contains(viewer.getUniqueId());
        boolean lagging = Time.now() < plugin.lagUntil;

        inv.setItem(10, item(Material.NETHER_STAR, "§b✦ 运行状态总览", Arrays.asList(
                "§7版本: §f" + plugin.getDescription().getVersion(),
                "§7架构: §f" + (plugin.scheduler.isFolia() ? "Folia" : "Spigot/Paper") + " §8| §f" + plugin.api.status(),
                "§7启用检测: §a" + plugin.enabledCount() + "§8/§f" + Check.values().length,
                "§7在线采样: §f" + plugin.sessions.size() + " 人",
                "§7平均耗时: §f" + String.format(Locale.ROOT, "%.1f ms/tick", plugin.tickMs),
                "§7采样状态: " + (lagging ? "§e卡顿保护中" : "§a正常"),
                "§7配置文件: §d" + plugin.configName()
        )));

        inv.setItem(11, item(Material.DIAMOND_SWORD, "§b⚔ 检测项开关管理", Arrays.asList(
                "§7按分类查看并实时开关所有检测项",
                "§7含新增: §bAimF-I §7(OpenMyau/LiquidBounce)",
                "§7与 §bVelocityA/C §7(80% 减击退检测)",
                "",
                "§e▸ 点击进入检测管理"
        )));

        inv.setItem(13, item(muted ? Material.REDSTONE : Material.EMERALD,
                muted ? "§c✖ 实时预警: 已关闭" : "§a✔ 实时预警: 已开启",
                Arrays.asList(
                        "§7控制你当前是否接收反作弊预警消息",
                        "§7权限要求: §fstarryac.alerts",
                        "",
                        "§e▸ 点击切换预警状态"
                )));

        inv.setItem(14, item(Material.COMPASS, "§b◎ 在线玩家监控", Arrays.asList(
                "§7查看所有在线玩家的延迟、版本与活跃 VL",
                "§7支持快捷查看预警记录或重置玩家数据",
                "",
                "§e▸ 点击打开玩家列表"
        )));

        inv.setItem(15, item(Material.ANVIL,
                cfg.monitor ? "§e⚑ 当前模式: 只告警 (Monitor)" : "§a⚑ 当前模式: 按项处置 (Enforce)",
                Arrays.asList(
                        "§7只告警模式不会拉回或取消攻击",
                        "§7按项处置模式将按各检测项 mitigate 生效",
                        "§7权限要求: §fstarryac.admin",
                        "",
                        "§e▸ 点击切换运行模式"
                )));

        inv.setItem(16, item(Material.BOOK, "§d↻ 重载配置文件", Arrays.asList(
                "§7重新读取 §f" + plugin.configName(),
                "§7并重置所有在线玩家的采样缓冲",
                "§7权限要求: §fstarryac.admin",
                "",
                "§e▸ 点击立即重载"
        )));

        viewer.openInventory(inv);
    }

    public void openChecks(Player viewer, Category category, int page) {
        List<Check> filtered = filterChecks(category);
        int perPage = 36;
        int maxPage = Math.max(0, (filtered.size() - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, maxPage));

        MenuHolder holder = new MenuHolder(PageType.CHECKS, category, safePage);
        Inventory inv = Bukkit.createInventory(holder, 54,
                "§3§lStarry§b§lAC §8| §f" + category.title + " §8(" + (safePage + 1) + "/" + (maxPage + 1) + ")");

        Settings cfg = plugin.settings;
        int start = safePage * perPage;
        for (int i = 0; i < perPage && start + i < filtered.size(); i++) {
            Check check = filtered.get(start + i);
            Ledger.Rule rule = cfg.rules.get(check);
            holder.checkSlots.put(i, check);

            Material icon = rule.enabled ? Material.EMERALD_BLOCK : Material.REDSTONE_BLOCK;
            String title = (rule.enabled ? "§a✔ " : "§c✖ ") + "§f" + check.name();
            List<String> lore = new ArrayList<>();
            lore.add("§7类型: §b" + check.kind.name());
            lore.add("§7说明: §f" + check.description);
            lore.add("");
            lore.add("§7启用状态: " + (rule.enabled ? "§a已启用" : "§c已禁用"));
            lore.add("§7触发缓冲: §f" + rule.buffer);
            lore.add("§7拉回/干预: " + (check.kind == Check.Kind.PACKET
                    ? "§8不支持 (仅告警)"
                    : (rule.mitigate ? "§a开启" : "§7关闭")));
            lore.add("§7处罚 VL: §f" + (rule.punishVl <= 0 ? "不自动处罚" : rule.punishVl));
            lore.add("");
            if (viewer.hasPermission("starryac.admin")) {
                lore.add("§e▸ 左键: 切换启用/禁用");
                if (check.kind != Check.Kind.PACKET) {
                    lore.add("§e▸ 右键: 切换干预/拉回");
                }
            } else {
                lore.add("§8需要 starryac.admin 权限才可修改");
            }
            inv.setItem(i, item(icon, title, lore));
        }

        ItemStack sep = glassPane();
        for (int s = 36; s < 45; s++) {
            inv.setItem(s, sep);
        }
        inv.setItem(45, item(Material.ARROW, "§f← 返回主菜单", Collections.singletonList("§7回到 StarryAC 控制面板")));
        inv.setItem(46, categoryItem(Category.ALL, category, Material.NETHER_STAR));
        inv.setItem(47, categoryItem(Category.MOVE, category, Material.FEATHER));
        inv.setItem(48, categoryItem(Category.COMBAT, category, Material.IRON_SWORD));
        inv.setItem(49, categoryItem(Category.PACKET, category, Material.REDSTONE));
        inv.setItem(50, categoryItem(Category.WORLD, category, Material.CHEST));

        if (safePage > 0) {
            inv.setItem(52, item(Material.PAPER, "§b◀ 上一页", Collections.singletonList("§7第 " + safePage + " 页")));
        }
        if (safePage < maxPage) {
            inv.setItem(53, item(Material.PAPER, "§b▶ 下一页", Collections.singletonList("§7第 " + (safePage + 2) + " 页")));
        }

        viewer.openInventory(inv);
    }

    public void openPlayers(Player viewer, int page) {
        List<PlayerData> list = new ArrayList<>(plugin.sessions.values());
        int perPage = 45;
        int maxPage = Math.max(0, (list.size() - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, maxPage));

        MenuHolder holder = new MenuHolder(PageType.PLAYERS, Category.ALL, safePage);
        Inventory inv = Bukkit.createInventory(holder, 54,
                "§3§lStarry§b§lAC §8| §f在线玩家 §8(" + (safePage + 1) + "/" + (maxPage + 1) + ")");

        long now = Time.now();
        Settings cfg = plugin.settings;
        int start = safePage * perPage;
        for (int i = 0; i < perPage && start + i < list.size(); i++) {
            PlayerData data = list.get(start + i);
            holder.playerSlots.put(i, data.player.getUniqueId());

            int totalVl = 0;
            StringBuilder active = new StringBuilder();
            for (Check c : Check.values()) {
                int vl = data.violations.level(c, now, cfg.decayMs);
                if (vl > 0) {
                    totalVl += vl;
                    if (active.length() > 0) {
                        active.append("§8, ");
                    }
                    active.append("§b").append(c.name()).append("§7=").append(vl >= 8 ? "§c" : "§e").append(vl);
                }
            }

            Material icon = totalVl > 0 ? Material.REDSTONE : Material.NAME_TAG;
            List<String> lore = new ArrayList<>();
            lore.add("§7客户端: §d" + data.client.describe());
            lore.add("§7延迟: §3" + data.ping + "ms §8| §7数据包: §f" + data.packets);
            lore.add("§7状态: " + (data.ready(now) ? "§a采样中" : "§e暂停/豁免"));
            lore.add("§7活跃违规: " + (active.length() == 0 ? "§a无" : active.toString()));
            lore.add("");
            lore.add("§e▸ 左键: 在聊天栏查看最近预警记录");
            if (viewer.hasPermission("starryac.admin")) {
                lore.add("§e▸ 右键: 重置该玩家检测数据");
            }
            inv.setItem(i, item(icon, "§f" + data.player.getName(), lore));
        }

        inv.setItem(45, item(Material.ARROW, "§f← 返回主菜单", Collections.singletonList("§7回到 StarryAC 控制面板")));
        inv.setItem(49, item(Material.COMPASS, "§b↻ 刷新列表", Collections.singletonList("§7当前在线: " + list.size() + " 人")));
        if (safePage > 0) {
            inv.setItem(52, item(Material.PAPER, "§b◀ 上一页", Collections.singletonList("§7第 " + safePage + " 页")));
        }
        if (safePage < maxPage) {
            inv.setItem(53, item(Material.PAPER, "§b▶ 下一页", Collections.singletonList("§7第 " + (safePage + 2) + " 页")));
        }

        viewer.openInventory(inv);
    }

    public boolean handleClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder)) {
            return false;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) {
            return true;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return true;
        }

        Player viewer = (Player) event.getWhoClicked();
        MenuHolder holder = (MenuHolder) event.getInventory().getHolder();
        ClickType click = event.getClick();

        switch (holder.type) {
            case MAIN:
                handleMainClick(viewer, slot);
                break;
            case CHECKS:
                handleChecksClick(viewer, holder, slot, click);
                break;
            case PLAYERS:
                handlePlayersClick(viewer, holder, slot, click);
                break;
        }
        return true;
    }

    private void handleMainClick(Player viewer, int slot) {
        switch (slot) {
            case 11:
                openChecks(viewer, Category.ALL, 0);
                break;
            case 13:
                if (!viewer.hasPermission("starryac.alerts")) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§c权限不足 (需要 starryac.alerts)");
                    return;
                }
                if (plugin.muted.remove(viewer.getUniqueId())) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§a已开启实时预警接收");
                } else {
                    plugin.muted.add(viewer.getUniqueId());
                    viewer.sendMessage(StarryPlugin.PREFIX + "§7已关闭本次在线期间的预警接收");
                }
                openMain(viewer);
                break;
            case 14:
                openPlayers(viewer, 0);
                break;
            case 15:
                if (!viewer.hasPermission("starryac.admin")) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§c权限不足 (需要 starryac.admin)");
                    return;
                }
                try {
                    boolean nowMonitor = plugin.toggleMonitorMode();
                    viewer.sendMessage(StarryPlugin.PREFIX + "§a已切换为 " + (nowMonitor ? "§e只告警模式" : "§b按项处置模式"));
                } catch (Exception ex) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§c保存配置失败: " + ex.getMessage());
                }
                openMain(viewer);
                break;
            case 16:
                if (!viewer.hasPermission("starryac.admin")) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§c权限不足 (需要 starryac.admin)");
                    return;
                }
                try {
                    plugin.reloadSettings();
                    viewer.sendMessage(StarryPlugin.PREFIX + "§a配置已重载，已启用 " + plugin.enabledCount() + " 项检测");
                } catch (Exception ex) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§c重载失败: " + ex.getMessage());
                }
                openMain(viewer);
                break;
            default:
                break;
        }
    }

    private void handleChecksClick(Player viewer, MenuHolder holder, int slot, ClickType click) {
        if (slot == 45) {
            openMain(viewer);
            return;
        }
        if (slot == 46) { openChecks(viewer, Category.ALL, 0); return; }
        if (slot == 47) { openChecks(viewer, Category.MOVE, 0); return; }
        if (slot == 48) { openChecks(viewer, Category.COMBAT, 0); return; }
        if (slot == 49) { openChecks(viewer, Category.PACKET, 0); return; }
        if (slot == 50) { openChecks(viewer, Category.WORLD, 0); return; }
        if (slot == 52 && holder.page > 0) { openChecks(viewer, holder.category, holder.page - 1); return; }
        if (slot == 53) { openChecks(viewer, holder.category, holder.page + 1); return; }

        Check check = holder.checkSlots.get(slot);
        if (check == null) {
            return;
        }
        if (!viewer.hasPermission("starryac.admin")) {
            viewer.sendMessage(StarryPlugin.PREFIX + "§c权限不足 (需要 starryac.admin)");
            return;
        }
        try {
            if (click.isRightClick()) {
                if (check.kind == Check.Kind.PACKET) {
                    viewer.sendMessage(StarryPlugin.PREFIX + "§7" + check.name() + " 为数据包检测，仅支持预警和处罚命令");
                    return;
                }
                boolean nowMitigate = plugin.toggleCheckMitigate(check);
                viewer.sendMessage(StarryPlugin.PREFIX + "§b" + check.name() + " §7干预已" + (nowMitigate ? "§a开启" : "§c关闭"));
            } else {
                boolean nowEnabled = plugin.toggleCheckEnabled(check);
                viewer.sendMessage(StarryPlugin.PREFIX + "§b" + check.name() + " §7已" + (nowEnabled ? "§a启用" : "§c禁用"));
            }
        } catch (Exception ex) {
            viewer.sendMessage(StarryPlugin.PREFIX + "§c更新配置失败: " + ex.getMessage());
        }
        openChecks(viewer, holder.category, holder.page);
    }

    private void handlePlayersClick(Player viewer, MenuHolder holder, int slot, ClickType click) {
        if (slot == 45) {
            openMain(viewer);
            return;
        }
        if (slot == 49) {
            openPlayers(viewer, holder.page);
            return;
        }
        if (slot == 52 && holder.page > 0) {
            openPlayers(viewer, holder.page - 1);
            return;
        }
        if (slot == 53) {
            openPlayers(viewer, holder.page + 1);
            return;
        }

        UUID targetId = holder.playerSlots.get(slot);
        if (targetId == null) {
            return;
        }
        PlayerData data = plugin.sessions.get(targetId);
        if (data == null) {
            openPlayers(viewer, holder.page);
            return;
        }

        if (click.isRightClick()) {
            if (!viewer.hasPermission("starryac.admin")) {
                viewer.sendMessage(StarryPlugin.PREFIX + "§c权限不足 (需要 starryac.admin)");
                return;
            }
            plugin.track(data.player);
            viewer.sendMessage(StarryPlugin.PREFIX + "§a已重置 §f" + data.player.getName() + " §a的检测记录");
            openPlayers(viewer, holder.page);
        } else {
            viewer.closeInventory();
            viewer.sendMessage(StarryPlugin.PREFIX + "§f" + data.player.getName() + " §7近期预警记录:");
            if (data.history.isEmpty()) {
                viewer.sendMessage(StarryPlugin.PREFIX + "§8暂无预警记录");
            } else {
                Iterator<String> it = data.history.descendingIterator();
                for (int i = 0; i < 8 && it.hasNext(); i++) {
                    viewer.sendMessage(" §8• §7" + it.next());
                }
            }
        }
    }

    private static List<Check> filterChecks(Category category) {
        List<Check> list = new ArrayList<>();
        for (Check c : Check.values()) {
            if (matchesCategory(c, category)) {
                list.add(c);
            }
        }
        return list;
    }

    private static boolean matchesCategory(Check c, Category category) {
        if (category == Category.ALL) {
            return true;
        }
        String name = c.name();
        switch (category) {
            case MOVE:
                return c.kind == Check.Kind.MOVE;
            case COMBAT:
                return name.startsWith("Aim") || name.startsWith("KillAura") || name.startsWith("Reach")
                        || name.startsWith("HitBox") || name.startsWith("AutoClicker") || name.startsWith("NoSwing");
            case PACKET:
                return name.startsWith("Timer") || name.startsWith("BadPackets") || name.startsWith("PacketFlood");
            case WORLD:
                return name.startsWith("BlockReach") || name.startsWith("Fast") || name.startsWith("Scaffold")
                        || name.startsWith("Nuker") || name.startsWith("Inventory");
            default:
                return true;
        }
    }

    private static ItemStack categoryItem(Category target, Category active, Material mat) {
        boolean selected = target == active;
        return item(mat, (selected ? "§b§l▸ " : "§7") + target.title,
                Collections.singletonList(selected ? "§a当前选中分类" : "§e点击切换到此分类"));
    }

    private static void fillBorder(Inventory inv, int size) {
        ItemStack pane = glassPane();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) {
                inv.setItem(i, pane);
            }
        }
    }

    private static ItemStack glassPane() {
        Material mat = Material.matchMaterial("GRAY_STAINED_GLASS_PANE");
        if (mat == null) {
            mat = Material.matchMaterial("STAINED_GLASS_PANE");
        }
        if (mat == null) {
            mat = Material.GLASS;
        }
        ItemStack stack = mat.name().equals("STAINED_GLASS_PANE")
                ? new ItemStack(mat, 1, (short) 7)
                : new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
