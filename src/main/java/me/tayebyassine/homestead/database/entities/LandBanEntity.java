package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DataType;
import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for land bans. */
@DatabaseTable(tableName = "land_bans")
public final class LandBanEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "playerId")
    public String playerId;

    @DatabaseField(columnName = "reason", dataType = DataType.LONG_STRING)
    public String reason;

    @DatabaseField(columnName = "bannedAt")
    public long bannedAt;

    /* Creates the land ban entity. */
    public LandBanEntity() {
    }
}