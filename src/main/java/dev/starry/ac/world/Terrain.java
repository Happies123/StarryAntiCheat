package dev.starry.ac.world;
import dev.starry.ac.compat.Compatibility;
import dev.starry.ac.core.Box;
import dev.starry.ac.core.Point;
import dev.starry.ac.playerdata.tracker.MovementTracker;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.potion.PotionEffect;
import java.util.EnumMap;
import java.util.Map;
public final class Terrain {
    private static final int SOLID = 1;
    private static final int FULL = 2;
    private static final int WATER = 4;
    private static final int LADDER = 8;
    private static final int SPECIAL = 16;
    private static final Enchantment DEPTH_STRIDER_ENCH = Enchantment.getByName("DEPTH_STRIDER");
    private static final int TALL = 32;
    private static final Map<Material, Integer> MATERIAL_FLAGS = new EnumMap<>(Material.class);
    public static Point point(Location location) {
        return new Point(location.getX(), location.getY(), location.getZ());
    }
    public static Point direction(Location location) {
        return Point.direction(location.getYaw(), location.getPitch());
    }
     public static double[] entityDimensions(LivingEntity entity, Compatibility api) {
        if (entity instanceof Player) {
            double scale = Math.max(0.1, api.attribute(entity, "SCALE", 1.0));
            return new double[] {
                0.6 * scale, 1.8 * scale
            }
            ;
        }
        double[] exact = api.entityDimensions(entity);
        if (exact != null) {
            return exact;
        }
        double width = 0.6;
        double height = 1.8;
        if (entity instanceof Slime) {
            int size = Math.max(1, ((Slime) entity).getSize());
            double dimension = 0.51000005 * size;
            return new double[] {
                dimension, dimension
            }
            ;
        }
        switch (entity.getType().name()) {
            case "COW": case "MUSHROOM_COW": case "MOOSHROOM": width = 0.9;
            height = 1.4;
            break;
            case "PIG": width = 0.9;
            height = 0.9;
            break;
            case "SHEEP": case "GOAT": width = 0.9;
            height = 1.3;
            break;
            case "CHICKEN": width = 0.4;
            height = 0.7;
            break;
            case "RABBIT": width = 0.4;
            height = 0.5;
            break;
            case "WOLF": width = 0.6;
            height = 0.85;
            break;
            case "OCELOT": case "CAT": width = 0.6;
            height = 0.7;
            break;
            case "HORSE": case "DONKEY": case "MULE": case "SKELETON_HORSE": case "ZOMBIE_HORSE": width = 1.3965;
            height = 1.6;
            break;
            case "SPIDER": width = 1.4;
            height = 0.9;
            break;
            case "CAVE_SPIDER": width = 0.7;
            height = 0.5;
            break;
            case "IRON_GOLEM": width = 1.4;
            height = 2.7;
            break;
            case "ENDERMAN": width = 0.6;
            height = 2.9;
            break;
            case "CREEPER": width = 0.6;
            height = 1.7;
            break;
            case "SILVERFISH": case "ENDERMITE": width = 0.4;
            height = 0.3;
            break;
            case "BAT": width = 0.5;
            height = 0.9;
            break;
            case "SQUID": case "GLOW_SQUID": width = 0.8;
            height = 0.8;
            break;
            case "GHAST": width = 4.0;
            height = 4.0;
            break;
            case "GIANT": width = 3.6;
            height = 12.0;
            break;
            case "ENDER_DRAGON": width = 16.0;
            height = 8.0;
            break;
            case "WITHER": width = 0.9;
            height = 3.5;
            break;
            case "VILLAGER": case "ZOMBIE": case "SKELETON": case "BLAZE": case "WITCH": default: width = 0.6;
            height = 1.95;
            break;
        }
        if (entity instanceof Ageable && !((Ageable) entity).isAdult()) {
            width *= 0.5;
            height *= 0.5;
        }
        double scale = Math.max(0.1, api.attribute(entity, "SCALE", 1.0));
        return new double[] {
            width * scale, height * scale
        }
        ;
    }
    public static Box body(LivingEntity entity, Compatibility api) {
        Location location = entity.getLocation();
        double[] dims = entityDimensions(entity, api);
        double halfWidth = dims[0] * 0.5;
        double height = dims[1];
        return new Box( location.getX() - halfWidth, location.getY(), location.getZ() - halfWidth, location.getX() + halfWidth, location.getY() + height, location.getZ() + halfWidth );
    }
    private static int materialFlags(Material material) {
        Integer cached = MATERIAL_FLAGS.get(material);
        if (cached != null) {
            return cached;
        }
        int flags = 0;
        String name = material.name();
        if (material.isSolid()) {
            flags |= SOLID;
        }
        if (material.isSolid() && material.isOccluding() && !name.contains("LEAVES") && !name.contains("PISTON") && !name.contains("SLAB") && !name.contains("STAIRS")) {
            flags |= FULL;
        }
        if (name.equals("WATER") || name.equals("LAVA") || name.startsWith("STATIONARY_") || name.contains("BUBBLE_COLUMN") || name.contains("KELP") || name.contains("SEAGRASS")) {
            flags |= WATER;
        }
        if (name.equals("LADDER") || name.contains("VINE")) {
            flags |= LADDER;
        }
        if (name.equals("ICE") || name.endsWith("_ICE") || name.contains("SLIME") || name.contains("HONEY") || name.contains("PISTON") || name.contains("WEB") || name.contains("SCAFFOLDING") || name.contains("POWDER_SNOW") || name.contains("SOUL_") || name.equals("BED_BLOCK") || name.endsWith("_BED") || name.contains("BUBBLE_COLUMN") || name.contains("BERRY_BUSH") || name.contains("TRAPDOOR") || name.contains("TRAP_DOOR") || name.contains("LILY") || name.equals("SNOW") || name.contains("CARPET") || name.contains("DRIPLEAF")) {
            flags |= SPECIAL;
        }
        if (name.contains("FENCE") || name.equals("COBBLE_WALL") || name.endsWith("_WALL")) {
            flags |= TALL;
        }
        MATERIAL_FLAGS.put(material, flags);
        return flags;
    }
    public static int floor(double value) {
        return (int) Math.floor(value);
    }
    public static boolean loaded(World world, int blockX, int blockZ) {
        return world.isChunkLoaded(blockX >> 4, blockZ >> 4);
    }
    public static boolean inspect(World world, MovementTracker.Frame frame, int minHeight) {
        Point position = frame.position;
        int minX = floor(position.x - 0.301);
        int maxX = floor(position.x + 0.301);
        int minZ = floor(position.z - 0.301);
        int maxZ = floor(position.z + 0.301);
        int feetY = floor(position.y);
        int belowY = floor(position.y - 0.065);
        if (belowY < minHeight || feetY + 2 >= world.getMaxHeight()) {
            return false;
        }
        boolean liquidBelow = false;
        for (int x = minX;
        x <= maxX;
        x++) {
            for (int z = minZ;
            z <= maxZ;
            z++) {
                if (!loaded(world, x, z)) {
                    return false;
                }
                for (int y = Math.max(minHeight, belowY - 1);
                y <= floor(position.y + 1.86);
                y++) {
                    org.bukkit.block.Block block = world.getBlockAt(x, y, z);
                    int flags = materialFlags(block.getType());
                    if (flags == 0) {
                        continue;
                    }
                    if ((flags & SPECIAL) != 0 && y >= belowY) {
                        frame.special = true;
                    }
                    if ((flags & SOLID) != 0) {
                        if ((y == belowY && position.y - y >= 0.06) || ((flags & TALL) != 0 && position.y - y > 1.0 && position.y - y <= 1.56)) {
                            frame.serverGround = true;
                        }
                        if (y > position.y + 1.2) {
                            frame.ceiling = true;
                        }
                    }
                    if ((flags & WATER) != 0) {
                        if (y >= feetY) {
                            frame.liquid = true;
                            String bName = block.getType().name();
                            if (bName.contains("BUBBLE_COLUMN") || block.getData() > 0) {
                                frame.flowingWater = true;
                            }
                        }
                        else if (y == belowY) {
                            liquidBelow = true;
                        }
                    }
                    if (y >= feetY && (flags & LADDER) != 0) {
                        frame.climb = true;
                    }
                    if (x == floor(position.x) && z == floor(position.z) && y == floor(position.y + 0.91) && (flags & FULL) != 0) {
                        frame.inside = true;
                    }
                }
            }
        }
        frame.surface = liquidBelow && !frame.serverGround && !frame.liquid;
        if (frame.serverGround) {
            frame.nearGround = true;
        } else {
            int nMinX = floor(position.x - 0.35);
            int nMaxX = floor(position.x + 0.35);
            int nMinZ = floor(position.z - 0.35);
            int nMaxZ = floor(position.z + 0.35);
            int nLowY = Math.max(minHeight, floor(position.y - 0.35));
            int nHighY = Math.max(nLowY, feetY);
            outer:
            for (int x = nMinX; x <= nMaxX; x++) {
                for (int z = nMinZ; z <= nMaxZ; z++) {
                    if (!loaded(world, x, z)) {
                        continue;
                    }
                    for (int y = nLowY; y <= nHighY; y++) {
                        int flags = materialFlags(world.getBlockAt(x, y, z).getType());
                        if ((flags & SOLID) != 0) {
                            frame.nearGround = true;
                            break outer;
                        }
                    }
                }
            }
        }
        return true;
    }
    public static void physics(Player player, Compatibility api, MovementTracker.Frame frame) {
        double walkMultiplier = Math.max(1.0, Math.abs(player.getWalkSpeed()) / 0.2);
        frame.jumpVelocity = api.attribute(player, "JUMP_STRENGTH", 0.42);
        frame.stepHeight = api.attribute(player, "STEP_HEIGHT", 0.6);
        frame.gravity = api.attribute(player, "GRAVITY", 0.08);
        if (DEPTH_STRIDER_ENCH != null && player.getInventory() != null) {
            ItemStack boots = player.getInventory().getBoots();
            if (boots != null) {
                frame.depthStrider = Math.min(3, boots.getEnchantmentLevel(DEPTH_STRIDER_ENCH));
            }
        }
        for (PotionEffect effect : player.getActivePotionEffects()) {
            String effectName = effect.getType().getName();
            int level = effect.getAmplifier() + 1;
            if ("SPEED".equals(effectName)) {
                walkMultiplier *= 1.0 + 0.2 * level;
            }
            if ("JUMP".equals(effectName) || "JUMP_BOOST".equals(effectName)) {
                frame.jumpVelocity += 0.1 * level;
            }
            if ("LEVITATION".equals(effectName) || "SLOW_FALLING".equals(effectName) || "DOLPHINS_GRACE".equals(effectName)) {
                frame.special = true;
            }
        }
        double movementAttribute = api.attribute(player, "MOVEMENT_SPEED", 0.1);
        frame.speedFactor = Math.max(walkMultiplier, movementAttribute / (player.isSprinting() ? 0.13 : 0.1));
        if (frame.gravity <= 0.0 || Math.abs(api.attribute(player, "SCALE", 1.0) - 1.0) > 0.01) {
            frame.special = true;
        }
    }
    public static boolean clear(World world, Point point, int minHeight) {
        if (point.y < minHeight || point.y + 2.45 >= world.getMaxHeight()) {
            return false;
        }
        for (int x = floor(point.x - 0.84);
        x <= floor(point.x + 0.84);
        x++) {
            for (int z = floor(point.z - 0.84);
            z <= floor(point.z + 0.84);
            z++) {
                if (!loaded(world, x, z)) {
                    return false;
                }
                for (int y = floor(point.y);
                y <= floor(point.y + 2.45);
                y++) {
                    if (materialFlags(world.getBlockAt(x, y, z).getType()) != 0) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
    public static boolean wall(World world, Point eye, Point target, int minHeight) {
        double length = Math.sqrt(eye.distanceSquared(target));
        if (length < 1.0 || length > 10.0) {
            return false;
        }
        for (double t = 0.22 / length;
        t < 1.0 - 0.30 / length;
        t += 0.18 / length) {
            int x = floor(eye.x + (target.x - eye.x) * t);
            int y = floor(eye.y + (target.y - eye.y) * t);
            int z = floor(eye.z + (target.z - eye.z) * t);
            if (!loaded(world, x, z) || y < minHeight || y >= world.getMaxHeight()) {
                return false;
            }
            if ((materialFlags(world.getBlockAt(x, y, z).getType()) & FULL) != 0) {
                return true;
            }
        }
        return false;
    }
}
