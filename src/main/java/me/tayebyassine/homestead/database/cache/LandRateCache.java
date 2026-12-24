package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandRate;

/* Cache for region ratings. */
public final class LandRateCache extends AbstractCache<LandRate> {
    /* Returns the ID. */
    @Override
    protected long getId(LandRate model) {
        return model.getUniqueId();
    }
}
