package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandInvite;

/* Cache for region invites. */
public final class LandInviteCache extends AbstractCache<LandInvite> {
    /* Returns the ID. */
    @Override
    protected long getId(LandInvite model) {
        return model.getUniqueId();
    }
}
