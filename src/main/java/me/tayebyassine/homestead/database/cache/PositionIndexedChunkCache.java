package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionChunk;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/* Chunk cache indexed by chunk position. */
public final class PositionIndexedChunkCache {

    private final ConcurrentHashMap<ChunkPositionKey, RegionChunk> cache = new ConcurrentHashMap<>();

    /* Adds a chunk to the index. */
    public void add(RegionChunk chunk) {
        cache.put(new ChunkPositionKey(chunk.getWorldId(), chunk.getX(), chunk.getZ()), chunk);
    }

    /* Removes a chunk from the index. */
    public void remove(RegionChunk chunk) {
        cache.computeIfPresent(new ChunkPositionKey(chunk.getWorldId(), chunk.getX(), chunk.getZ()),
                (key, current) -> current == chunk ? null : current);
    }

    /* Returns the chunk for the position. */
    public RegionChunk get(ChunkPositionKey key) {
        return cache.get(key);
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