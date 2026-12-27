package me.tayebyassine.homestead.listeners.util;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import org.bukkit.Chunk;
import org.bukkit.entity.CopperGolem;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/* Tracks copper golems that belong to lands. */
public final class CopperGolemTracker {

    private static final Map<UUID, Long> GOLEM_SPAWN_LAND = new ConcurrentHashMap<>();

    private static final Long NO_LAND = -1L;

    private CopperGolemTracker() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Records the spawn land. */
    public static void recordSpawnLand(CopperGolem golem) {
        final Chunk spawnChunk = golem.getLocation().getChunk();

        if (ChunkManager.isChunkClaimed(spawnChunk)) {
            final Land land = ChunkManager.getLandOwnsTheChunk(spawnChunk);
            if (land != null) {
                GOLEM_SPAWN_LAND.put(golem.getUniqueId(), land.getUniqueId());
            } else {
                GOLEM_SPAWN_LAND.put(golem.getUniqueId(), NO_LAND);
            }
        } else {
            GOLEM_SPAWN_LAND.put(golem.getUniqueId(), NO_LAND);
        }
    }

    /* Returns the spawn land ID. */
    public static Long getSpawnLandId(CopperGolem golem) {
        // It may have been loaded after the start.
        if (!GOLEM_SPAWN_LAND.containsKey(golem.getUniqueId())) {
            recordSpawnLand(golem);
        }

        final Long landId = GOLEM_SPAWN_LAND.get(golem.getUniqueId());

        return landId == null || landId.equals(NO_LAND) ? null : landId;
    }

    /* Stops tracking the golem. */
    public static void forgetGolem(CopperGolem golem) {
        GOLEM_SPAWN_LAND.remove(golem.getUniqueId());
    }
}