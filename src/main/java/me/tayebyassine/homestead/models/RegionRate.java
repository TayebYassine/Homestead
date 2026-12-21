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
     */
    public RegionRate(long regionId, OfflinePlayer player, int rate) {
        this(regionId, player.getUniqueId(), rate, System.currentTimeMillis());
    }

    /**
     * Creates a rating with a generated snowflake ID.
     */
    public RegionRate(long regionId, UUID playerId, int rate, long ratedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
    }

    /**
     * Creates a rating from pre-existing data (deserialization).
     */
    public RegionRate(long id, long regionId, UUID playerId, int rate, long ratedAt) {
        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
    }

    /**
     * Returns the unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the region ID.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the region ID.
     */
    public void setRegionId(long regionId) {
        this.regionId = regionId;
        update();
    }

    /**
     * Returns the parent region from the cache.
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name safely.
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the rating player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the rating player's UUID.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the rating player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the rating player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the rating player's name safely.
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the rating value.
     */
    public int getRate() {
        return rate;
    }

    /**
     * Sets the rating value.
     */
    public void setRate(int rate) {
        this.rate = rate;
        update();
    }

    /**
     * Returns the rating timestamp.
     */
    public long getRatedAt() {
        return ratedAt;
    }

    /**
     * Sets the rating timestamp.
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
