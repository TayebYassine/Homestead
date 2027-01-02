package me.tayebyassine.homestead.integrations;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.Chunk;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/* Integration with WorldGuard. */
public final class WorldGuardAPI {
    /*
     * Checks whether the chunk is inside one of the given WorldGuard regions.
     *
     * @param chunk Target chunk.
     * @param regionNames IDs of the regions to check.
     * @return Whether the chunk intersects one of the given regions.
     */
    public static boolean isChunkInProtectedRegion(Chunk chunk, List<String> regionNames) {
        if (regionNames == null || regionNames.isEmpty()) {
            return false;
        }

        final Set<String> protectedIds = new HashSet<>();
        for (String name : regionNames) {
            if (name != null && !name.isBlank()) {
                protectedIds.add(name.trim().toLowerCase(Locale.ROOT));
            }
        }

        if (protectedIds.isEmpty()) {
            return false;
        }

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
                    final BlockVector3 blockVector = BlockVector3.at(x, 64, z);
                    final ApplicableRegionSet landSet = landManager.getApplicableRegions(blockVector);

                    for (ProtectedRegion region : landSet) {
                        if (protectedIds.contains(region.getId().toLowerCase(Locale.ROOT))) {
                            return true;
                        }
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
