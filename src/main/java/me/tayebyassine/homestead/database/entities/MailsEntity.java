package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DataType;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for player mails. */
@DatabaseTable(tableName = "mails")
public final class MailsEntity {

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

    /* Creates the mail entity. */
    public MailsEntity() {
    }
}
