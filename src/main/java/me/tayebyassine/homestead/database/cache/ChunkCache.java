package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Chunk;

/* Cache for claimed chunks. */
public final class ChunkCache extends AbstractCache<Chunk> {
    /* Returns the ID. */
    @Override
    protected long getId(Chunk model) {
        return model.getUniqueId();
    }
}
