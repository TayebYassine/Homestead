package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionInvite;

/* Cache for region invites. */
public final class RegionInviteCache extends AbstractCache<RegionInvite> {
    /* Returns the ID. */
    @Override
    protected long getId(RegionInvite model) {
        return model.getUniqueId();
    }
}
