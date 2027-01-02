package dev.starry.ac.playerdata.tracker;

import dev.starry.ac.checks.player.fastbow.FastBowA;
import dev.starry.ac.checks.player.fastuse.FastUseA;
import dev.starry.ac.checks.player.inventory.InventoryA;
import dev.starry.ac.checks.player.inventory.InventoryB;
import dev.starry.ac.checks.world.blockreach.BlockReachA;
import dev.starry.ac.checks.world.blockreach.BlockReachB;
import dev.starry.ac.checks.world.fastbreak.FastBreakA;
import dev.starry.ac.checks.world.fastplace.FastPlaceA;
import dev.starry.ac.checks.world.nuker.NukerA;
import dev.starry.ac.checks.world.scaffold.*;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.world.Terrain;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ActionTracker {
    private final FastPlaceA fastPlaceA;
    private final ScaffoldB scaffoldB;
    private final ScaffoldC scaffoldC;
    private final ScaffoldD scaffoldD;
    private final ScaffoldE scaffoldE;
    private final ScaffoldF scaffoldF;
    private final ScaffoldG scaffoldG;
    private final ScaffoldH scaffoldH;
    private final NukerA nukerA;
    private final FastBreakA fastBreakA;
    private final InventoryA inventoryA;
    private final InventoryB inventoryB;

    public ActionTracker(PlayerData data) {
        this.fastPlaceA = new FastPlaceA(data);
        this.scaffoldB = new ScaffoldB(data);
        this.scaffoldC = new ScaffoldC(data);
        this.scaffoldD = new ScaffoldD(data);
        this.scaffoldE = new ScaffoldE(data);
        this.scaffoldF = new ScaffoldF(data);
        this.scaffoldG = new ScaffoldG(data);
        this.scaffoldH = new ScaffoldH(data);
        this.nukerA = new NukerA(data);
        this.fastBreakA = new FastBreakA(data);
        this.inventoryA = new InventoryA(data);
        this.inventoryB = new InventoryB(data);
    }

    private long itemUseStartTime = -1L;
    private String activeItemName;
    private boolean continuousUseItem;
    private boolean requiresHunger;

    public void reset() {
        fastPlaceA.reset();
        scaffoldB.reset();
        scaffoldC.reset();
        scaffoldD.reset();
        scaffoldE.reset();
        scaffoldF.reset();
        scaffoldG.reset();
        scaffoldH.reset();
        nukerA.reset();
        fastBreakA.reset();
        inventoryA.reset();
        inventoryB.reset();
        stopUse();
    }

    private static Box blockBox(Block block) {
        return Box.block(block.getX(), block.getY(), block.getZ());
    }

    private static double blockInteractionRange(PlayerData playerData) {
        return playerData.plugin.api.attribute(playerData.player, "BLOCK_INTERACTION_RANGE", 4.5)
                + playerData.plugin.settings.limits.blockMargin;
    }

    public boolean onRotation(float yaw, float pitch, long now, PlayerData playerData) {
        return scaffoldC.onRotation(yaw, pitch, now);
    }

    public boolean onPacketPlacement(int faceId, float cx, float cy, float cz, long now) {
        return scaffoldH.onPacketPlacement(faceId, cx, cy, cz, now);
    }

    public void onSneakStart(long now) {
        scaffoldH.onSneakStart(now);
    }

    public boolean onSneakStop(long now) {
        return scaffoldH.onSneakStop(now);
    }

    public boolean place(PlayerData playerData, Block placedBlock, Block againstBlock, long now) {
        Location eyeLocation = playerData.player.getEyeLocation();
        Point eyePosition = Terrain.point(eyeLocation);
        Box againstBox = blockBox(againstBlock);
        double maxRange = blockInteractionRange(playerData);
        boolean cancel = BlockReachA.check(eyePosition, againstBox, maxRange, playerData);
        cancel |= fastPlaceA.check(now, playerData.plugin.settings.limits.placeRate);

        Point feet = Terrain.point(playerData.player.getLocation());
        BlockFace clickedFace = againstBlock.getFace(placedBlock);
        boolean placedUnderFeet = placedBlock.getY() + 1 <= feet.y + 0.25
                && placedBlock.getY() + 1 >= feet.y - 1.25
                && Math.abs(feet.x - placedBlock.getX() - 0.5) < 1.8
                && Math.abs(feet.z - placedBlock.getZ() - 0.5) < 1.8;
        boolean belowEyes = placedBlock.getY() + 1 <= eyePosition.y;

        if (placedUnderFeet) {
            cancel |= ScaffoldA.check(againstBox, eyePosition, Terrain.direction(eyeLocation),
                    playerData.previousLookDirection(now), maxRange, clickedFace, belowEyes, playerData);
            cancel |= scaffoldB.check(clickedFace, true, playerData.motion.lastDeltaXZ(),
                    playerData.lastMoveLookAngleDeg(), playerData.isSneaking(),
                    playerData.motion.lastSpeedScale(), now);
            scaffoldC.onBridgePlace(eyeLocation.getYaw(), eyeLocation.getPitch(),
                    playerData.previousYaw(), playerData.previousPitch(), now);
            cancel |= scaffoldE.check(eyeLocation.getYaw(), eyeLocation.getPitch(), now);
            cancel |= scaffoldF.check(placedBlock.getX(), placedBlock.getY(), placedBlock.getZ(), now);
            cancel |= scaffoldG.check(placedBlock.getY(), clickedFace, eyeLocation.getPitch(),
                    playerData.motion.lastDeltaXZ(), playerData.isSneaking(),
                    playerData.player.isOnGround(), playerData.motion.lastSpeedScale(), now);
            cancel |= scaffoldH.checkBridgePlace(clickedFace, againstBlock.getType().isOccluding(),
                    playerData.isSneaking(), now);
        } else {
            scaffoldB.reset();
            scaffoldG.reset();
        scaffoldH.reset();
        }
        cancel |= scaffoldD.check(placedBlock.getX(), placedBlock.getY(), placedBlock.getZ(),
                clickedFace, playerData.motion.lastJumpVelocity(), now);
        return cancel;
    }

    public void dig(PlayerData playerData, Block block, ItemStack tool, boolean instantBreak, long now) {
        fastBreakA.dig(playerData, block, tool, instantBreak, now);
    }

    public boolean broken(PlayerData playerData, Block block, long now) {
        boolean cancel = BlockReachB.check(Terrain.point(playerData.player.getEyeLocation()),
                blockBox(block), blockInteractionRange(playerData), playerData);
        cancel |= nukerA.check(now, playerData.plugin.settings.limits.breakRate);
        cancel |= fastBreakA.check(playerData, block, now);
        return cancel;
    }

    public boolean click(PlayerData playerData, boolean isShiftClick, long now) {
        boolean cancel = inventoryA.check(now, playerData.plugin.settings.limits.inventoryRate);
        return cancel | inventoryB.check(isShiftClick, now);
    }

    private static boolean isAlwaysConsumable(String name) {
        return name.equals("GOLDEN_APPLE")
                || name.equals("ENCHANTED_GOLDEN_APPLE")
                || name.equals("CHORUS_FRUIT")
                || name.equals("POTION")
                || name.equals("MILK_BUCKET")
                || name.equals("HONEY_BOTTLE")
                || name.equals("SUSPICIOUS_STEW")
                || name.equals("OMINOUS_BOTTLE");
    }

    public void startUse(Player player, Material material, long now) {
        if (material == null) {
            return;
        }
        String name = material.name();
        boolean isContinuous = name.equals("BOW") || name.equals("SHIELD") || name.equals("TRIDENT")
                || name.equals("SPYGLASS") || name.equals("CROSSBOW") || name.endsWith("_SWORD");
        boolean alwaysConsumable = isAlwaysConsumable(name);
        boolean regularFood = material.isEdible() && !alwaysConsumable;
        if (!isContinuous && !alwaysConsumable && !regularFood) {
            return;
        }

        if (regularFood && player != null && player.getFoodLevel() >= 20) {
            return;
        }
        if (name.equals(activeItemName) && now - itemUseStartTime < 250L) {
            return;
        }
        activeItemName = name;
        itemUseStartTime = now;
        continuousUseItem = isContinuous;
        requiresHunger = regularFood;
    }

    public void stopUse() {
        activeItemName = null;
        itemUseStartTime = -1L;
        continuousUseItem = false;
        requiresHunger = false;
    }

    public boolean isUsingItem(Player player, long now) {
        if (itemUseStartTime < 0L || now < itemUseStartTime) {
            return false;
        }
        if (requiresHunger && player != null && player.getFoodLevel() >= 20) {
            stopUse();
            return false;
        }
        return continuousUseItem || (now - itemUseStartTime <= 2200L);
    }

    public boolean consume(PlayerData playerData, Material material, long now) {
        if (!material.name().equals(activeItemName) || itemUseStartTime < 0L) {
            return false;
        }
        boolean cancel = FastUseA.check(activeItemName, now - itemUseStartTime, playerData.ping, playerData);
        stopUse();
        return cancel;
    }

    public boolean shoot(PlayerData playerData, float force, long now) {
        if (!"BOW".equals(activeItemName) || itemUseStartTime < 0L) {
            return false;
        }
        boolean cancel = FastBowA.check(force, now - itemUseStartTime, playerData.ping, playerData);
        stopUse();
        return cancel;
    }
}
