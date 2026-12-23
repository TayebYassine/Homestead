package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents an invitation to join a region. Invites track the region, the invited player, and the
 * timestamp when the invite was issued.
 */
public final class RegionInvite {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long regionId;
    private UUID playerId;
    private long invitedAt;

    /**
     * Creates an invite from a Bukkit player.
     *
     * @param regionId the region id
     * @param player the player
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionInvite(long regionId, @NotNull OfflinePlayer player) {
        this(regionId, checkParam(player, "player").getUniqueId(), System.currentTimeMillis());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates an invite with a generated snowflake ID.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @param invitedAt the invited at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionInvite(long regionId, @NotNull UUID playerId, long invitedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
    }

    /**
     * Creates an invitation from pre-existing data (deserialization).
     *
     * @param id the id
     * @param regionId the region id
     * @param playerId the player id
     * @param invitedAt the invited at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionInvite(long id, long regionId, @NotNull UUID playerId, long invitedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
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
     * Returns the invited player's UUID.
     *
     * @return the player id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the invited player's UUID.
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
     * Returns the invited player as an offline player.
     *
     * @return the player
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the invited player.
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
     * Returns the invited player's name safely.
     *
     * @return the player name
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the invite timestamp.
     *
     * @return the invited at
     */
    public long getInvitedAt() {
        return invitedAt;
    }

    /**
     * Sets the invite timestamp.
     *
     * @param invitedAt the invited at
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
