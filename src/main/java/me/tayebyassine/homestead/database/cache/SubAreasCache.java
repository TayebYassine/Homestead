package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.SubArea;

/* Cache for sub areas. */
public final class SubAreasCache extends AbstractCache<SubArea> {
    /* Returns the ID. */
    @Override
    protected long getId(SubArea model) {
        return model.getUniqueId();
    }
}
