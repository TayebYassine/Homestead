package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Invite;

/* Cache for land invites. */
public final class InviteCache extends AbstractCache<Invite> {
    /* Returns the ID. */
    @Override
    protected long getId(Invite model) {
        return model.getUniqueId();
    }
}
