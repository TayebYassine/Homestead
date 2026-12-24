package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandArea;

/* Cache for claimed land areas. */
public final class LandAreaCache extends AbstractCache<LandArea> {
    /* Returns the ID. */
    @Override
    protected long getId(LandArea model) {
        return model.getUniqueId();
    }
}
