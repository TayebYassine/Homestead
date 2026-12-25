package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Mail;

/* Cache for player mails. */
public final class MailCache extends AbstractCache<Mail> {
    /* Returns the ID. */
    @Override
    protected long getId(Mail model) {
        return model.getUniqueId();
    }
}
