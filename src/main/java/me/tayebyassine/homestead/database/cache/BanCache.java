package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Ban;

/* Cache for land bans. */
public final class BanCache extends AbstractCache<Ban> {
    /* Returns the ID. */
    @Override
    protected long getId(Ban model) {
        return model.getUniqueId();
    }
}
