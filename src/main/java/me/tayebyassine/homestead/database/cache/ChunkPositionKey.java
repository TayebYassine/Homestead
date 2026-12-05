package me.tayebyassine.homestead.database.cache;

import java.util.UUID;

public record ChunkPositionKey(UUID worldId, int x, int z) {

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof ChunkPositionKey(UUID id, int x1, int z1)) {
            return x1 == this.x && z1 == this.z && id.equals(this.worldId);
        }
        return false;
    }

}
