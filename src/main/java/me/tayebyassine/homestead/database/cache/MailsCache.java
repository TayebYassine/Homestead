package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Mails;

/* Cache for player mails. */
public final class MailsCache extends AbstractCache<Mails> {
    /* Returns the ID. */
    @Override
    protected long getId(Mails model) {
        return model.getUniqueId();
    }
}
