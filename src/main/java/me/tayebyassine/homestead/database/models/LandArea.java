package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A claimed rectangle of X and Z coordinates of an area land. A land of type area can own several
 * areas.
 */
public final class LandArea {

    private final long id;
    private volatile long landId;
    private final UUID worldId;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;
    private final long claimedAt;

    /**
     * Creates a new area from two corners, with a generated snowflake ID.
     *
     * @param landId the land id
     * @param world the world
     * @param x1 the x of the first corner
     * @param z1 the z of the first corner
     * @param x2 the x of the second corner
     * @param z2 the z of the second corner
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandArea(long landId, @NotNull World world, int x1, int z1, int x2, int z2) {
        this(Homestead.getSnowflake().nextId(), landId, checkParam(world, "world").getUID(),
                Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2),
                System.currentTimeMillis());
    }

    /**
     * Creates a new area from stored data, keeping its existing ID.
     *
     * @param id the id
     * @param landId the land id
     * @param worldId the world id
     * @param minX the minimum x
     * @param minZ the minimum z
     * @param maxX the maximum x
     * @param maxZ the maximum z
     * @param claimedAt the claimed at
     * @throws IllegalArgumentException if a parameter is null
     */
    public LandArea(long id, long landId, @NotNull UUID worldId, int minX, int minZ, int maxX, int maxZ, long claimedAt) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.id = id;
        this.landId = landId;
        this.worldId = worldId;
        this.minX = Math.min(minX, maxX);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxZ = Math.max(minZ, maxZ);
        this.claimedAt = claimedAt;
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Returns the area's snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the owning land ID.
     *
     * @return the land id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Sets the owning land ID.
     *
     * @param landId the land id
     */
    public void setLandId(long landId) {
        this.landId = landId;
        update();
    }

    /**
     * Returns the owning land, or {@code null} if not found.
     *
     * @return the land
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the owning land's name, or {@code "?"} if not found.
     *
     * @return the land name
     */
    public @NotNull String getLandName() {
        Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the world UUID.
     *
     * @return the world id
     */
    public @NotNull UUID getWorldId() {
        return worldId;
    }

    /**
     * Returns the Bukkit world, or {@code null} if it is not loaded.
     *
     * @return the world
     */
    public @Nullable World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Returns the minimum x coordinate.
     *
     * @return the min x
     */
    public int getMinX() {
        return minX;
    }

    /**
     * Returns the minimum z coordinate.
     *
     * @return the min z
     */
    public int getMinZ() {
        return minZ;
    }

    /**
     * Returns the maximum x coordinate.
     *
     * @return the max x
     */
    public int getMaxX() {
        return maxX;
    }

    /**
     * Returns the maximum z coordinate.
     *
     * @return the max z
     */
    public int getMaxZ() {
        return maxZ;
    }

    /**
     * Returns the width on the X axis, in blocks.
     *
     * @return the width
     */
    public int getWidth() {
        return maxX - minX + 1;
    }

    /**
     * Returns the depth on the Z axis, in blocks.
     *
     * @return the depth
     */
    public int getDepth() {
        return maxZ - minZ + 1;
    }

    /**
     * Returns the claim timestamp in epoch millis.
     *
     * @return the claimed at
     */
    public long getClaimedAt() {
        return claimedAt;
    }

    /**
     * Checks whether a block column is inside this area.
     *
     * @param x the x
     * @param z the z
     * @return the result
     */
    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /**
     * Checks whether this area intersects another one.
     *
     * @param other the other
     * @return the result
     */
    public boolean isIntersecting(@Nullable LandArea other) {
        if (other == null) return false;
        if (!this.worldId.equals(other.worldId)) return false;

        return this.minX <= other.maxX && this.maxX >= other.minX
                && this.minZ <= other.maxZ && this.maxZ >= other.minZ;
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.LAND_AREA_CACHE.update(this);
    }
}
