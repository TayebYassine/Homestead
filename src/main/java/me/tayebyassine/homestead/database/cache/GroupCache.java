package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Group;

/* Cache for groups. */
public final class GroupCache extends AbstractCache<Group> {
    /* Returns the ID. */
    @Override
    protected long getId(Group model) {
        return model.getUniqueId();
    }
}
