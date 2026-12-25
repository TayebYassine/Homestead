package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for claimed areas. */
@DatabaseTable(tableName = "areas")
public final class AreaEntity {
    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "worldId")
    public String worldId;

    @DatabaseField(columnName = "minX")
    public int minX;

    @DatabaseField(columnName = "minZ")
    public int minZ;

    @DatabaseField(columnName = "maxX")
    public int maxX;

    @DatabaseField(columnName = "maxZ")
    public int maxZ;

    @DatabaseField(columnName = "claimedAt")
    public long claimedAt;

    /* Creates the area entity. */
    public AreaEntity() {
    }
}
