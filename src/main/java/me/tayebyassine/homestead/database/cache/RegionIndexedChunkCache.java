package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/* Chunk cache indexed by region ID. */
public final class RegionIndexedChunkCache {

    private final ConcurrentHashMap<Long, List<RegionChunk>> cache = new ConcurrentHashMap<>();

    /* Adds a chunk to the region index. */
    public void add(RegionChunk chunk) {
        cache.compute(chunk.getRegionId(), (id, chunks) -> {
            if (chunks == null) {
                chunks = Collections.synchronizedList(new ArrayList<>());
            }
            chunks.remove(chunk);

            chunks.add(chunk);

            return chunks;
        });
    }

    /* Removes a chunk from the region index. */
    public void remove(RegionChunk chunk) {
        cache.computeIfPresent(chunk.getRegionId(), (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);

            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Removes the chunk from its region. */
    public void removeFromRegion(RegionChunk chunk, long regionId) {
        cache.computeIfPresent(regionId, (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);
            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Returns the chunks of the region. */
    public List<RegionChunk> get(long regionId) {
        List<RegionChunk> list = cache.get(regionId);

        if (list == null) {
            return Collections.emptyList();
        }

        return new ArrayList<>(list);
    }

    /* Clears all entries. */
    public void clear() {
        cache.clear();
    }

    /* Stores all chunks. */
    public void putAll(List<RegionChunk> items) {
        for (RegionChunk item : items) {
            add(item);
        }
    }
}