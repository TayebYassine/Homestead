package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.AuditLogs;

/* Cache for region logs. */
public final class AuditLogsCache extends AbstractCache<AuditLogs> {
    /* Returns the ID. */
    @Override
    protected long getId(AuditLogs model) {
        return model.getUniqueId();
    }
}
