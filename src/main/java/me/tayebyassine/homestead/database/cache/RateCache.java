package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Rate;

/* Cache for land ratings. */
public final class RateCache extends AbstractCache<Rate> {
    /* Returns the ID. */
    @Override
    protected long getId(Rate model) {
        return model.getUniqueId();
    }
}
