package me.tayebyassine.homestead.database.entities;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

/* Database entity for land invites. */
@DatabaseTable(tableName = "land_invites")
public final class LandInviteEntity {

    @DatabaseField(id = true, columnName = "id")
    public long id;

    @DatabaseField(columnName = "landId")
    public long landId;

    @DatabaseField(columnName = "playerId")
    public String playerId;

    @DatabaseField(columnName = "invitedAt")
    public long invitedAt;

    /* Creates the land invite entity. */
    public LandInviteEntity() {
    }
}