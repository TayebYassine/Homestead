package me.tayebyassine.homestead.database.cache;

import java.util.UUID;

/* Key that identifies a chunk position. */
public record ChunkPositionKey(UUID worldId, int x, int z) {

    /* Checks whether this object equals another one. */
    @Override
    public boolean equals(Object obj) {
        if (obj instanceof ChunkPositionKey(UUID id, int x1, int z1)) {
            return x1 == this.x && z1 == this.z && id.equals(this.worldId);
        }
        return false;
    }

}
