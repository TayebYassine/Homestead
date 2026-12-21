package me.tayebyassine.homestead.listeners.util;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.models.Region;
import org.bukkit.Chunk;
import org.bukkit.entity.CopperGolem;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/* Tracks copper golems that belong to regions. */
public final class CopperGolemTracker {

    private static final Map<UUID, Long> GOLEM_SPAWN_REGION = new ConcurrentHashMap<>();

    private static final Long NO_REGION = -1L;

    private CopperGolemTracker() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Records the spawn region. */
    public static void recordSpawnRegion(CopperGolem golem) {
        Chunk spawnChunk = golem.getLocation().getChunk();

        if (ChunkManager.isChunkClaimed(spawnChunk)) {
            Region region = ChunkManager.getRegionOwnsTheChunk(spawnChunk);
            if (region != null) {
                GOLEM_SPAWN_REGION.put(golem.getUniqueId(), region.getUniqueId());
            } else {
                GOLEM_SPAWN_REGION.put(golem.getUniqueId(), NO_REGION);
            }
        } else {
            GOLEM_SPAWN_REGION.put(golem.getUniqueId(), NO_REGION);
        }
    }

    /* Returns the spawn region ID. */
    public static Long getSpawnRegionId(CopperGolem golem) {
        // It may have been loaded after the start.
        if (!GOLEM_SPAWN_REGION.containsKey(golem.getUniqueId())) {
            recordSpawnRegion(golem);
        }

        Long regionId = GOLEM_SPAWN_REGION.get(golem.getUniqueId());

        return regionId == null || regionId.equals(NO_REGION) ? null : regionId;
    }

    /* Stops tracking the golem. */
    public static void forgetGolem(CopperGolem golem) {
        GOLEM_SPAWN_REGION.remove(golem.getUniqueId());
    }
}