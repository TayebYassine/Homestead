package me.tayebyassine.homestead.integrations;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import me.tayebyassine.homestead.Homestead;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;

/* Integration with WorldEdit. */
public final class WorldEditAPI {
    /**
     * Regenerate chunks with WorldEdit API.
     *
     * @deprecated Use {@link FastAsyncWorldEditAPI} instead.
     * @param world Target world.
     * @param chunk Target chunk.
     */
    @Deprecated
    public static void regenerateChunk(World world, Chunk chunk) {
        regenerateChunk(world, chunk.getX(), chunk.getZ());
    }

    /**
     * Regenerate chunks with WorldEdit API.
     *
     * @deprecated Use {@link FastAsyncWorldEditAPI} instead.
     * @param world Target world.
     * @param chunkX X coordinate of the chunk.
     * @param chunkZ Z coordinate of the chunk.
     */
    @Deprecated
    public static void regenerateChunk(World world, int chunkX, int chunkZ) {
        Bukkit.getScheduler().runTaskAsynchronously(Homestead.getInstance(), () -> {
            final com.sk89q.worldedit.world.World weWorld = BukkitAdapter.adapt(world);
            final CuboidRegion land = new CuboidRegion(BlockVector3.at(chunkX << 4, weWorld.getMinY(), chunkZ << 4),
                    BlockVector3.at((chunkX << 4) + 15, weWorld.getMaxY(), (chunkZ << 4) + 15));
            final WorldEdit worldEdit = WorldEdit.getInstance();

            final @SuppressWarnings("deprecation")
            EditSession editSession = worldEdit.getEditSessionFactory().getEditSession(weWorld, -1);
            weWorld.regenerate(land, editSession);

            editSession.close();
        });
    }
}
