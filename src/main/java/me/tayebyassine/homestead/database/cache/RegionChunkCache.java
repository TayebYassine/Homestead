package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionChunk;

/* Cache for claimed chunks. */
public final class RegionChunkCache extends AbstractCache<RegionChunk> {
    /* Returns the ID. */
    @Override
    protected long getId(RegionChunk model) {
        return model.getUniqueId();
    }
}
