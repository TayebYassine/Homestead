package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.AuditLog;

/* Cache for land logs. */
public final class AuditLogCache extends AbstractCache<AuditLog> {
    /* Returns the ID. */
    @Override
    protected long getId(AuditLog model) {
        return model.getUniqueId();
    }
}
