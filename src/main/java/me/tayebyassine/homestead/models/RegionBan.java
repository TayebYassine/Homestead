package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents a ban issued against a player for a specific region. Bans are capped at 256 characters
 * for the reason string.
 */
public final class RegionBan {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long regionId;
    private UUID playerId;
    private String reason;
    private long bannedAt;

    /**
     * Creates a ban from a Bukkit player.
     *
     * @param regionId the region id
     * @param player the player
     * @param reason the reason
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionBan(long regionId, @NotNull OfflinePlayer player, String reason) {
        this(regionId, checkParam(player, "player").getUniqueId(), reason, System.currentTimeMillis());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a ban with a generated snowflake ID.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @param reason the reason
     * @param bannedAt the banned at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionBan(long regionId, @NotNull UUID playerId, String reason, long bannedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
    }

    /**
     * Creates a ban from pre-existing data (deserialization).
     *
     * @param id the id
     * @param regionId the region id
     * @param playerId the player id
     * @param reason the reason
     * @param bannedAt the banned at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionBan(long id, long regionId, @NotNull UUID playerId, String reason, long bannedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
    }

    /**
     * Returns the unique snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the region ID.
     *
     * @return the region id
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the region ID.
     *
     * @param regionId the region id
     */
    public void setRegionId(long regionId) {
        this.regionId = regionId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     *
     * @return the region
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name safely.
     *
     * @return the region name
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the banned player's UUID.
     *
     * @return the player id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the banned player's UUID.
     *
     * @param playerId the player id
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPlayerId(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.playerId = playerId;
        update();
    }

    /**
     * Returns the banned player as an offline player.
     *
     * @return the player
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the banned player.
     *
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the banned player's name safely.
     *
     * @return the player name
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the ban reason.
     *
     * @return the reason
     */
    public @Nullable String getReason() {
        return reason;
    }

    /**
     * Sets the ban reason.
     *
     * @param reason the reason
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
     * @return the banned at
     */
    public long getBannedAt() {
        return bannedAt;
    }

    /**
     * Sets the ban timestamp.
     *
     * @param bannedAt the banned at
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
