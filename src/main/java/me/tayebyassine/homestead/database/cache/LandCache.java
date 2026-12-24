package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Land;

/* Cache for regions. */
public final class LandCache extends AbstractCache<Land> {
    /* Returns the ID. */
    @Override
    protected long getId(Land model) {
        return model.getUniqueId();
    }
}
