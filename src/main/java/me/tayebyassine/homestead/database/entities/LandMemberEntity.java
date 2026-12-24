package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for land members. */
@DatabaseTable(tableName = "land_members")
public final class LandMemberEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "playerId")
    public String playerId;

    @DatabaseField(columnName = "linkageType")
    public int linkageType;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "subsetAreaId")
    public long subsetAreaId;

    @DatabaseField(columnName = "groupId")
    public long groupId;

    @DatabaseField(columnName = "joinedAt")
    public long joinedAt;

    @DatabaseField(columnName = "taxesAt")
    public long taxesAt;

    /* Creates the land member entity. */
    public LandMemberEntity() {
    }
}
