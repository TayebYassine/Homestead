package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents a rating given by a player to a region. Each player may rate a region once; subsequent
 * ratings overwrite the previous one.
 */
public final class RegionRate {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long regionId;
    private UUID playerId;
    private int rate;
    private long ratedAt;

    /**
     * Creates a rating from a Bukkit player.
     *
     * @param regionId the region id
     * @param player the player
     * @param rate the rate
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionRate(long regionId, @NotNull OfflinePlayer player, int rate) {
        this(regionId, checkParam(player, "player").getUniqueId(), rate, System.currentTimeMillis());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a rating with a generated snowflake ID.
     *
     * @param regionId the region id
     * @param playerId the player id
     * @param rate the rate
     * @param ratedAt the rated at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionRate(long regionId, @NotNull UUID playerId, int rate, long ratedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
    }

    /**
     * Creates a rating from pre-existing data (deserialization).
     *
     * @param id the id
     * @param regionId the region id
     * @param playerId the player id
     * @param rate the rate
     * @param ratedAt the rated at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionRate(long id, long regionId, @NotNull UUID playerId, int rate, long ratedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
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
     * Returns the rating player's UUID.
     *
     * @return the player id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the rating player's UUID.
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
     * Returns the rating player as an offline player.
     *
     * @return the player
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the rating player.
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
     * Returns the rating player's name safely.
     *
     * @return the player name
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the rating value.
     *
     * @return the rate
     */
    public int getRate() {
        return rate;
    }

    /**
     * Sets the rating value.
     *
     * @param rate the rate
     */
    public void setRate(int rate) {
        this.rate = rate;
        update();
    }

    /**
     * Returns the rating timestamp.
     *
     * @return the rated at
     */
    public long getRatedAt() {
        return ratedAt;
    }

    /**
     * Sets the rating timestamp.
     *
     * @param ratedAt the rated at
     */
    public void setRatedAt(long ratedAt) {
        this.ratedAt = ratedAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.RATE_CACHE.update(this);
    }
}
