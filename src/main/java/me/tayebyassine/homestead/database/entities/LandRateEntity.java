package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for land ratings. */
@DatabaseTable(tableName = "land_rates")
public final class LandRateEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "playerId")
    public String playerId;

    @DatabaseField(columnName = "rate")
    public int rate;

    @DatabaseField(columnName = "ratedAt")
    public long ratedAt;

    /* Creates the land rate entity. */
    public LandRateEntity() {
    }
}