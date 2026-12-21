package me.tayebyassine.homestead.util.minecraft.chunks;

import me.tayebyassine.homestead.Homestead;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/* Keeps chunks loaded with persistent tickets. */
public final class PersistentChunkTicket {
    /* Creates a new PersistentChunkTicket instance. */
    private PersistentChunkTicket() {
    }

    /* Adds a persistent ticket for the chunk. */
    public static void addPersistent(Homestead plugin, Chunk chunk) {
        if (chunk == null) return;

        World world = chunk.getWorld();

        if (world == null) {
            return;
        }

        addPersistent(plugin, world, chunk.getX(), chunk.getZ());
    }

    /* Adds a persistent ticket for the chunk. */
    public static void addPersistent(Homestead plugin, World world, int chunkX, int chunkZ) {
        world.addPluginChunkTicket(chunkX, chunkZ, plugin);
    }

    /* Removes the persistent ticket for the chunk. */
    public static void removePersistent(Homestead plugin, Chunk chunk) {
        if (chunk == null) return;

        World world = chunk.getWorld();

        if (world == null) {
            return;
        }

        removePersistent(plugin, world, chunk.getX(), chunk.getZ());
    }

    /* Removes the persistent ticket for the chunk. */
    public static void removePersistent(Homestead plugin, World world, int chunkX, int chunkZ) {
        world.removePluginChunkTicket(chunkX, chunkZ, plugin);
    }

    /* Returns all force loaded chunks. */
    public static List<Chunk> getAllForceLoadedChunks() {
        List<Chunk> result = new ArrayList<>();

        for (World world : Bukkit.getWorlds()) {
            Collection<Chunk> pluginChunks = world.getPluginChunkTickets()
                    .getOrDefault(Homestead.getInstance(), Collections.emptyList());

            result.addAll(pluginChunks);
        }

        return result;
    }
}
