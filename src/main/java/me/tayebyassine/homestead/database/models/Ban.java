package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents a ban issued against a player for a specific land. Bans are capped at 256 characters
 * for the reason string.
 */
public final class Ban {
    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long landId;
    private UUID playerId;
    private String reason;
    private long bannedAt;

    /**
     * Creates a ban from a Bukkit player.
     *
     * @param landId ID of the land.
     * @param player Player to ban.
     * @param reason Reason for the ban.
     */
    public Ban(long landId, @NotNull OfflinePlayer player, String reason) {
        this(landId, player.getUniqueId(), reason, System.currentTimeMillis());
    }

    /**
     * Creates a ban with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param reason Reason for the ban.
     * @param bannedAt Ban timestamp in epoch milliseconds.
     */
    public Ban(long landId, @NotNull UUID playerId, String reason, long bannedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
    }

    /**
     * Creates a ban from pre-existing data (deserialization).
     *
     * @param id ID of the ban.
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param reason Reason for the ban.
     * @param bannedAt Ban timestamp in epoch milliseconds.
     */
    public Ban(long id, long landId, @NotNull UUID playerId, String reason, long bannedAt) {
        this.id = id;
        this.landId = landId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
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
     * Returns the banned player's UUID.
     *
     * @return Banned player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the banned player's UUID.
     *
     * @param playerId UUID of the player.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the banned player as an offline player.
     *
     * @return Banned player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the banned player.
     *
     * @param player New player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the banned player's name safely.
     *
     * @return Banned player's name safely.
     */
    public @NotNull String getPlayerName() {
        final OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the ban reason.
     *
     * @return Ban reason.
     */
    public @Nullable String getReason() {
        return reason;
    }

    /**
     * Sets the ban reason.
     *
     * @param reason Reason for the ban.
     */
    public void setReason(@Nullable String reason) {
        if (reason != null) {
            this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        } else {
            this.reason = null;
        }

        update();
    }

    /**
     * Returns the ban timestamp.
     *
     * @return Ban timestamp.
     */
    public long getBannedAt() {
        return bannedAt;
    }

    /**
     * Sets the ban timestamp.
     *
     * @param bannedAt Ban timestamp in epoch milliseconds.
     */
    public void setBannedAt(long bannedAt) {
        this.bannedAt = bannedAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.BAN_CACHE.update(this);
    }
}
