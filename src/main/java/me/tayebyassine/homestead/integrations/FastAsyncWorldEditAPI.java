package me.tayebyassine.homestead.integrations;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

/* Integration with FastAsyncWorldEdit. */
public final class FastAsyncWorldEditAPI {
    private static final String REGENERATIONS_KEY = "chunk-regenerations";

    /**
     * Regenerate chunks with FastAsyncWorldEdit API.
     *
     * @param world Target world.
     * @param chunk Target chunk.
     */
    public static void regenerateChunk(World world, Chunk chunk) {
        regenerateChunk(world, chunk.getX(), chunk.getZ());
    }

    /**
     * Regenerate chunks with FastAsyncWorldEdit API.
     *
     * @param world Target world.
     * @param chunkX X coordinate of the chunk.
     * @param chunkZ Z coordinate of the chunk.
     */
    public static void regenerateChunk(World world, int chunkX, int chunkZ) {
        if (!isAvailable()) {
            Logger.debug("[FastAsyncWorldEdit] Attempted to regenerate a chunk, but FastAsyncWorldEdit class was not found.");
            return;
        }

        try {
            final com.sk89q.worldedit.world.World weWorld = BukkitAdapter.adapt(world);

            final int minX = chunkX << 4;
            final int minZ = chunkZ << 4;
            final int maxX = minX + 15;
            final int maxZ = minZ + 15;

            final CuboidRegion land = new CuboidRegion(
                    BlockVector3.at(minX, weWorld.getMinY(), minZ),
                    BlockVector3.at(maxX, weWorld.getMaxY(), maxZ)
            );

            final WorldEdit worldEdit = WorldEdit.getInstance();

            final EditSession editSession = worldEdit.getEditSessionFactory().getEditSession(weWorld, -1);

            weWorld.regenerate(land, editSession);

            editSession.close();

            Logger.debug("[FastAsyncWorldEdit] Successfully regenerated chunk at", chunkX, ",", chunkZ);
        } catch (Exception e) {
            Logger.debug("[FastAsyncWorldEdit] Failed to regenerate chunk at", chunkX, ",", chunkZ, ":", e.getMessage());
        }
    }

    /**
     * Returns how many chunks were regenerated in the world.
     *
     * @param world Target world.
     * @return Number of chunk regenerations done in the world.
     */
    public static int getRegenerationCount(World world) {
        final Integer count = world.getPersistentDataContainer().get(regenerationsKey(), PersistentDataType.INTEGER);
        return count == null ? 0 : count;
    }

    /**
     * Sets how many chunks were regenerated in the world.
     *
     * @param world Target world.
     * @param count Number of chunk regenerations done in the world.
     */
    public static void setRegenerationCount(World world, int count) {
        world.getPersistentDataContainer().set(regenerationsKey(), PersistentDataType.INTEGER, count);
    }

    /* Returns the world data key that stores the regeneration count. */
    private static NamespacedKey regenerationsKey() {
        return new NamespacedKey(Homestead.getInstance(), REGENERATIONS_KEY);
    }

    /* Checks whether it is available. */
    public static boolean isAvailable() {
        try {
            Class.forName("com.fastasyncworldedit.core.FaweAPI");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
