package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/* Chunk cache indexed by land ID. */
public final class LandIndexedChunkCache {
    private final ConcurrentHashMap<Long, List<Chunk>> cache = new ConcurrentHashMap<>();

    /* Adds a chunk to the land index. */
    public void add(Chunk chunk) {
        cache.compute(chunk.getLandId(), (id, chunks) -> {
            if (chunks == null) {
                chunks = Collections.synchronizedList(new ArrayList<>());
            }
            chunks.remove(chunk);

            chunks.add(chunk);

            return chunks;
        });
    }

    /* Removes a chunk from the land index. */
    public void remove(Chunk chunk) {
        cache.computeIfPresent(chunk.getLandId(), (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);

            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Removes the chunk from its land. */
    public void removeFromLand(Chunk chunk, long landId) {
        cache.computeIfPresent(landId, (id, chunks) -> {
            chunks.removeIf(current -> current == chunk);
            return chunks.isEmpty() ? null : chunks;
        });
    }

    /* Returns the chunks of the land. */
    public List<Chunk> get(long landId) {
        final List<Chunk> list = cache.get(landId);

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
    public void putAll(List<Chunk> items) {
        for (Chunk item : items) {
            add(item);
        }
    }
}