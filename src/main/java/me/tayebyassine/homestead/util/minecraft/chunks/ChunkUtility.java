package me.tayebyassine.homestead.util.minecraft.chunks;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.LandChunk;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/* Helpers for chunks. */
public final class ChunkUtility {
    /* Creates a new ChunkUtility instance. */
    private ChunkUtility() {
    }

    /* Returns the chunks in area. */
    public static List<Chunk> getChunksInArea(SeBlock corner1, SeBlock corner2) {
        if (corner1 == null || corner2 == null) return new ArrayList<>();
        return getChunksInArea(corner1.toBukkit(), corner2.toBukkit());
    }

    /**
     * Returns the chunks between two blocks, row by row. The list holds no chunks and loads none:
     * each one is named when it is asked for.
     *
     * @param corner1 the corner1
     * @param corner2 the corner2
     * @return the chunks in area
     */
    public static List<Chunk> getChunksInArea(Block corner1, Block corner2) {
        if (corner1 == null || corner2 == null) return new ArrayList<>();

        World world = corner1.getWorld();

        int minChunkX = Math.min(corner1.getX(), corner2.getX()) >> 4;
        int minChunkZ = Math.min(corner1.getZ(), corner2.getZ()) >> 4;
        int depth = (Math.max(corner1.getZ(), corner2.getZ()) >> 4) - minChunkZ + 1;
        int size = (int) Math.min(Integer.MAX_VALUE, countChunksInArea(corner1, corner2));

        return new AbstractList<>() {
            /* Returns the value. */
            @Override
            public Chunk get(int index) {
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
     * @param corner1 the corner1
     * @param corner2 the corner2
     * @return the result
     */
    public static long countChunksInArea(Block corner1, Block corner2) {
        long width = Math.abs((long) (corner1.getX() >> 4) - (corner2.getX() >> 4)) + 1;
        long depth = Math.abs((long) (corner1.getZ() >> 4) - (corner2.getZ() >> 4)) + 1;

        return width * depth;
    }

    /* Finds the nearby unclaimed chunk. */
    public static Chunk findNearbyUnclaimedChunk(Location location, int maxRadius) {
        World world = location.getWorld();
        if (world == null) return null;
        UUID worldId = world.getUID();
        Chunk startChunk = location.getChunk();
        int startX = startChunk.getX();
        int startZ = startChunk.getZ();

        int radius = 1;
        while (radius <= maxRadius) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) continue;
                    int cx = startX + x, cz = startZ + z;
                    if (ChunkManager.findChunk(worldId, cx, cz) != null) continue;
                    return world.getChunkAt(cx, cz);
                }
            }
            radius++;
        }
        return null;
    }

    /* Returns the identifier string. */
    public static String getIdentifierString(Chunk chunk) {
        return String.format("%s,%s,%s", chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    /* Checks whether two chunks are the same. */
    public static boolean areEqual(Chunk chunk1, Chunk chunk2) {
        return getIdentifierString(chunk1).equals(getIdentifierString(chunk2));
    }

    /**
     * Returns a safe teleport location inside the given chunk.
     *
     * @param player the player
     * @param chunk the chunk
     * @return the location
     */
    public static Location getLocation(Player player, LandChunk chunk) {
        if (chunk == null) return null;
        return getLocation(player, chunk.toBukkit());
    }

    /**
     * Returns a safe teleport location inside the given chunk without yaw and pitch angles.
     *
     * @param chunk the chunk
     * @return the location without yaw pitch
     */
    public static Location getLocationWithoutYawPitch(LandChunk chunk) {
        return getLocationWithoutYawPitch(chunk.toBukkit());
    }

    /**
     * Returns a safe teleport location inside the given chunk without yaw and pitch angles.
     *
     * @param chunk the chunk
     * @return the location without yaw pitch
     */
    public static Location getLocationWithoutYawPitch(Chunk chunk) {
        if (chunk == null) return null;

        World world = chunk.getWorld();
        if (world == null) return null;

        int x = chunk.getX() * 16 + 8;
        int z = chunk.getZ() * 16 + 8;

        Location loc;

        if (world.getEnvironment() == World.Environment.NETHER) {
            loc = findSafeNetherLocation(world, x, z);
        } else {
            int highest = world.getHighestBlockYAt(x, z);
            loc = new Location(world, x, highest + 2, z);
        }

        return loc;
    }

    /**
     * Returns a safe teleport location inside the given chunk.
     *
     * @param player the player
     * @param chunk the chunk
     * @return the location
     */
    public static Location getLocation(Player player, Chunk chunk) {
        if (chunk == null) return null;

        World world = chunk.getWorld();
        if (world == null) return null;

        int x = chunk.getX() * 16 + 8;
        int z = chunk.getZ() * 16 + 8;

        Location loc;

        if (world.getEnvironment() == World.Environment.NETHER) {
            loc = findSafeNetherLocation(world, x, z);
        } else {
            int highest = world.getHighestBlockYAt(x, z);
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
     * @param world the world
     * @param x the x
     * @param z the z
     * @return the result
     */
    public static Location findSafeNetherLocation(World world, int x, int z) {
        int minY = 32;
        int maxY = 124;

        for (int y = maxY; y >= minY; y--) {
            Block block = world.getBlockAt(x, y, z);
            Block above = world.getBlockAt(x, y + 1, z);
            Block aboveAbove = world.getBlockAt(x, y + 2, z);

            if ((block.getType() != Material.AIR && block.getType() != Material.LAVA)
                    && above.getType() == Material.AIR
                    && aboveAbove.getType() == Material.AIR) {
                return new Location(world, x + 0.5, y + 1, z + 0.5);
            }
        }
        return null;
    }
}