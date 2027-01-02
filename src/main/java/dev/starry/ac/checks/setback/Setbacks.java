package dev.starry.ac.checks.setback;

import dev.starry.ac.playerdata.PlayerData;
import dev.starry.ac.world.Terrain;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;

public final class Setbacks {
    private static final BlockFace[] CARDINALS = {
            BlockFace.WEST, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH
    };

    private Setbacks() {
    }

    public static Location forgeToRotatedLocation(Location loc, PlayerData data) {
        Location mod = loc.clone();
        mod.setYaw(data.currentYaw());
        mod.setPitch(data.currentPitch());
        return mod;
    }

    public static boolean chunkLoaded(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }
        return Terrain.loaded(loc.getWorld(), Terrain.floor(loc.getX()), Terrain.floor(loc.getZ()));
    }

    public static boolean isMathGround(double y) {
        double absY = Math.abs(y);
        double rem = absY % (1.0 / 64.0);
        return rem < 1.0E-4 || Math.abs(rem - (1.0 / 64.0)) < 1.0E-4;
    }

    public static boolean suffocatesAt(int blockX, int blockZ, double y, PlayerData data) {
        World world = data.player.getWorld();
        int minHeight = data.plugin.api.minHeight(world);
        int maxHeight = world.getMaxHeight();
        int footY = Terrain.floor(y + 0.05);
        int headY = Terrain.floor(y + 1.75);
        if (!Terrain.loaded(world, blockX, blockZ)) {
            return true;
        }
        for (int cy = Math.max(minHeight, footY); cy <= Math.min(maxHeight - 1, headY); cy++) {
            if (world.getBlockAt(blockX, cy, blockZ).getType().isSolid()) {
                return true;
            }
        }
        return false;
    }

    public static boolean suffocatesAt(int blockX, int blockZ, PlayerData data) {
        return suffocatesAt(blockX, blockZ, data.player.getLocation().getY(), data);
    }

    public static Location moveOutOfBlockSafely(double x, double z, PlayerData data) {
        int blockX = Terrain.floor(x);
        int blockZ = Terrain.floor(z);
        if (!suffocatesAt(blockX, blockZ, data)) {
            return null;
        }

        double relativeX = x - blockX;
        double relativeZ = z - blockZ;
        BlockFace bestDirection = null;
        double lowestValue = Double.MAX_VALUE;

        for (BlockFace face : CARDINALS) {
            double axisPos = (face == BlockFace.WEST || face == BlockFace.EAST) ? relativeX : relativeZ;
            double distToEdge = (face == BlockFace.EAST || face == BlockFace.SOUTH) ? (1.0 - axisPos) : axisPos;
            boolean suffocates;
            switch (face) {
                case EAST:
                    suffocates = suffocatesAt(blockX + 1, blockZ, data);
                    break;
                case WEST:
                    suffocates = suffocatesAt(blockX - 1, blockZ, data);
                    break;
                case NORTH:
                    suffocates = suffocatesAt(blockX, blockZ - 1, data);
                    break;
                default:
                case SOUTH:
                    suffocates = suffocatesAt(blockX, blockZ + 1, data);
                    break;
            }
            if (distToEdge >= lowestValue || suffocates) {
                continue;
            }
            lowestValue = distToEdge;
            bestDirection = face;
        }

        if (bestDirection != null) {
            Location loc = data.player.getLocation();
            Location locSubtract = loc.clone();
            Location locAddition = loc.clone();
            if (bestDirection == BlockFace.WEST || bestDirection == BlockFace.EAST) {
                locSubtract.setX(loc.getX() - 0.1 * bestDirection.getModX());
                locAddition.setX(loc.getX() + 0.1 * bestDirection.getModX());
            } else {
                locSubtract.setZ(loc.getZ() - 0.1 * bestDirection.getModZ());
                locAddition.setZ(loc.getZ() + 0.1 * bestDirection.getModZ());
            }
            if (chunkLoaded(locSubtract) && !locSubtract.getBlock().getType().isSolid()) {
                return forgeToRotatedLocation(locSubtract, data);
            }
            if (chunkLoaded(locAddition) && !locAddition.getBlock().getType().isSolid()) {
                return forgeToRotatedLocation(locAddition, data);
            }
        }
        return null;
    }

    public static Location findGroundBelow(Location origin, PlayerData data) {
        if (origin == null || origin.getWorld() == null || !chunkLoaded(origin)) {
            return null;
        }
        World world = origin.getWorld();
        int minHeight = data.plugin.api.minHeight(world);
        int bx = Terrain.floor(origin.getX());
        int bz = Terrain.floor(origin.getZ());
        int startY = Terrain.floor(origin.getY());
        int minSearch = Math.max(minHeight, startY - 24);
        for (int y = startY; y >= minSearch; y--) {
            if (world.getBlockAt(bx, y, bz).getType().isSolid()) {
                double standY = y + 1.0;
                if (!suffocatesAt(bx, bz, standY, data)) {
                    Location ground = new Location(world, origin.getX(), standY, origin.getZ(), data.currentYaw(), data.currentPitch());
                    return ground;
                }
            }
        }
        double dropY = Math.max(minHeight + 1.0, origin.getY() - 1.5);
        Location dropped = new Location(world, origin.getX(), dropY, origin.getZ(), data.currentYaw(), data.currentPitch());
        if (!suffocatesAt(bx, bz, dropY, data)) {
            return dropped;
        }
        return null;
    }

    public static Location fixSetback(Location location, PlayerData data) {
        Location pushedOut = moveOutOfBlockSafely(location.getX(), location.getZ(), data);
        if (pushedOut != null) {
            return pushedOut;
        }
        Location lastLast = data.lastLastLocation();
        Location last = data.lastLocation();
        Location current = data.player.getLocation();
        if (lastLast != null && lastLast.getWorld() == current.getWorld()
                && current.distanceSquared(lastLast) <= 25.0) {
            return forgeToRotatedLocation(lastLast, data);
        }
        if (last != null && last.getWorld() == current.getWorld()) {
            return forgeToRotatedLocation(last, data);
        }
        return forgeToRotatedLocation(current, data);
    }

    public static boolean canSetback(PlayerData data, long now) {
        return chunkLoaded(data.player.getLocation())
                && !data.relocated(now)
                && !data.player.isDead()
                && !data.didFlagMovement()
                && data.totalTicks() > 5;
    }

    public static boolean canSetbackStrict(PlayerData data, long now) {
        return chunkLoaded(data.player.getLocation())
                && !data.relocated(now)
                && !data.player.isDead()
                && data.totalTicks() > 5;
    }

    public static Location resolveStrictTarget(Location candidate, PlayerData data, long now) {
        if (candidate == null) {
            return null;
        }
        Location target = candidate.clone();
        if (target.getWorld() != data.player.getWorld()) {
            target = fixSetback(data.player.getLocation(), data);
        }
        if (chunkLoaded(target) && suffocatesAt(Terrain.floor(target.getX()), Terrain.floor(target.getZ()), target.getY(), data)) {
            Location fixed = fixSetback(target, data);
            if (fixed != null) {
                target = fixed;
            }
        }
        if (!chunkLoaded(target)
                || target.getBlock().getType().isSolid()
                || data.relocated(now)
                || data.player.isDead()
                || data.totalTicks() <= 5) {
            return null;
        }
        return forgeToRotatedLocation(target, data);
    }
}
