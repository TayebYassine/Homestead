package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/* Chunk cache indexed by region ID. */
public final class LandIndexedChunkCache {

    private final ConcurrentHashMap<Long, List<LandChunk>> cache = new ConcurrentHashMap<>();

    /* Adds a chunk to the region index. */
    public void add(LandChunk chunk) {
        cache.compute(chunk.getLandId(), (id, chunks) -> {
            if (chunks == null) {
                chunks = Collections.synchronizedList(new ArrayList<>());
            }
            chunks.remove(chunk);

            chunks.add(chunk);

            return chunks;
        });
    }

    /* Removes a chunk from the region index. */
    public void remove(LandChunk chunk) {
        cache.computeIfPresent(chunk.getLandId(), (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);

            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Removes the chunk from its region. */
    public void removeFromRegion(LandChunk chunk, long landId) {
        cache.computeIfPresent(landId, (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);
            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Returns the chunks of the region. */
    public List<LandChunk> get(long landId) {
        List<LandChunk> list = cache.get(landId);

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
    public void putAll(List<LandChunk> items) {
        for (LandChunk item : items) {
            add(item);
        }
    }
}