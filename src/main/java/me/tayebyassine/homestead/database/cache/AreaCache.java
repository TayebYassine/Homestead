package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Area;

/* Cache for claimed land areas. */
public final class AreaCache extends AbstractCache<Area> {
    /* Returns the ID. */
    @Override
    protected long getId(Area model) {
        return model.getUniqueId();
    }
}
