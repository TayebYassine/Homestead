package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Level;

/* Cache for level data. */
public final class LevelsCache extends AbstractCache<Level> {
    /* Returns the ID. */
    @Override
    protected long getId(Level model) {
        return model.getUniqueId();
    }
}