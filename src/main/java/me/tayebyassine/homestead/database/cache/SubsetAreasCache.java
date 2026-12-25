package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.SubsetArea;

/* Cache for subset areas. */
public final class SubsetAreasCache extends AbstractCache<SubsetArea> {
    /* Returns the ID. */
    @Override
    protected long getId(SubsetArea model) {
        return model.getUniqueId();
    }
}
