package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A claimed rectangle of X and Z coordinates of an area land. A land with type {@link LandType#AREA} can own several
 * areas.
 */
public final class Area {
    private final long id;
    private final UUID worldId;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;
    private final long claimedAt;
    private volatile long landId;

    /**
     * Creates a new area from two corners, with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param world Target world.
     * @param x1 X coordinate of the first corner.
     * @param z1 Z coordinate of the first corner.
     * @param x2 X coordinate of the second corner.
     * @param z2 Z coordinate of the second corner.
     */
    public Area(long landId, @NotNull World world, int x1, int z1, int x2, int z2) {
        this(Homestead.getSnowflake().nextId(), landId, world.getUID(),
                Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2),
                System.currentTimeMillis());
    }

    /**
     * Creates a new area from stored data, keeping its existing ID.
     *
     * @param id ID of the area.
     * @param landId ID of the land.
     * @param worldId UUID of the world.
     * @param minX Minimum X coordinate.
     * @param minZ Minimum Z coordinate.
     * @param maxX Maximum X coordinate.
     * @param maxZ Maximum Z coordinate.
     * @param claimedAt Claim timestamp in epoch milliseconds.
     */
    public Area(long id, long landId, @NotNull UUID worldId, int minX, int minZ, int maxX, int maxZ, long claimedAt) {
        this.id = id;
        this.landId = landId;
        this.worldId = worldId;
        this.minX = Math.min(minX, maxX);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxZ = Math.max(minZ, maxZ);
        this.claimedAt = claimedAt;
    }

    /**
     * Returns the area's snowflake ID.
     *
     * @return Area's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the owning land ID.
     *
     * @return Owning land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the owning land ID.
     *
     * @param landId ID of the land.
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the owning land, or {@code null} if not found.
     *
     * @return Owning land, or {@code null} if not found.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the owning land's name, or {@code "?"} if not found.
     *
     * @return Owning land's name, or {@code "?"} if not found.
     */
    public @NotNull String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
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
     * Returns the Bukkit world, or {@code null} if it is not loaded.
     *
     * @return Bukkit world, or {@code null} if it is not loaded.
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the minimum x coordinate.
     *
     * @return Minimum x coordinate.
     */
    public int getMinX() {
        return minX;
    }

    /**
     * Returns the minimum z coordinate.
     *
     * @return Minimum z coordinate.
     */
    public int getMinZ() {
        return minZ;
    }

    /**
     * Returns the maximum x coordinate.
     *
     * @return Maximum x coordinate.
     */
    public int getMaxX() {
        return maxX;
    }

    /**
     * Returns the maximum z coordinate.
     *
     * @return Maximum z coordinate.
     */
    public int getMaxZ() {
        return maxZ;
    }

    /**
     * Returns the width on the X axis, in blocks.
     *
     * @return Width on the X axis, in blocks.
     */
    public int getWidth() {
        return maxX - minX + 1;
    }

    /**
     * Returns the depth on the Z axis, in blocks.
     *
     * @return Depth on the Z axis, in blocks.
     */
    public int getDepth() {
        return maxZ - minZ + 1;
    }

    /**
     * Returns the claim timestamp in epoch millis.
     *
     * @return Claim timestamp in epoch millis.
     */
    public long getClaimedAt() {
        return claimedAt;
    }

    /**
     * Checks whether a block column is inside this area.
     *
     * @param x X coordinate.
     * @param z Z coordinate.
     * @return Whether a block column is inside this area.
     */
    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /**
     * Checks whether this area intersects another one.
     *
     * @param other Other area to compare.
     * @return Whether this area intersects another one.
     */
    public boolean isIntersecting(@Nullable Area other) {
        if (other == null) return false;
        if (!this.worldId.equals(other.worldId)) return false;

        return this.minX <= other.maxX && this.maxX >= other.minX
                && this.minZ <= other.maxZ && this.maxZ >= other.minZ;
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.AREA_CACHE.update(this);
    }
}
