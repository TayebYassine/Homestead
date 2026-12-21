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
     */
    public RegionInvite(long regionId, OfflinePlayer player) {
        this(regionId, player.getUniqueId(), System.currentTimeMillis());
    }

    /**
     * Creates an invite with a generated snowflake ID.
     */
    public RegionInvite(long regionId, UUID playerId, long invitedAt) {
        this.id = Homestead.getSnowflake().nextId();
        this.regionId = regionId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
    }

    /**
     * Creates an invitation from pre-existing data (deserialization).
     */
    public RegionInvite(long id, long regionId, UUID playerId, long invitedAt) {
        this.id = id;
        this.regionId = regionId;
        this.playerId = playerId;
        this.invitedAt = invitedAt;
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
     * Returns the invited player's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the invited player's UUID.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the invited player as an offline player.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the invited player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the invited player's name safely.
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns the invite timestamp.
     */
    public long getInvitedAt() {
        return invitedAt;
    }

    /**
     * Sets the invite timestamp.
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
