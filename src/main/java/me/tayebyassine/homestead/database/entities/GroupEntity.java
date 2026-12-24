package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for groups of trusted players. */
@DatabaseTable(tableName = "land_groups")
public final class GroupEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "name")
    public String name;

    @DatabaseField(columnName = "priority")
    public int priority;

    @DatabaseField(columnName = "playerFlags")
    public long playerFlags;

    @DatabaseField(columnName = "controlFlags")
    public long controlFlags;

    @DatabaseField(columnName = "createdAt")
    public long createdAt;

    /* Creates the group entity. */
    public GroupEntity() {
    }
}
