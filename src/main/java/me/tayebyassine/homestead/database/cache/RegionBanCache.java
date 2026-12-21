package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionBan;

/* Cache for region bans. */
public final class RegionBanCache extends AbstractCache<RegionBan> {
    /* Returns the ID. */
    @Override
    protected long getId(RegionBan model) {
        return model.getUniqueId();
    }
}
