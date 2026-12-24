package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandBan;

/* Cache for region bans. */
public final class LandBanCache extends AbstractCache<LandBan> {
    /* Returns the ID. */
    @Override
    protected long getId(LandBan model) {
        return model.getUniqueId();
    }
}
