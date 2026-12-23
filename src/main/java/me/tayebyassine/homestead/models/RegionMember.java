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
     *
     * @param player the player
     * @param type the type
     * @param linkageId the linkage id
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionMember(@NotNull OfflinePlayer player, @NotNull LinkageType type, long linkageId) {
        this(checkParam(player, "player").getUniqueId(), type, linkageId);
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a member with a generated snowflake ID.
     *
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionMember(@NotNull UUID playerId, @NotNull LinkageType type, long linkageId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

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
     *
     * @param id the id
     * @param playerId the player id
     * @param type the type
     * @param linkageId the linkage id
     * @param playerFlags the player flags
     * @param controlFlags the control flags
     * @param taxesAt the taxes at
     * @param joinedAt the joined at
     * @throws IllegalArgumentException if a parameter is null
     */
    public RegionMember(long id, @NotNull UUID playerId, @NotNull LinkageType type, long linkageId, long playerFlags, long controlFlags, long taxesAt, long joinedAt) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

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
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the member's UUID.
     *
     * @return the player id
     */
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Sets the member's UUID.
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
     * Returns the member as an offline player, or {@code null} if unavailable.
     *
     * @return the player
     */
    public @Nullable OfflinePlayer getPlayer() {
        if (INSTANCE == null) return null;

        return INSTANCE.getOfflinePlayerSync(playerId);
    }

    /**
     * Sets the member from an offline player.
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
     * Returns the player's name, or {@code "?"} if unknown.
     *
     * @return the player name
     */
    public @NotNull String getPlayerName() {
        OfflinePlayer player = getPlayer();

        return player == null || player.getName() == null ? "?" : player.getName();
    }

    /**
     * Returns whether the member is linked to a region or a sub-area.
     *
     * @return the linkage type
     */
    public @NotNull LinkageType getLinkageType() {
        return linkageType;
    }

    /**
     * Returns the region ID, or {@code -1} when linked to a sub-area.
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
     *
     * @return the region
     */
    public @Nullable Region getRegion() {
        return RegionManager.findRegion(regionId);
    }

    /**
     * Returns the parent region's name, or {@code "?"} if not found.
     *
     * @return the region name
     */
    public @NotNull String getRegionName() {
        Region region = getRegion();

        return region == null ? "?" : region.getName();
    }

    /**
     * Returns the sub-area ID, or {@code -1} when linked to a region.
     *
     * @return the sub area id
     */
    public long getSubAreaId() {
        return subAreaId;
    }

    /**
     * Sets the sub-area ID.
     *
     * @param subAreaId the sub area id
     */
    public void setSubAreaId(long subAreaId) {
        this.subAreaId = subAreaId;
        update();
    }

    /**
     * Returns the sub-area, or {@code null} if not found.
     *
     * @return the sub area
     */
    public @Nullable SubArea getSubArea() {
        return SubAreaManager.findSubArea(subAreaId);
    }

    /**
     * Returns the sub-area's name, or {@code "?"} if not found.
     *
     * @return the sub area name
     */
    public @NotNull String getSubAreaName() {
        SubArea subArea = getSubArea();

        return subArea == null ? "?" : subArea.getName();
    }

    /**
     * Returns the player flags bitmask.
     *
     * @return the player flags
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     *
     * @param playerFlags the player flags
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Returns the control flags bitmask.
     *
     * @return the control flags
     */
    public long getControlFlags() {
        return controlFlags;
    }

    /**
     * Sets the control flags bitmask.
     *
     * @param controlFlags the control flags
     */
    public void setControlFlags(long controlFlags) {
        this.controlFlags = controlFlags;
        update();
    }

    /**
     * Returns the join timestamp in epoch millis.
     *
     * @return the joined at
     */
    public long getJoinedAt() {
        return joinedAt;
    }

    /**
     * Sets the join timestamp.
     *
     * @param joinedAt the joined at
     */
    public void setJoinedAt(long joinedAt) {
        this.joinedAt = joinedAt;
        update();
    }

    /**
     * Returns the tax tracking timestamp in epoch millis.
     *
     * @return the taxes at
     */
    public long getTaxesAt() {
        return taxesAt;
    }

    /**
     * Sets the tax tracking timestamp.
     *
     * @param taxesAt the taxes at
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
         *
         * @return the value
         */
        public int getValue() {
            return value;
        }
    }
}
