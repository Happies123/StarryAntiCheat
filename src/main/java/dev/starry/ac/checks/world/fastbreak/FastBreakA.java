package dev.starry.ac.checks.world.fastbreak;

import dev.starry.ac.checks.api.Category;
import dev.starry.ac.checks.api.CheckInfo;
import dev.starry.ac.checks.api.PacketCheck;
import dev.starry.ac.checks.api.SubCategory;
import dev.starry.ac.checks.api.Check;
import dev.starry.ac.playerdata.PlayerData;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
@CheckInfo(name = "FastBreak (A)", desc = "方块挖掘耗时过短检测", category = Category.WORLD, subCategory = SubCategory.FASTBREAK)
public final class FastBreakA extends PacketCheck {
    public FastBreakA(PlayerData data) {
        super(data, Check.FastBreakA);
    }

    private long digStartTime;
    private Block targetBlock;
    private double minBreakDurationMs;
    public void reset() {
        targetBlock = null;
    }
    public void dig(PlayerData playerData, Block block, ItemStack tool, boolean instantBreak, long now) {
        targetBlock = instantBreak ? null : block;
        digStartTime = now;
        minBreakDurationMs = 0.0;
        if (instantBreak) {
            return;
        }
        double breakProgress = playerData.plugin.api.breakProgress(block, playerData.player);
        if (breakProgress > 0.0) {
            minBreakDurationMs = Math.max(0.0, Math.ceil(1.0 / breakProgress) - 1.0) * 50.0;
        }
        else {
            minBreakDurationMs = legacyMinBreakMs(playerData.player, block, tool);
        }
    }
    private static double legacyMinBreakMs(Player player, Block block, ItemStack tool) {
        if (tool != null && !tool.getEnchantments().isEmpty()) {
            return 0.0;
        }
        for (PotionEffect effect : player.getActivePotionEffects()) {
            String effectName = effect.getType().getName();
            if (effectName.equals("FAST_DIGGING") || effectName.equals("HASTE") || effectName.equals("CONDUIT_POWER")) {
                return 0.0;
            }
        }
        String blockName = block.getType().name();
        if (blockName.equals("OBSIDIAN")) {
            return 6500.0;
        }
        boolean emptyHand = tool == null || tool.getType() == Material.AIR;
        if (blockName.equals("STONE") || blockName.equals("COBBLESTONE")) {
            return emptyHand ? 3300.0 : 140.0;
        }
        if (blockName.equals("LOG") || blockName.endsWith("_LOG")) {
            return emptyHand ? 2400.0 : 150.0;
        }
        return 0.0;
    }
    public boolean check(PlayerData playerData, Block brokenBlock, long now) {
        boolean sameBlock = brokenBlock.equals(targetBlock);
        reset();
        if (!sameBlock || minBreakDurationMs <= 0.0) {
            return false;
        }
        double progress = playerData.plugin.api.breakProgress(brokenBlock, playerData.player);
        if (progress > 0.0) {
            minBreakDurationMs = Math.min(minBreakDurationMs, Math.max(0.0, Math.ceil(1.0 / progress) - 1.0) * 50.0);
        }
        double minAllowedMs = Math.min(12000.0, minBreakDurationMs) * 0.70 - 100.0 - playerData.ping * 0.5;
        if (minAllowedMs <= 0.0 || playerData.plugin.api.attribute(playerData.player, "BLOCK_BREAK_SPEED", 1.0) > 1.0) {
            return false;
        }
        return report(now - digStartTime < minAllowedMs, now - digStartTime, minAllowedMs);
    }
}
