package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.Region;

/* Cache for regions. */
public final class RegionCache extends AbstractCache<Region> {
    /* Returns the ID. */
    @Override
    protected long getId(Region model) {
        return model.getUniqueId();
    }
}
