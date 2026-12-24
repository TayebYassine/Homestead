package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandChunk;

/* Cache for claimed chunks. */
public final class LandChunkCache extends AbstractCache<LandChunk> {
    /* Returns the ID. */
    @Override
    protected long getId(LandChunk model) {
        return model.getUniqueId();
    }
}
