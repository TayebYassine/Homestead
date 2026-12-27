package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents a rating given by a player to a land. Each player may rate a land once; subsequent
 * ratings overwrite the previous one.
 */
public final class Rate {
    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private long landId;
    private UUID playerId;
    private int rate;
    private long ratedAt;

    /**
     * Creates a rating from a Bukkit player.
     *
     * @param landId ID of the land.
     * @param player Player who gives the rating.
     * @param rate Rating value.
     */
    public Rate(long landId, @NotNull OfflinePlayer player, int rate) {
        this(landId, player.getUniqueId(), rate, System.currentTimeMillis());
    }

    /**
     * Creates a rating with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param rate Rating value.
     * @param ratedAt Rating timestamp in epoch milliseconds.
     */
    public Rate(long landId, @NotNull UUID playerId, int rate, long ratedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
    }

    /**
     * Creates a rating from pre-existing data (deserialization).
     *
     * @param id ID of the rate.
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @param rate Rating value.
     * @param ratedAt Rating timestamp in epoch milliseconds.
     */
    public Rate(long id, long landId, @NotNull UUID playerId, int rate, long ratedAt) {
        this.id = id;
        this.landId = landId;
        this.playerId = playerId;
        this.rate = rate;
        this.ratedAt = ratedAt;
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
     * Returns the rating player's UUID.
     *
     * @return Rating player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the rating player's UUID.
     *
     * @param playerId UUID of the player.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the rating player as an offline player.
     *
     * @return Rating player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the rating player.
     *
     * @param player New player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the rating player's name safely.
     *
     * @return Rating player's name safely.
     */
    public @NotNull String getPlayerName() {
        final OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the rating value.
     *
     * @return Rating value.
     */
    public int getRate() {
        return rate;
    }

    /**
     * Sets the rating value.
     *
     * @param rate Rating value.
     */
    public void setRate(int rate) {
        this.rate = rate;
        update();
    }

    /**
     * Returns the rating timestamp.
     *
     * @return Rating timestamp.
     */
    public long getRatedAt() {
        return ratedAt;
    }

    /**
     * Sets the rating timestamp.
     *
     * @param ratedAt Rating timestamp in epoch milliseconds.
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
