package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for claimed chunks. */
@DatabaseTable(tableName = "land_chunks")
public final class LandChunkEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "worldId")
    public String worldId;

    @DatabaseField(columnName = "x")
    public int x;

    @DatabaseField(columnName = "z")
    public int z;

    @DatabaseField(columnName = "claimedAt")
    public long claimedAt;

    @DatabaseField(columnName = "forceLoaded")
    public boolean forceLoaded;

    /* Creates the land chunk entity. */
    public LandChunkEntity() {
    }
}