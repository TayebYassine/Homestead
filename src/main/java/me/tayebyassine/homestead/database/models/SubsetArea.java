package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.listeners.player.PlayerLandEnterAndExitListener;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A rectangular subset-area within a parent land. Subset-areas allow lands to be partitioned into
 * smaller parcels that can have independent flags and optionally be rented out.
 */
public final class SubsetArea {
    private final long id;
    private final long createdAt;
    private long landId;
    private String name;
    private UUID worldId;
    private SeBlock point1;
    private SeBlock point2;
    private long playerFlags = 0L;
    private final Set<Long> groupIds = new LinkedHashSet<>();
    private SeRent rent;

    /**
     * Creates a new subset-area with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param name Name of the new subset-area.
     * @param world Target world.
     * @param point1 First point.
     * @param point2 Second point.
     * @param playerFlags Player flag bitmask.
     */
    public SubsetArea(long landId, @NotNull String name, @NotNull World world, @NotNull Block point1, @NotNull Block point2, long playerFlags) {
        this.id = Homestead.getSnowflake().nextId();
        this.landId = landId;
        this.name = name;
        this.worldId = world.getUID();
        this.point1 = new SeBlock(point1);
        this.point2 = new SeBlock(point2);
        this.playerFlags = playerFlags;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Creates a subset-area from Bukkit blocks with deserialize rent data.
     *
     * @param id ID of the subset-area.
     * @param landId ID of the land.
     * @param name Name of the new subset-area.
     * @param worldId UUID of the world.
     * @param point1 First point.
     * @param point2 Second point.
     * @param playerFlags Player flag bitmask.
     * @param rent Target rent.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public SubsetArea(long id, long landId, @NotNull String name, @NotNull UUID worldId, @NotNull Block point1, @NotNull Block point2, long playerFlags, SeRent rent, long createdAt) {
        this(id, landId, name, worldId, new SeBlock(point1), new SeBlock(point2), playerFlags, Collections.emptySet(), rent, createdAt);
    }

    /**
     * Creates a subset-area from pre-existing data (deserialization).
     *
     * @param id ID of the subset-area.
     * @param landId ID of the land.
     * @param name Name of the new subset-area.
     * @param worldId UUID of the world.
     * @param point1 First point.
     * @param point2 Second point.
     * @param playerFlags Player flag bitmask.
     * @param rent Target rent.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public SubsetArea(long id, long landId, @NotNull String name, @NotNull UUID worldId, @NotNull SeBlock point1, @NotNull SeBlock point2, long playerFlags, SeRent rent, long createdAt) {
        this(id, landId, name, worldId, point1, point2, playerFlags, Collections.emptySet(), rent, createdAt);
    }

    /**
     * Creates a subset-area from pre-existing data, including its groups.
     *
     * @param id ID of the subset-area.
     * @param landId ID of the land.
     * @param name Name of the new subset-area.
     * @param worldId UUID of the world.
     * @param point1 First point.
     * @param point2 Second point.
     * @param playerFlags Player flag bitmask.
     * @param groupIds IDs of the groups added to this subset-area.
     * @param rent Target rent.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public SubsetArea(long id, long landId, @NotNull String name, @NotNull UUID worldId, @NotNull SeBlock point1, @NotNull SeBlock point2, long playerFlags, @Nullable Set<Long> groupIds, @Nullable SeRent rent, long createdAt) {
        this.id = id;
        this.landId = landId;
        this.name = name;
        this.worldId = worldId;
        this.point1 = point1;
        this.point2 = point2;
        this.playerFlags = playerFlags;
        if (groupIds != null) {
            this.groupIds.addAll(groupIds);
        }
        this.rent = rent;
        this.createdAt = createdAt;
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
     * Returns the creation timestamp.
     *
     * @return Creation timestamp.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the parent land ID.
     *
     * @return Parent land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the parent land ID.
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
     * Returns the subset-area name.
     *
     * @return Subset-area name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the subset-area name.
     *
     * @param name New name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the world UUID.
     *
     * @return World UUID.
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     *
     * @param worldId UUID of the world.
     */
    public void setWorldId(@NotNull UUID worldId) {
        this.worldId = worldId;
        update();
    }

    /**
     * Returns the Bukkit world.
     *
     * @return Bukkit world.
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the first corner block.
     *
     * @return First corner block.
     */
    public @NotNull SeBlock getPoint1() {
        return point1;
    }

    /**
     * Sets the first corner from a serializable block.
     *
     * @param point1 First point.
     */
    public void setPoint1(@NotNull SeBlock point1) {
        this.point1 = point1;
        update();
    }

    /**
     * Sets the first corner from a Bukkit block.
     *
     * @param block Target block.
     */
    public void setPoint1(@NotNull Block block) {
        this.point1 = new SeBlock(block);
        update();
    }

    /**
     * Returns the second corner block.
     *
     * @return Second corner block.
     */
    public @NotNull SeBlock getPoint2() {
        return point2;
    }

    /**
     * Sets the second corner from a serializable block.
     *
     * @param point2 Second point.
     */
    public void setPoint2(@NotNull SeBlock point2) {
        this.point2 = point2;
        update();
    }

    /**
     * Sets the second corner from a Bukkit block.
     *
     * @param block Target block.
     */
    public void setPoint2(@NotNull Block block) {
        this.point2 = new SeBlock(block);
        update();
    }

    /**
     * Returns the minimum x coordinate.
     *
     * @return Minimum x coordinate.
     */
    public int getMinX() {
        return Math.min(point1.getX(), point2.getX());
    }

    /**
     * Returns the maximum x coordinate.
     *
     * @return Maximum x coordinate.
     */
    public int getMaxX() {
        return Math.max(point1.getX(), point2.getX());
    }

    /**
     * Returns the minimum y coordinate.
     *
     * @return Minimum y coordinate.
     */
    public int getMinY() {
        return Math.min(point1.getY(), point2.getY());
    }

    /**
     * Returns the maximum y coordinate.
     *
     * @return Maximum y coordinate.
     */
    public int getMaxY() {
        return Math.max(point1.getY(), point2.getY());
    }

    /**
     * Returns the minimum z coordinate.
     *
     * @return Minimum z coordinate.
     */
    public int getMinZ() {
        return Math.min(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the maximum z coordinate.
     *
     * @return Maximum z coordinate.
     */
    public int getMaxZ() {
        return Math.max(point1.getZ(), point2.getZ());
    }

    /**
     * Returns the total block volume.
     *
     * @return Total block volume.
     */
    public int getVolume() {
        final int width = getMaxX() - getMinX() + 1;
        final int height = getMaxY() - getMinY() + 1;
        final int depth = getMaxZ() - getMinZ() + 1;
        return width * height * depth;
    }

    /**
     * Checks whether a serializable block is inside this subset-area.
     *
     * @param block Target block.
     * @return Whether a serializable block is inside this subset-area.
     */
    public boolean isBlockInside(SeBlock block) {
        if (block == null) return false;

        return isBlockInside(block.toBukkit());
    }

    /**
     * Checks whether a Bukkit block is inside this subset-area.
     *
     * @param block Target block.
     * @return Whether a Bukkit block is inside this subset-area.
     */
    public boolean isBlockInside(Block block) {
        if (block == null) return false;

        return block.getX() >= getMinX() && block.getX() <= getMaxX()
                && block.getY() >= getMinY() && block.getY() <= getMaxY()
                && block.getZ() >= getMinZ() && block.getZ() <= getMaxZ();
    }

    /**
     * Checks whether a serializable location is inside this subset-area.
     *
     * @param location Target location.
     * @return Whether a serializable location is inside this subset-area.
     */
    public boolean isLocationInside(SeLocation location) {
        if (location == null || location.getWorld() == null) return false;

        return isLocationInside(location.toBukkit());
    }

    /**
     * Checks whether a Bukkit location is inside this subset-area.
     *
     * @param location Target location.
     * @return Whether a Bukkit location is inside this subset-area.
     */
    public boolean isLocationInside(org.bukkit.Location location) {
        if (location == null || location.getWorld() == null) return false;
        final World subsetAreaWorld = getWorld();
        if (subsetAreaWorld == null || !location.getWorld().equals(subsetAreaWorld)) return false;

        final int x = location.getBlockX();
        final int y = location.getBlockY();
        final int z = location.getBlockZ();

        return x >= getMinX() && x <= getMaxX()
                && y >= getMinY() && y <= getMaxY()
                && z >= getMinZ() && z <= getMaxZ();
    }

    /**
     * Checks whether this subset-area intersects another.
     *
     * @param other Other subset-area to compare.
     * @return Whether this subset-area intersects another.
     */
    public boolean isIntersecting(SubsetArea other) {
        if (other == null) return false;
        if (!this.worldId.equals(other.worldId)) return false;

        return (this.getMinX() <= other.getMaxX() && this.getMaxX() >= other.getMinX())
                && (this.getMinY() <= other.getMaxY() && this.getMaxY() >= other.getMinY())
                && (this.getMinZ() <= other.getMaxZ() && this.getMaxZ() >= other.getMinZ());
    }

    /**
     * Returns the player flags bitmask.
     *
     * @return Player flags bitmask.
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask.
     *
     * @param playerFlags Player flag bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Returns the IDs of the groups added to this subset-area.
     *
     * @return IDs of the groups added to this subset-area.
     */
    public @NotNull Set<Long> getGroupIds() {
        return Collections.unmodifiableSet(groupIds);
    }

    /**
     * Checks whether a group is added to this subset-area.
     *
     * @param groupId ID of the group.
     * @return Whether the group is added to this subset-area.
     */
    public boolean hasGroup(long groupId) {
        return groupIds.contains(groupId);
    }

    /**
     * Adds a group of the same land to this subset-area.
     *
     * @param group Target group.
     */
    public void addGroup(@NotNull Group group) {
        if (group.getLandId() != landId) return;
        if (groupIds.add(group.getUniqueId())) {
            update();
        }
    }

    /**
     * Removes a group from this subset-area.
     *
     * @param groupId ID of the group.
     */
    public void removeGroup(long groupId) {
        if (groupIds.remove(groupId)) {
            update();
        }
    }

    /**
     * Returns the groups added to this subset-area that still exist in the land.
     *
     * @return Groups added to this subset-area.
     */
    public @NotNull List<Group> getGroups() {
        final List<Group> groups = new ArrayList<>();

        for (Long groupId : groupIds) {
            final Group group = GroupManager.findGroup(groupId);
            if (group != null && group.getLandId() == landId) {
                groups.add(group);
            }
        }

        return groups;
    }

    /**
     * Serializes the added group IDs for storage.
     *
     * @return Serialized group IDs.
     */
    public @NotNull String serializeGroupIds() {
        final StringBuilder builder = new StringBuilder();

        for (Long groupId : groupIds) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(groupId);
        }

        return builder.toString();
    }

    /**
     * Parses stored group IDs.
     *
     * @param serialized Serialized group IDs.
     * @return Parsed group IDs.
     */
    public static @NotNull Set<Long> parseGroupIds(@Nullable String serialized) {
        final Set<Long> ids = new LinkedHashSet<>();

        if (serialized == null || serialized.isBlank()) {
            return ids;
        }

        for (String part : serialized.split(",")) {
            try {
                ids.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // Ignore an invalid stored group ID.
            }
        }

        return ids;
    }

    /**
     * Returns the rent configuration.
     *
     * @return Rent configuration.
     */
    public @NotNull SeRent getRent() {
        if (rent == null) {
            rent = new SeRent();
        }
        return rent;
    }

    /**
     * Sets the rent configuration.
     *
     * @param rent New rent.
     */
    public void setRent(@Nullable SeRent rent) {
        final UUID previous = getRent().getRenterId();

        this.rent = rent != null ? rent : new SeRent();
        update();
        forgetEntry(previous);
        forgetEntry(this.rent.getRenterId());
    }

    /**
     * Starts a rent, unless there is one.
     *
     * @param rent Target rent.
     * @return {@code false} if there is a renter already.
     */
    public synchronized boolean startRent(@NotNull SeRent rent) {
        if (getRent().hasRenter()) return false;

        setRent(rent);

        return true;
    }

    /**
     * Ends the rent and gives the renter the deposit back. Of several calls only the one that removed the renter does.
     *
     * @return {@code true} if there was a renter.
     */
    public boolean endRent() {
        final UUID renter;
        final double deposit;

        synchronized (this) {
            renter = getRent().clearRenter();
            deposit = rent.getSecurityDeposit();
        }

        if (renter == null) return false;

        OwedMoney.pay(renter, deposit);

        update();
        forgetEntry(renter);

        return true;
    }

    /**
     * The next step of the player in the land is judged again.
     *
     * @param playerId UUID of the player.
     */
    private void forgetEntry(@Nullable UUID playerId) {
        if (playerId != null) PlayerLandEnterAndExitListener.forget(playerId, landId);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.SUBSET_AREA_CACHE.update(this);
    }
}
