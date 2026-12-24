package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DataType;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for land logs. */
@DatabaseTable(tableName = "audit_logs")
public final class AuditLogsEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "author")
    public String author;

    @DatabaseField(columnName = "message", dataType = DataType.LONG_STRING)
    public String message;

    @DatabaseField(columnName = "sentAt")
    public long sentAt;

    @DatabaseField(columnName = "read")
    public boolean read;

    /* Creates the land log entity. */
    public AuditLogsEntity() {
    }
}