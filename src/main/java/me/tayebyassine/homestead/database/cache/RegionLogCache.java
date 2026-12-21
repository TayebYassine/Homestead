package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionLog;

/* Cache for region logs. */
public final class RegionLogCache extends AbstractCache<RegionLog> {
    /* Returns the ID. */
    @Override
    protected long getId(RegionLog model) {
        return model.getUniqueId();
    }
}
