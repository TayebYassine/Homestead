package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Land;

/* Cache for lands. */
public final class LandCache extends AbstractCache<Land> {
    /* Returns the ID. */
    @Override
    protected long getId(Land model) {
        return model.getUniqueId();
    }
}
