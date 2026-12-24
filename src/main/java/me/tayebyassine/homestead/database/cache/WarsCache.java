package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.War;

/* Cache for wars. */
public final class WarsCache extends AbstractCache<War> {
    /* Returns the ID. */
    @Override
    protected long getId(War model) {
        return model.getUniqueId();
    }
}
