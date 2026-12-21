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
     */
    public RegionBan(long regionId, OfflinePlayer player, String reason) {
        this(regionId, player.getUniqueId(), reason, System.currentTimeMillis());
    }

    /**
     * Creates a ban with a generated snowflake ID.
     */
    public RegionBan(long regionId, UUID playerId, String reason, long bannedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
    }

    /**
     * Creates a ban from pre-existing data (deserialization).
     */
    public RegionBan(long id, long regionId, UUID playerId, String reason, long bannedAt) {
        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.reason = reason.length() > 256 ? reason.substring(0, 256) : reason;
        this.bannedAt = bannedAt;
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
     * Returns the banned player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the banned player's UUID.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the banned player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the banned player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the banned player's name safely.
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the ban reason.
     */
    public @Nullable String getReason() {
        return reason;
    }

    /**
     * Sets the ban reason.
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
     */
    public long getBannedAt() {
        return bannedAt;
    }

    /**
     * Sets the ban timestamp.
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
