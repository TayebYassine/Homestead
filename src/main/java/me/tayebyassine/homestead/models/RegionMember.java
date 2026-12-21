package me.tayebyassine.homestead.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A player's membership in a region or sub-area, with its own flags and timestamps.
 */
public final class RegionMember {

    private static final Homestead INSTANCE = Homestead.getInstance();

    private final long id;
    private final LinkageType linkageType;
    private volatile UUID playerId;
    private volatile long regionId = -1L;
    private long subAreaId = -1L;
    private long playerFlags = 0L;
    private long controlFlags = 0L;
    private long joinedAt;
    private long taxesAt;

    /**
     * Creates a member from a Bukkit player.
     */
    public RegionMember(OfflinePlayer player, LinkageType type, long linkageId) {
        this(player.getUniqueId(), type, linkageId);
    }

    /**
     * Creates a member with a generated snowflake ID.
     */
    public RegionMember(UUID playerId, LinkageType type, long linkageId) {
        this.id = Homestead.getSnowflake().nextId();
        this.playerId = playerId;
        this.linkageType = type;

        switch (linkageType) {
            case REGION -> this.regionId = linkageId;
            case SUBAREA -> this.subAreaId = linkageId;
        }

        this.joinedAt = System.currentTimeMillis();
    }

    /**
     * Creates a member from stored data, keeping its existing ID and timestamps.
     */
    public RegionMember(long id, UUID playerId, LinkageType type, long linkageId, long playerFlags, long controlFlags, long taxesAt, long joinedAt) {
        this.id = id;
        this.playerId = playerId;
        this.linkageType = type;

        switch (linkageType) {
            case REGION -> this.regionId = linkageId;
            case SUBAREA -> this.subAreaId = linkageId;
        }

        this.playerFlags = playerFlags;
        this.controlFlags = controlFlags;
        this.taxesAt = taxesAt;
        this.joinedAt = joinedAt;
    }

    /**
     * Returns the member's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the member's UUID.
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the member's UUID.
     */
    public void setPlayerId(@NotNull UUID playerId) {
        this.playerId = playerId;
        update();
    }

    /**
     * Returns the member as an offline player, or {@code null} if unavailable.
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the member from an offline player.
     */
    public void setPlayer(@NotNull OfflinePlayer player) {
        this.playerId = player.getUniqueId();
        update();
    }

    /**
     * Returns the player's name, or {@code "?"} if unknown.
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns whether the member is linked to a region or a sub-area.
     */
    public @NotNull LinkageType getLinkageType() {
        return linkageType;
    }

    /**
     * Returns the region ID, or {@code -1} when linked to a sub-area.
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Sets the region ID.
     */
    public void setRegionId(long regionId) {
        long oldRegionId = this.regionId;

        // In both regions of the index while it moves; the lookups compare the region of the member itself.
        Homestead.MEMBER_CACHE.index(this, regionId);
        this.regionId = regionId;
        Homestead.MEMBER_CACHE.index(this, regionId);
        Homestead.MEMBER_CACHE.removeFromIndex(this, oldRegionId);

        update();
    }

    /**
     * Returns the parent region, or {@code null} if not found.
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name, or {@code "?"} if not found.
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the sub-area ID, or {@code -1} when linked to a region.
     */
    public long getSubAreaId() {
        return subAreaId;
    }

    /**
     * Sets the sub-area ID.
     */
    public void setSubAreaId(long subAreaId) {
        this.subAreaId = subAreaId;
        update();
    }

    /**
     * Returns the sub-area, or {@code null} if not found.
     */
    public @Nullable SubArea getSubArea() {
        return SubAreaManager.findSubArea(subAreaId);
    }

    /**
     * Returns the sub-area's name, or {@code "?"} if not found.
     */
    public @NotNull String getSubAreaName() {
        SubArea subArea = getSubArea();

        return subArea == null ? "?" : subArea.getName();
    }

    /**
     * Returns the player flags bitmask.
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Returns the control flags bitmask.
     */
    public long getControlFlags() {
        return controlFlags;
    }

    /**
     * Sets the control flags bitmask.
     */
    public void setControlFlags(long controlFlags) {
        this.controlFlags = controlFlags;
        update();
    }

    /**
     * Returns the join timestamp in epoch millis.
     */
    public long getJoinedAt() {
        return joinedAt;
    }

    /**
     * Sets the join timestamp.
     */
    public void setJoinedAt(long joinedAt) {
        this.joinedAt = joinedAt;
        update();
    }

    /**
     * Returns the tax tracking timestamp in epoch millis.
     */
    public long getTaxesAt() {
        return taxesAt;
    }

    /**
     * Sets the tax tracking timestamp.
     */
    public void setTaxesAt(long taxesAt) {
        this.taxesAt = taxesAt;
        update();
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.MEMBER_CACHE.update(this);
    }

    /**
     * Whether a member is linked to a region or a sub-area.
     */
    public enum LinkageType {

        /**
         * Linked to a region.
         */
        REGION(1),

        /**
         * Linked to a sub-area.
         */
        SUBAREA(1 << 1);

        private final int value;

        /* Creates a new LinkageType instance. */
        LinkageType(int value) {
            this.value = value;
        }

        /**
         * Returns the numeric value of this linkage type.
         */
        public int getValue() {
            return value;
        }
    }
}
