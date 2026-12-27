package me.tayebyassine.homestead.utility.chunk;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/* Helpers for chunks. */
public final class ChunkUtility {
    private ChunkUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the chunks in area. */
    public static List<org.bukkit.Chunk> getChunksInArea(SeBlock corner1, SeBlock corner2) {
        if (corner1 == null || corner2 == null) return new ArrayList<>();
        return getChunksInArea(corner1.toBukkit(), corner2.toBukkit());
    }

    /**
     * Returns the chunks between two blocks, row by row. The list holds no chunks and loads none:
     * each one is named when it is asked for.
     *
     * @param corner1 First corner block.
     * @param corner2 Second corner block.
     * @return Chunks between two blocks, row by row. The list holds no chunks and loads none: each one is named when it is asked for.
     */
    public static List<org.bukkit.Chunk> getChunksInArea(Block corner1, Block corner2) {
        if (corner1 == null || corner2 == null) return new ArrayList<>();

        final World world = corner1.getWorld();

        final int minChunkX = Math.min(corner1.getX(), corner2.getX()) >> 4;
        final int minChunkZ = Math.min(corner1.getZ(), corner2.getZ()) >> 4;
        final int depth = (Math.max(corner1.getZ(), corner2.getZ()) >> 4) - minChunkZ + 1;
        final int size = (int) Math.min(Integer.MAX_VALUE, countChunksInArea(corner1, corner2));

        return new AbstractList<>() {
            /* Returns the value. */
            @Override
            public org.bukkit.Chunk get(int index) {
                return world.getChunkAt(minChunkX + index / depth, minChunkZ + index % depth, false);
            }

            /* Returns the number of chunks. */
            @Override
            public int size() {
                return size;
            }
        };
    }

    /**
     * Returns how many chunks the area between two blocks touches.
     *
     * @param corner1 First corner block.
     * @param corner2 Second corner block.
     * @return Number of chunks the area between two blocks touches.
     */
    public static long countChunksInArea(Block corner1, Block corner2) {
        final long width = Math.abs((long) (corner1.getX() >> 4) - (corner2.getX() >> 4)) + 1;
        final long depth = Math.abs((long) (corner1.getZ() >> 4) - (corner2.getZ() >> 4)) + 1;

        return width * depth;
    }

    /* Finds the nearby unclaimed chunk with maximum radius of 64. */
    @Nullable
    public static org.bukkit.Chunk findNearbyUnclaimedChunk(Location location) {
        return findNearbyUnclaimedChunk(location, 64);
    }

    /* Finds the nearby unclaimed chunk. */
    @Nullable
    public static org.bukkit.Chunk findNearbyUnclaimedChunk(Location location, int maxRadius) {
        final World world = location.getWorld();
        if (world == null) return null;
        final UUID worldId = world.getUID();
        final org.bukkit.Chunk startChunk = location.getChunk();
        final int startX = startChunk.getX();
        final int startZ = startChunk.getZ();

        int radius = 1;
        while (radius <= maxRadius) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    final int cx = startX + x, cz = startZ + z;
                    if (ChunkManager.findChunk(worldId, cx, cz) != null) continue;
                    return world.getChunkAt(cx, cz);
                }
            }
            radius++;
        }
        return null;
    }

    /* Returns the identifier string. */
    public static String getIdentifierString(org.bukkit.Chunk chunk) {
        return String.format("%s,%s,%s", chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /* Checks whether two chunks are the same. */
    public static boolean areEqual(org.bukkit.Chunk chunk1, org.bukkit.Chunk chunk2) {
        return getIdentifierString(chunk1).equals(getIdentifierString(chunk2));
    }


    /**
     * Returns a safe teleport location inside the given chunk.
     *
     * @param player Target player.
     * @param chunk Target chunk.
     * @return Safe teleport location inside the given chunk.
     */
    @Nullable
    public static Location getLocation(Player player, Chunk chunk) {
        if (chunk == null) return null;
        return getLocation(player, chunk.toBukkit());
    }

    /**
     * Returns a safe teleport location inside the given chunk without yaw and pitch angles.
     *
     * @param chunk Target chunk.
     * @return Safe teleport location inside the given chunk without yaw and pitch angles.
     */
    public static Location getLocationWithoutYawPitch(Chunk chunk) {
        return getLocationWithoutYawPitch(chunk.toBukkit());
    }


    /**
     * Returns a safe teleport location inside the given chunk without yaw and pitch angles.
     *
     * @param chunk Target chunk.
     * @return Safe teleport location inside the given chunk without yaw and pitch angles.
     */
    @Nullable
    public static Location getLocationWithoutYawPitch(org.bukkit.Chunk chunk) {
        if (chunk == null) return null;

        final World world = chunk.getWorld();
        if (world == null) return null;

        final int x = chunk.getX() * 16 + 8;
        final int z = chunk.getZ() * 16 + 8;

        final Location loc;

        if (world.getEnvironment() == World.Environment.NETHER) {
            loc = findSafeNetherLocation(world, x, z);
        } else {
            final int highest = world.getHighestBlockYAt(x, z);
            loc = new Location(world, x, highest + 2, z);
        }

        return loc;
    }

    /**
     * Returns a safe teleport location inside the given chunk.
     *
     * @param player Target player.
     * @param chunk Target chunk.
     * @return Safe teleport location inside the given chunk.
     */
    @Nullable
    public static Location getLocation(Player player, org.bukkit.Chunk chunk) {
        if (chunk == null) return null;

        final World world = chunk.getWorld();
        if (world == null) return null;

        final int x = chunk.getX() * 16 + 8;
        final int z = chunk.getZ() * 16 + 8;

        final Location loc;

        if (world.getEnvironment() == World.Environment.NETHER) {
            loc = findSafeNetherLocation(world, x, z);
        } else {
            final int highest = world.getHighestBlockYAt(x, z);
            loc = new Location(world, x, highest + 2, z);
        }

        if (loc != null) {
            loc.setPitch(player.getLocation().getPitch());
            loc.setYaw(player.getLocation().getYaw());
        }
        return loc;
    }

    /**
     * Finds a safe standable location in the Nether near (x, z).
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Safe standable location in the Nether near (x, z), or {@code null} if none exists.
     */
    @Nullable
    public static Location findSafeNetherLocation(World world, int x, int z) {
        final int minY = 32;
        final int maxY = 124;

        for (int y = maxY; y >= minY; y--) {
            final Block block = world.getBlockAt(x, y, z);
            final Block above = world.getBlockAt(x, y + 1, z);
            final Block aboveAbove = world.getBlockAt(x, y + 2, z);

            if ((block.getType() != Material.AIR && block.getType() != Material.LAVA)
                    && above.getType() == Material.AIR
                    && aboveAbove.getType() == Material.AIR) {
                return new Location(world, x + 0.5, y + 1, z + 0.5);
            }
        }
        return null;
    }
}