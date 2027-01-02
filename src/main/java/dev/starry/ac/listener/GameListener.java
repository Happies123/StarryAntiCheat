package dev.starry.ac.listener;
import dev.starry.ac.StarryPlugin;
import dev.starry.ac.checks.combat.killaura.KillAuraB;
import dev.starry.ac.core.Time;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
public final class GameListener implements Listener {
    private final StarryPlugin plugin;
    public GameListener(StarryPlugin plugin) {
        this.plugin = plugin;
    }
    private PlayerData activePlayer(Player player) {
        PlayerData data = plugin.sessions.get(player.getUniqueId());
        return data != null && data.ready(Time.now()) ? data : null;
    }
    private void resetPlayer(Player player, int delayMs) {
        PlayerData data = plugin.sessions.get(player.getUniqueId());
        if (data != null) {
            data.reset(Time.now(), delayMs);
        }
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.track(event.getPlayer());
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.untrack(event.getPlayer());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerData data = plugin.sessions.get(event.getPlayer().getUniqueId());
        if (data != null && data.consumeInternalSetback(Time.now())) {
            return;
        }
        resetPlayer(event.getPlayer(), 850);
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        resetPlayer(event.getPlayer(), 1500);
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        resetPlayer(event.getPlayer(), 1500);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        resetPlayer(event.getPlayer(), 1000);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null) {
            data.velocity(event.getVelocity(), Time.now());
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player) || !(event.getEntity() instanceof LivingEntity)) {
            return;
        }
        PlayerData attackerData = activePlayer((Player) event.getDamager());
        LivingEntity victim = (LivingEntity) event.getEntity();
        if (attackerData == null || victim.getWorld() != attackerData.player.getWorld() || plugin.api.special(attackerData.player) || victim.isInsideVehicle()) {
            return;
        }
        PlayerData targetPlayerData = victim instanceof Player ? plugin.sessions.get(victim.getUniqueId()) : null;
        long now = Time.now();
        boolean cancelReach = attackerData.combat.preventDamage(victim, targetPlayerData, now);
        boolean cancelWall = KillAuraB.check(attackerData, victim);
        if (cancelReach | cancelWall) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null && data.actions.place(data, event.getBlockPlaced(), event.getBlockAgainst(), Time.now())) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null) {
            data.actions.dig(data, event.getBlock(), event.getItemInHand(), event.getInstaBreak(), Time.now());
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null && data.actions.broken(data, event.getBlock(), Time.now())) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (plugin.gui != null && plugin.gui.handleClick(event)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player) || event.getRawSlot() < 0) {
            return;
        }
        PlayerData data = activePlayer((Player) event.getWhoClicked());
        if (data != null && data.actions.click(data, event.isShiftClick(), Time.now())) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getItem() == null || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null) {
            data.actions.startUse(event.getPlayer(), event.getItem().getType(), Time.now());
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeldSlotChange(PlayerItemHeldEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null) {
            data.motion.onSlotChange();
            data.actions.stopUse();
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        PlayerData data = activePlayer(event.getPlayer());
        if (data != null && data.actions.consume(data, event.getItem().getType(), Time.now())) {
            event.setCancelled(true);
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player) || event.getBow() == null || event.getBow().getType() != Material.BOW) {
            return;
        }
        PlayerData data = activePlayer((Player) event.getEntity());
        if (data != null && data.actions.shoot(data, event.getForce(), Time.now())) {
            event.setCancelled(true);
        }
    }
}
