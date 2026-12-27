package me.tayebyassine.homestead.integrations;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.Chunk;
import org.bukkit.Location;

/* Integration with WorldGuard. */
public final class WorldGuardAPI {
    /* Checks whether the chunk is inside a WorldGuard land. */
    public static boolean isChunkInLand(Chunk chunk) {
        if (!isAvailable()) {
            Logger.debug(Logger.PredefinedMessage.WORLDGUARD_PLUGIN_NOT_FOUND);
            return false;
        }

        try {
            final RegionContainer landContainer = getInstance().getPlatform().getRegionContainer();

            final com.sk89q.worldedit.world.World worldEditWorld = BukkitAdapter.adapt(chunk.getWorld());

            if (worldEditWorld == null) {
                return false;
            }

            final RegionManager landManager = landContainer.get(worldEditWorld);
            if (landManager == null) {
                return false;
            }

            final int chunkX = chunk.getX() << 4;
            final int chunkZ = chunk.getZ() << 4;

            for (int x = chunkX; x < chunkX + 16; x++) {
                for (int z = chunkZ; z < chunkZ + 16; z++) {
                    final Location location = new Location(chunk.getWorld(), x, 64, z);
                    final com.sk89q.worldedit.math.BlockVector3 blockVector = BukkitAdapter.asBlockVector(location);

                    final ApplicableRegionSet landSet = landManager.getApplicableRegions(blockVector);

                    if (landSet.size() > 0) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            Logger.error(e);
        }

        return false;
    }

    /* Checks whether it is available. */
    public static boolean isAvailable() {
        try {
            Class.forName("com.sk89q.worldguard.WorldGuard");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /* Returns the plugin instance. */
    public static com.sk89q.worldguard.WorldGuard getInstance() {
        return com.sk89q.worldguard.WorldGuard.getInstance();
    }
}
