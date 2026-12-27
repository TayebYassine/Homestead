package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents an invitation to join a land. Invites track the land, the invited player, and the
 * timestamp when the invite was issued.
 */
public final class Invite {
    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long landId;
    private UUID playerId;
    private long invitedAt;

    /**
     * Creates an invitation from a Bukkit player.
     *
     * @param landId ID of the land.
     * @param player Player to add.
     */
    public Invite(long landId, @NotNull OfflinePlayer player) {
        this(landId, player.getUniqueId(), System.currentTimeMillis());
    }

    /**
     * Creates an invitation with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param invitedAt Invite timestamp in epoch milliseconds.
     */
    public Invite(long landId, @NotNull UUID playerId, long invitedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
    }

    /**
     * Creates an invitation from pre-existing data (deserialization).
     *
     * @param id ID of the invite.
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param invitedAt Invite timestamp in epoch milliseconds.
     */
    public Invite(long id, long landId, @NotNull UUID playerId, long invitedAt) {
        this.id = id;
        this.landId = landId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
    }

    /**
     * Returns the unique snowflake ID.
     *
     * @return Unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the land ID.
     *
     * @return Land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the land ID.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the parent land from the cache.
     *
     * @return Parent land from the cache.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the parent land's name safely.
     *
     * @return Parent land's name safely.
     */
    public @NotNull String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the invited player's UUID.
     *
     * @return Invited player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the invited player's UUID.
     *
     * @param playerId UUID of the player.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the invited player as an offline player.
     *
     * @return Invited player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the invited player.
     *
     * @param player New player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the invited player's name safely.
     *
     * @return Invited player's name safely.
     */
    public @NotNull String getPlayerName() {
        final OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the invite timestamp.
     *
     * @return Invite timestamp.
     */
    public long getInvitedAt() {
        return invitedAt;
    }

    /**
     * Sets the invite timestamp.
     *
     * @param invitedAt Invite timestamp in epoch milliseconds.
     */
    public void setInvitedAt(long invitedAt) {
        this.invitedAt = invitedAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.INVITE_CACHE.update(this);
    }
}
