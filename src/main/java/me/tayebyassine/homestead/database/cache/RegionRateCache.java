package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionRate;

/* Cache for region ratings. */
public final class RegionRateCache extends AbstractCache<RegionRate> {
    /* Returns the ID. */
    @Override
    protected long getId(RegionRate model) {
        return model.getUniqueId();
    }
}
